package com.tabbit.ac.listener;

import com.tabbit.ac.AntiCheatPlugin;
import com.tabbit.ac.check.CheckType;
import com.tabbit.ac.config.Settings;
import com.tabbit.ac.data.PlayerData;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerAnimationType;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;

/**
 * 战斗检测：KillAura / AimBot / Reach / AutoClicker / Criticals。
 */
public class CombatListener implements Listener {

    private final AntiCheatPlugin plugin;

    public CombatListener(AntiCheatPlugin plugin) {
        this.plugin = plugin;
    }

    // ------------------------------------------------------------------
    // Reach / KillAura / Criticals
    // ------------------------------------------------------------------
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player player)) {
            return;
        }
        if (!(event.getEntity() instanceof LivingEntity target)) {
            return;
        }
        if (player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        if (plugin.violations().isBypassed(player)) {
            return;
        }

        PlayerData data = plugin.dataOf(player);
        if (data == null) {
            return;
        }
        Settings s = plugin.settings();

        long now = System.currentTimeMillis();
        data.lastAttack = now;

        // ---- Reach ----
        if (s.enabled(CheckType.REACH)) {
            checkReach(player, target, data, now);
        }

        // ---- KillAura（角度 + 多目标） ----
        if (s.enabled(CheckType.KILLAURA)) {
            checkKillAura(player, target, data, now);
        }

        // ---- Criticals ----
        if (s.enabled(CheckType.CRITICALS) && event.isCritical()) {
            checkCriticals(player, data, event);
        }
    }

    private void checkReach(Player player, LivingEntity target, PlayerData data, long now) {
        Settings s = plugin.settings();

        Location eye = player.getEyeLocation();
        BoundingBox box = target.getBoundingBox();
        double distance = distanceToBox(eye.toVector(), box);

        // 延迟补偿：高 ping 玩家位置有偏差
        int ping = Math.max(0, player.getPing());
        double allowance = s.reachMax + (ping / 100.0) * s.reachPingCompensation;

        if (distance > allowance) {
            plugin.violations().flag(player, CheckType.REACH,
                    "距离 " + round(distance) + " > " + round(allowance) + " (ping " + ping + ")");
        }
    }

    /** 眼睛坐标到实体碰撞箱的最近距离 */
    private double distanceToBox(Vector point, BoundingBox box) {
        double dx = 0;
        if (point.getX() < box.getMinX()) {
            dx = box.getMinX() - point.getX();
        } else if (point.getX() > box.getMaxX()) {
            dx = point.getX() - box.getMaxX();
        }
        double dy = 0;
        if (point.getY() < box.getMinY()) {
            dy = box.getMinY() - point.getY();
        } else if (point.getY() > box.getMaxY()) {
            dy = point.getY() - box.getMaxY();
        }
        double dz = 0;
        if (point.getZ() < box.getMinZ()) {
            dz = box.getMinZ() - point.getZ();
        } else if (point.getZ() > box.getMaxZ()) {
            dz = point.getZ() - box.getMaxZ();
        }
        if (dx == 0 && dy == 0 && dz == 0) {
            return 0;
        }
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private void checkKillAura(Player player, LivingEntity target, PlayerData data, long now) {
        Settings s = plugin.settings();

        Location eye = player.getEyeLocation();
        Vector look = eye.getDirection().normalize();
        Vector toTarget = target.getLocation().add(0, target.getHeight() / 2.0, 0)
                .toVector().subtract(eye.toVector());

        if (toTarget.lengthSquared() > 1.0E-6) {
            toTarget.normalize();
            double dot = Math.max(-1.0, Math.min(1.0, look.dot(toTarget)));
            double angle = Math.toDegrees(Math.acos(dot));

            if (angle > s.killauraMaxAngle) {
                plugin.violations().flag(player, CheckType.KILLAURA,
                        "视角偏差 " + round(angle) + "°");
            }
        }

        // 多目标：1 秒内攻击的独立目标数量
        data.targets.put(target.getUniqueId(), now);
        data.targets.entrySet().removeIf(e -> now - e.getValue() > 1000L);
        if (data.targets.size() > s.killauraMultiTargets) {
            plugin.violations().flag(player, CheckType.KILLAURA,
                    "1秒内攻击 " + data.targets.size() + " 个目标");
            data.targets.clear();
        }
    }

    private void checkCriticals(Player player, PlayerData data, EntityDamageByEntityEvent event) {
        Settings s = plugin.settings();
        // 原版暴击条件：下落中、非地面、非载具、非攀爬、非液体、无失明
        boolean legit = player.getFallDistance() > 0.0f
                && !player.isOnGround()
                && !player.isInsideVehicle()
                && !player.isSprinting()
                && !player.isClimbing();

        if (legit) {
            return;
        }

        plugin.violations().flag(player, CheckType.CRITICALS,
                "fall=" + round(player.getFallDistance()) + " ground=" + player.isOnGround());

        if (s.criticalsCancelDamage) {
            event.setCancelled(true);
        }
    }

    // ------------------------------------------------------------------
    // AutoClicker / AimBot（基于挥臂与视角变化）
    // ------------------------------------------------------------------
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSwing(PlayerAnimationEvent event) {
        if (event.getAnimationType() != PlayerAnimationType.ARM_SWING) {
            return;
        }
        Player player = event.getPlayer();
        if (player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        if (plugin.violations().isBypassed(player)) {
            return;
        }
        PlayerData data = plugin.dataOf(player);
        if (data == null) {
            return;
        }

        long now = System.currentTimeMillis();
        Settings s = plugin.settings();

        if (s.enabled(CheckType.AUTOCLICKER)) {
            checkAutoClicker(player, data, now);
        }
        if (s.enabled(CheckType.AIMBOT)) {
            checkAim(player, data, now);
        }
    }

    private void checkAutoClicker(Player player, PlayerData data, long now) {
        Settings s = plugin.settings();
        Deque<Long> swings = data.swingTimes;
        swings.addLast(now);
        while (!swings.isEmpty() && now - swings.peekFirst() > 1000L) {
            swings.pollFirst();
        }

        int cps = swings.size();
        if (cps > s.autoclickerMaxCps) {
            plugin.violations().flag(player, CheckType.AUTOCLICKER, "CPS " + cps);
            return;
        }
        if (cps < s.autoclickerConsistMinCps || swings.size() < 8) {
            return;
        }

        // 间隔标准差：机器点击间隔几乎恒定
        double mean = 0;
        int count = 0;
        Long prev = null;
        java.util.List<Long> intervals = new java.util.ArrayList<>();
        for (Long t : swings) {
            if (prev != null) {
                intervals.add(t - prev);
                mean += (t - prev);
                count++;
            }
            prev = t;
        }
        if (count < 6) {
            return;
        }
        mean /= count;
        double variance = 0;
        for (long interval : intervals) {
            double diff = interval - mean;
            variance += diff * diff;
        }
        double stddev = Math.sqrt(variance / count);

        if (stddev < s.autoclickerStddev) {
            int buffer = data.addBuffer("autoclicker", 1);
            if (buffer >= 3) {
                plugin.violations().flag(player, CheckType.AUTOCLICKER,
                        "间隔标准差 " + round(stddev) + "ms, CPS " + cps);
                data.clearBuffer("autoclicker");
            }
        } else {
            data.addBuffer("autoclicker", -1);
        }
    }

    private void checkAim(Player player, PlayerData data, long now) {
        Settings s = plugin.settings();
        Location loc = player.getLocation();
        double yaw = loc.getYaw();
        double pitch = loc.getPitch();

        if (Double.isNaN(data.lastYaw)) {
            data.lastYaw = yaw;
            data.lastPitch = pitch;
            return;
        }

        double dYaw = Math.abs(wrapDegrees(yaw - data.lastYaw));
        double dPitch = Math.abs(pitch - data.lastPitch);
        data.lastYaw = yaw;
        data.lastPitch = pitch;

        // 只在战斗中采样，避免挂机转头污染数据
        if (now - data.lastAttack > s.aimbotCombatWindow) {
            data.aimSamples = 0;
            data.aimGcd = 0;
            return;
        }
        if (dYaw < 0.001 && dPitch < 0.001) {
            return;
        }

        double gcd = gcdOf(dYaw, dPitch);
        if (gcd <= 0) {
            return;
        }
        if (data.aimGcd <= 0) {
            data.aimGcd = gcd;
        } else {
            data.aimGcd = gcdOf(data.aimGcd, gcd);
        }
        data.aimSamples++;

        if (data.aimSamples >= s.aimbotMinSamples && data.aimGcd > 0 && data.aimGcd < s.aimbotGcd) {
            plugin.violations().flag(player, CheckType.AIMBOT,
                    "鼠标增量 GCD " + String.format("%.5f", data.aimGcd)
                            + " / " + data.aimSamples + " 样本");
            data.aimSamples = 0;
            data.aimGcd = 0;
        }
    }

    private double wrapDegrees(double angle) {
        double a = angle % 360.0;
        if (a >= 180.0) {
            a -= 360.0;
        }
        if (a < -180.0) {
            a += 360.0;
        }
        return a;
    }

    private double gcdOf(double a, double b) {
        a = Math.abs(a);
        b = Math.abs(b);
        for (int i = 0; i < 32 && b > 1.0E-6; i++) {
            double temp = b;
            b = a % b;
            a = temp;
        }
        return a;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        PlayerData data = plugin.dataOf(event.getPlayer());
        if (data != null) {
            data.targets.clear();
            data.attackTimes.clear();
            data.swingTimes.clear();
        }
    }

    private String round(double value) {
        return String.valueOf(Math.round(value * 100.0) / 100.0);
    }
}
