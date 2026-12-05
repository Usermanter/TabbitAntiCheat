package com.tabbit.ac.listener;

import com.tabbit.ac.AntiCheatPlugin;
import com.tabbit.ac.check.CheckType;
import com.tabbit.ac.config.Settings;
import com.tabbit.ac.data.PlayerData;
import com.tabbit.ac.util.BlockUtil;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.potion.PotionEffectType;

/**
 * 移动检测：Fly / Speed / Jesus / NoClip。
 */
public class MovementListener implements Listener {

    private final AntiCheatPlugin plugin;

    public MovementListener(AntiCheatPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        if (player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        if (plugin.violations().isBypassed(player)) {
            return;
        }

        Location from = event.getFrom();
        Location to = event.getTo();
        if (to == null) {
            return;
        }
        // 只处理位置变化
        if (from.getX() == to.getX() && from.getY() == to.getY() && from.getZ() == to.getZ()) {
            return;
        }

        PlayerData data = plugin.dataOf(player);
        if (data == null) {
            return;
        }

        // 同一 tick 只处理一次，避免高版本多次触发导致重复计数
        int tick = org.bukkit.Bukkit.getCurrentTick();
        if (data.lastMoveTick == tick) {
            return;
        }
        data.lastMoveTick = tick;

        Settings s = plugin.settings();

        // 传送 / 登录保护窗口内不做判定
        long now = System.currentTimeMillis();
        if (now - data.lastTeleport < 1200L || player.getTicksLived() < 40) {
            data.airTicks = 0;
            data.hoverTicks = 0;
            data.riseTicks = 0;
            return;
        }

        boolean exemptEnvironment = isExemptEnvironment(player);

        if (s.enabled(CheckType.FLY)) {
            checkFly(player, data, from, to, exemptEnvironment);
        }
        if (s.enabled(CheckType.SPEED)) {
            checkSpeed(player, data, from, to, exemptEnvironment);
        }
        if (s.enabled(CheckType.JESUS)) {
            checkJesus(player, data, to);
        }
        if (s.enabled(CheckType.NOCLIP)) {
            checkNoClip(player, data, to, exemptEnvironment);
        }

        data.lastLocation = from.clone();
    }

    /** 处在特殊状态（鞘翅、坐骑、攀爬、药水效果等）时不做移动判定 */
    private boolean isExemptEnvironment(Player player) {
        if (player.isInsideVehicle() || player.isGliding() || player.isRiptiding() || player.isSwimming()) {
            return true;
        }
        if (player.getAllowFlight() || player.isFlying()) {
            return true;
        }
        if (player.hasPotionEffect(PotionEffectType.LEVITATION)
                || player.hasPotionEffect(PotionEffectType.SLOW_FALLING)) {
            return true;
        }
        Block below = player.getLocation().getBlock().getRelative(0, -1, 0);
        Block feet = player.getLocation().getBlock();
        return BlockUtil.isClimbable(below.getType()) || BlockUtil.isClimbable(feet.getType());
    }

    // ------------------------------------------------------------------
    // Fly
    // ------------------------------------------------------------------
    private void checkFly(Player player, PlayerData data, Location from, Location to, boolean exempt) {
        Settings s = plugin.settings();
        boolean onGround = isOnGround(player, to);

        if (onGround) {
            data.airTicks = 0;
            data.hoverTicks = 0;
            data.riseTicks = 0;
            data.groundTicks++;
            data.lastGround = to.clone();
            return;
        }
        data.groundTicks = 0;
        data.airTicks++;
        if (exempt) {
            data.hoverTicks = 0;
            data.riseTicks = 0;
            return;
        }

        double dy = to.getY() - from.getY();

        // 悬停：在空中且高度几乎不变，但有水平位移（正常下坠一定会有 dy < 0）
        if (Math.abs(dy) < 0.005 && data.airTicks > 4) {
            data.hoverTicks++;
        } else {
            data.hoverTicks = Math.max(0, data.hoverTicks - 1);
        }

        // 持续上升：正常跳跃上升阶段只有 6~7 tick
        if (dy > 0.02) {
            data.riseTicks++;
        } else if (dy < -0.02) {
            data.riseTicks = 0;
        }

        if (data.hoverTicks > s.flyHoverTicks) {
            int vl = plugin.violations().flag(player, CheckType.FLY,
                    "悬停 " + data.hoverTicks + "t, dy=" + round(dy));
            if (s.flySetback && vl > 0) {
                data.setback(player);
            }
            data.hoverTicks = 0;
            return;
        }

        if (data.riseTicks > s.flyRiseTicks) {
            int vl = plugin.violations().flag(player, CheckType.FLY,
                    "持续上升 " + data.riseTicks + "t");
            if (s.flySetback && vl > 0) {
                data.setback(player);
            }
            data.riseTicks = 0;
        }
    }

    // ------------------------------------------------------------------
    // Speed
    // ------------------------------------------------------------------
    private void checkSpeed(Player player, PlayerData data, Location from, Location to, boolean exempt) {
        if (exempt) {
            return;
        }
        Settings s = plugin.settings();

        double dx = to.getX() - from.getX();
        double dz = to.getZ() - from.getZ();
        double horizontal = Math.sqrt(dx * dx + dz * dz);

        if (horizontal <= 0.0) {
            return;
        }

        double limit = s.speedMax;
        limit *= speedMultiplier(player);
        if (player.isSprinting()) {
            limit *= 1.12;
        }
        // 自定义移速（服务器可能给玩家改过 walkSpeed）
        float walk = player.getWalkSpeed();
        if (walk > 0.2f) {
            limit *= (walk / 0.2f);
        }

        Block feet = to.getBlock();
        Block below = feet.getRelative(0, -1, 0);
        if (BlockUtil.isLiquid(feet.getType()) || BlockUtil.isLiquid(below.getType())) {
            limit *= s.speedLiquidMultiplier;
        }
        if (BlockUtil.isIce(below.getType())) {
            limit *= s.speedIceMultiplier;
        }
        // 冰上 + 推进、粘液块、传送门等特殊情况放宽
        if (player.getFallDistance() > 0f) {
            limit *= 1.25;
        }
        limit += 0.02;  // 浮点容差

        if (horizontal > limit) {
            data.speedBuffer++;
            if (data.speedBuffer >= 2) {
                int vl = plugin.violations().flag(player, CheckType.SPEED,
                        "水平位移 " + round(horizontal) + " > " + round(limit));
                if (s.speedSetback && vl > 0) {
                    data.setback(player);
                }
                data.speedBuffer = 0;
            }
        } else {
            data.speedBuffer = Math.max(0, data.speedBuffer - 1);
        }
    }

    /** 速度类药水加成 */
    private double speedMultiplier(Player player) {
        double multiplier = 1.0;
        if (player.hasPotionEffect(PotionEffectType.SPEED)) {
            int amp = player.getPotionEffect(PotionEffectType.SPEED).getAmplifier() + 1;
            multiplier += 0.2 * Math.min(amp, 5);
        }
        if (player.hasPotionEffect(PotionEffectType.JUMP_BOOST)) {
            int amp = player.getPotionEffect(PotionEffectType.JUMP_BOOST).getAmplifier() + 1;
            multiplier += 0.1 * Math.min(amp, 5);
        }
        if (player.hasPotionEffect(PotionEffectType.DOLPHINS_GRACE) && player.isInWater()) {
            multiplier += 0.6;
        }
        if (player.isSwimming()) {
            multiplier += 0.5;
        }
        return multiplier;
    }

    // ------------------------------------------------------------------
    // Jesus（水上行走）
    // ------------------------------------------------------------------
    private void checkJesus(Player player, PlayerData data, Location to) {
        Settings s = plugin.settings();
        Block feet = to.getBlock();
        Block below = feet.getRelative(0, -1, 0);

        boolean onWaterSurface = BlockUtil.isWater(feet.getType())
                && BlockUtil.isWater(below.getType())
                && !player.isSwimming()
                && !player.isInsideVehicle();

        if (!onWaterSurface) {
            data.jesusTicks = Math.max(0, data.jesusTicks - 1);
            return;
        }

        // 在水体内部且竖直速度接近 0 -> 像站在水面上
        double vy = player.getVelocity().getY();
        if (Math.abs(vy) < 0.04) {
            data.jesusTicks++;
        } else {
            data.jesusTicks = Math.max(0, data.jesusTicks - 1);
        }

        if (data.jesusTicks > s.jesusTicks) {
            int vl = plugin.violations().flag(player, CheckType.JESUS,
                    "水面站立 " + data.jesusTicks + "t");
            if (s.jesusSetback && vl > 0) {
                data.setback(player);
            }
            data.jesusTicks = 0;
        }
    }

    // ------------------------------------------------------------------
    // NoClip（卡进方块 / 穿墙）
    // ------------------------------------------------------------------
    private void checkNoClip(Player player, PlayerData data, Location to, boolean exempt) {
        Settings s = plugin.settings();
        if (exempt) {
            data.noclipTicks = 0;
            return;
        }

        Location eye = to.clone().add(0, 1.5, 0);
        Block insideEye = eye.getBlock();
        Block insideFeet = to.getBlock();

        boolean stuck = isSolidForNoClip(insideEye.getType()) || isSolidForNoClip(insideFeet.getType());

        if (!stuck) {
            data.noclipTicks = Math.max(0, data.noclipTicks - 2);
            return;
        }

        data.noclipTicks++;
        if (data.noclipTicks > 4) {
            int vl = plugin.violations().flag(player, CheckType.NOCLIP,
                    "位于 " + insideFeet.getType().name() + " 内部");
            if (s.noclipSetback && vl > 0) {
                data.setback(player);
            }
            data.noclipTicks = 0;
        }
    }

    private boolean isSolidForNoClip(Material material) {
        return material != null && material.isSolid() && !BlockUtil.isPassable(material);
    }

    // ------------------------------------------------------------------
    // 工具
    // ------------------------------------------------------------------

    /** 判断玩家是否站在地面上（结合下方方块，避免 isOnGround 在部分场景不准） */
    private boolean isOnGround(Player player, Location to) {
        if (player.isOnGround()) {
            return true;
        }
        Block below = to.getBlock().getRelative(0, -1, 0);
        if (below.getType().isSolid() && !BlockUtil.isPassable(below.getType())) {
            // 站在方块顶部附近
            return (to.getY() - Math.floor(to.getY())) < 0.02;
        }
        return false;
    }

    private String round(double value) {
        return String.valueOf(Math.round(value * 1000.0) / 1000.0);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        PlayerData data = plugin.dataOf(event.getPlayer());
        if (data != null) {
            data.lastTeleport = System.currentTimeMillis();
        }
    }
}
