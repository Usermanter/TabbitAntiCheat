package com.tabbit.ac;

import com.tabbit.ac.check.CheckType;
import com.tabbit.ac.config.Settings;
import com.tabbit.ac.data.PlayerData;
import com.tabbit.ac.data.ViolationEntry;
import com.tabbit.ac.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 违规处理中枢：累计 VL、记录日志、广播提示、执行惩罚。
 */
public class ViolationManager {

    private final AntiCheatPlugin plugin;
    /** 防刷屏：key = uuid + check */
    private final Map<String, Long> lastAlertAt = new ConcurrentHashMap<>();
    /** 已执行过惩罚的玩家，避免重复踢出刷屏 */
    private final Map<UUID, Long> lastPunishAt = new ConcurrentHashMap<>();

    public ViolationManager(AntiCheatPlugin plugin) {
        this.plugin = plugin;
    }

    /** 检测是否跳过该玩家（后台豁免 / 权限豁免） */
    public boolean isBypassed(Player player) {
        if (player == null || !player.isOnline()) {
            return true;
        }
        if (player.hasPermission("anticheat.bypass")) {
            return true;
        }
        PlayerData data = plugin.dataOf(player);
        return data != null && data.isExempt();
    }

    /**
     * 上报一次违规。
     *
     * @param player 违规玩家
     * @param type   检测项
     * @param info   附加信息（显示在提示里）
     */
    public int flag(Player player, CheckType type, String info) {
        Settings settings = plugin.settings();
        if (player == null || !player.isOnline() || !settings.enabled(type)) {
            return 0;
        }
        if (isBypassed(player)) {
            return 0;
        }
        PlayerData data = plugin.dataOf(player);
        if (data == null) {
            return 0;
        }

        int vl = data.addVl(type);
        data.log(new ViolationEntry(System.currentTimeMillis(), type, vl, info), settings.maxLogEntries);

        sendAlert(player, type, vl, info);

        if (vl >= settings.maxVl(type)) {
            punish(player, type, vl, info);
        }
        return vl;
    }

    /** 广播违规提示给有权限的在线管理员 */
    private void sendAlert(Player player, CheckType type, int vl, String info) {
        Settings settings = plugin.settings();
        String key = player.getUniqueId() + ":" + type.name();
        long now = System.currentTimeMillis();
        Long last = lastAlertAt.get(key);
        if (last != null && now - last < settings.alertCooldown) {
            return;
        }
        lastAlertAt.put(key, now);

        String message = Text.color(settings.alertFormat
                .replace("%player%", player.getName())
                .replace("%check%", type.display())
                .replace("%vl%", String.valueOf(vl))
                .replace("%info%", info == null ? "" : info));

        for (Player online : Bukkit.getOnlinePlayers()) {
            if (!online.hasPermission("anticheat.alerts")) {
                continue;
            }
            PlayerData data = plugin.dataOf(online);
            if (data != null && !data.alertsOn) {
                continue;
            }
            online.sendMessage(message);
        }
        if (settings.logToConsole) {
            Bukkit.getConsoleSender().sendMessage(message);
        }
    }

    /** 达到阈值后的自动惩罚 */
    public void punish(Player player, CheckType type, int vl, String info) {
        Settings settings = plugin.settings();
        UUID uuid = player.getUniqueId();
        long now = System.currentTimeMillis();
        Long last = lastPunishAt.get(uuid);
        if (last != null && now - last < 3000L) {
            return;
        }
        lastPunishAt.put(uuid, now);

        String broadcast = Text.color(settings.punishBroadcast
                .replace("%player%", player.getName())
                .replace("%check%", type.display())
                .replace("%vl%", String.valueOf(vl)));

        Runnable task = () -> {
            for (String raw : settings.punishCommands) {
                String cmd = raw
                        .replace("%player%", player.getName())
                        .replace("%check%", type.display())
                        .replace("%vl%", String.valueOf(vl))
                        .replace("%info%", info == null ? "" : Text.strip(info));
                if (cmd.toLowerCase().startsWith("kick ")) {
                    player.kickPlayer(broadcast);
                    continue;
                }
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);
            }
        };

        if (Bukkit.isPrimaryThread()) {
            task.run();
        } else {
            Bukkit.getScheduler().runTask(plugin, task);
        }
    }

    /** 管理员手动惩罚 */
    public void manualPunish(Player target, String reason) {
        Settings settings = plugin.settings();
        String msg = Text.color(settings.punishBroadcast
                .replace("%player%", target.getName())
                .replace("%check%", reason == null ? "Manual" : reason)
                .replace("%vl%", "-"));
        target.kickPlayer(msg);
        plugin.getLogger().info("管理员手动惩罚: " + target.getName() + " (" + reason + ")");
    }

    public void clear(UUID uuid) {
        lastAlertAt.keySet().removeIf(key -> key.startsWith(uuid.toString()));
        lastPunishAt.remove(uuid);
    }
}
