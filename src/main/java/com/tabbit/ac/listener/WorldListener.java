package com.tabbit.ac.listener;

import com.tabbit.ac.AntiCheatPlugin;
import com.tabbit.ac.check.CheckType;
import com.tabbit.ac.config.Settings;
import com.tabbit.ac.data.PlayerData;
import com.tabbit.ac.util.BlockUtil;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.util.Vector;

/**
 * 世界交互检测：XRay / Scaffold / Nuker。
 */
public class WorldListener implements Listener {

    private final AntiCheatPlugin plugin;

    public WorldListener(AntiCheatPlugin plugin) {
        this.plugin = plugin;
    }

    // ------------------------------------------------------------------
    // Nuker + XRay 统计
    // ------------------------------------------------------------------
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        if (player.getGameMode() != GameMode.SURVIVAL) {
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

        // ---- Nuker ----
        if (s.enabled(CheckType.NUKER)) {
            int tick = org.bukkit.Bukkit.getCurrentTick();
            if (data.breakTick != tick) {
                data.breakTick = tick;
                data.breaksThisTick = 0;
            }
            data.breaksThisTick++;

            data.breakTimes.addLast(now);
            while (!data.breakTimes.isEmpty() && now - data.breakTimes.peekFirst() > 1000L) {
                data.breakTimes.pollFirst();
            }

            boolean tooFastTick = data.breaksThisTick > s.nukerPerTick;
            boolean tooFastSecond = data.breakTimes.size() > s.nukerPerSecond;

            if (tooFastTick || tooFastSecond) {
                plugin.violations().flag(player, CheckType.NUKER,
                        "tick内 " + data.breaksThisTick + " 个 / 1秒内 " + data.breakTimes.size() + " 个");
                if (s.nukerCancel) {
                    event.setCancelled(true);
                }
            }
        }

        // ---- XRay 统计 ----
        if (s.enabled(CheckType.XRAY)) {
            Block block = event.getBlock();
            if (BlockUtil.isOre(block.getType())) {
                data.oreMined++;
            } else if (BlockUtil.isStoneLike(block.getType())) {
                data.stoneMined++;
            }
            int total = data.stoneMined + data.oreMined;
            if (total >= s.xrayMinStone && total % 40 == 0) {
                double ratio = (double) data.oreMined / total;
                if (ratio > s.xrayRatio) {
                    plugin.violations().flag(player, CheckType.XRAY,
                            "矿石占比 " + String.format("%.1f%%", ratio * 100)
                                    + " (" + data.oreMined + "/" + total + ")");
                }
            }
        }
    }

    // ------------------------------------------------------------------
    // Scaffold（自动搭桥）
    // ------------------------------------------------------------------
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        Player player = event.getPlayer();
        if (plugin.violations().isBypassed(player)) {
            return;
        }
        PlayerData data = plugin.dataOf(player);
        if (data == null) {
            return;
        }
        Settings s = plugin.settings();
        if (!s.enabled(CheckType.SCAFFOLD)) {
            return;
        }
        if (player.getGameMode() != GameMode.SURVIVAL) {
            return;
        }

        Block placed = event.getBlockPlaced();
        Location eye = player.getEyeLocation();
        Location playerLoc = player.getLocation();

        // 判断是否放在了脚下 / 脚下延伸的位置
        double dz = placed.getY() - playerLoc.getY();
        boolean underFeet = dz <= 0.2 && dz >= -2.5;
        if (!underFeet) {
            data.addBuffer("scaffold", -1);
            return;
        }

        // 视线与"眼睛->方块中心"方向夹角
        Vector look = eye.getDirection().normalize();
        Vector toBlock = placed.getLocation().add(0.5, 0.5, 0.5).toVector()
                .subtract(eye.toVector());
        if (toBlock.lengthSquared() < 1.0E-6) {
            return;
        }
        toBlock.normalize();
        double dot = Math.max(-1.0, Math.min(1.0, look.dot(toBlock)));
        double angle = Math.toDegrees(Math.acos(dot));

        // 只统计"桥面方向"（水平放置），避免误伤正常下挖搭梯子
        boolean horizontal = placed.getLocation().add(0.5, 0.5, 0.5)
                .distanceSquared(playerLoc.clone().add(0, 1, 0)) > 1.2;
        if (!horizontal) {
            return;
        }

        if (angle > s.scaffoldMaxAngle) {
            int buffer = data.addBuffer("scaffold", 1);
            if (buffer >= s.scaffoldBufferLimit) {
                plugin.violations().flag(player, CheckType.SCAFFOLD,
                        "侧身放置 " + String.valueOf(Math.round(angle)) + "° x" + buffer);
                data.clearBuffer("scaffold");
            }
        } else {
            data.addBuffer("scaffold", -1);
        }
    }

    private String round(double value) {
        return String.valueOf(Math.round(value * 1000.0) / 1000.0);
    }
}
