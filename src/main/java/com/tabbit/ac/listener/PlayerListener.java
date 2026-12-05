package com.tabbit.ac.listener;

import com.tabbit.ac.AntiCheatPlugin;
import com.tabbit.ac.check.CheckType;
import com.tabbit.ac.config.Settings;
import com.tabbit.ac.data.PlayerData;
import com.tabbit.ac.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * 玩家上下线 / 反机器人。
 */
public class PlayerListener implements Listener {

    private final AntiCheatPlugin plugin;
    /** 进服时间戳，用于统计窗口内的进服人数 */
    private final Deque<Long> joinTimes = new ArrayDeque<>();

    public PlayerListener(AntiCheatPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPreJoin(org.bukkit.event.player.AsyncPlayerPreLoginEvent event) {
        Settings s = plugin.settings();
        if (!s.enabled(CheckType.ANTIBOT)) {
            return;
        }
        long now = System.currentTimeMillis();
        synchronized (joinTimes) {
            joinTimes.addLast(now);
            while (!joinTimes.isEmpty() && now - joinTimes.peekFirst() > s.antibotWindow * 1000L) {
                joinTimes.pollFirst();
            }
            if (joinTimes.size() > s.antibotMaxJoins) {
                event.disallow(org.bukkit.event.player.AsyncPlayerPreLoginEvent.Result.KICK_OTHER,
                        Text.color(s.antibotKick));
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        PlayerData data = plugin.dataOf(player);
        if (data == null) {
            return;
        }
        data.lastTeleport = System.currentTimeMillis();
        data.alertsOn = player.hasPermission("anticheat.alerts.auto");

        Settings s = plugin.settings();

        // 反机器人：进服 N tick 内完全不动 -> 告警
        if (s.enabled(CheckType.ANTIBOT)) {
            final int startTick = Bukkit.getCurrentTick();
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!player.isOnline()) {
                    return;
                }
                PlayerData current = plugin.dataOf(player);
                if (current == null) {
                    return;
                }
                // 位置几乎没变
                if (current.lastLocation != null
                        && current.lastLocation.distanceSquared(player.getLocation()) < 0.01
                        && Bukkit.getCurrentTick() - startTick >= s.antibotIdleTicks) {
                    plugin.violations().flag(player, CheckType.ANTIBOT,
                            "进服 " + s.antibotIdleTicks + "t 无移动");
                }
            }, Math.max(20, s.antibotIdleTicks) + 20L);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        plugin.removeData(event.getPlayer().getUniqueId());
    }
}
