package com.tabbit.ac.listener;

import com.tabbit.ac.AntiCheatPlugin;
import com.tabbit.ac.check.CheckType;
import com.tabbit.ac.config.Settings;
import com.tabbit.ac.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRegisterChannelEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 客户端检测：识别 Wurst / Meteor 等作弊端。
 *
 * <p>原理：
 * <ul>
 *   <li>FML/Forge 客户端会通过 minecraft:brand 上报 "fml,forge" / "fabric" 等 brand；</li>
 *   <li>部分作弊端会注册自定义插件消息频道（PlayerRegisterChannelEvent）；</li>
 *   <li>进服后会再次复查（brand 存在延迟上报）。</li>
 * </ul>
 * 注意：原版 Vanilla 与整合包共用同一 brand，仅能识别"明确写在 brand / 频道里"的名字，
 * 无法读取客户端 mods 列表（服务端无此能力）。
 */
public class ClientListener implements Listener {

    private final AntiCheatPlugin plugin;
    private final Map<UUID, String> detected = new ConcurrentHashMap<>();
    /** 已执行过踢出，避免重复 */
    private final Map<UUID, Boolean> kicked = new HashMap<>();

    public ClientListener(AntiCheatPlugin plugin) {
        this.plugin = plugin;
    }

    public void reloadSignatures() {
        detected.clear();
        kicked.clear();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Settings s = plugin.settings();

        // 立即检查一次（FML 客户端在握手阶段已经带上 brand）
        Bukkit.getScheduler().runTaskLater(plugin, () -> inspect(player, "join"), 2L);

        // 延迟复查：brand 可能在登录后才完整
        if (s.clientRecheckTicks != null) {
            for (int tick : s.clientRecheckTicks) {
                Bukkit.getScheduler().runTaskLater(plugin, () -> inspect(player, "recheck@" + tick), tick);
            }
        }
    }

    /** 客户端注册自定义频道（只有 mod 客户端才会注册非原版频道） */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onChannel(PlayerRegisterChannelEvent event) {
        Settings s = plugin.settings();
        if (!s.enabled(CheckType.CLIENT)) {
            return;
        }
        String channel = event.getChannel() == null
                ? ""
                : event.getChannel().toLowerCase(Locale.ROOT);

        for (String signature : s.clientChannelSignatures) {
            if (!signature.isEmpty() && channel.contains(signature)) {
                markAndKick(event.getPlayer(), "channel:" + event.getChannel());
                return;
            }
        }
    }

    /** 检查玩家的客户端 brand 与已注册频道 */
    public void inspect(Player player, String phase) {
        if (player == null || !player.isOnline()) {
            return;
        }
        Settings s = plugin.settings();
        if (!s.enabled(CheckType.CLIENT)) {
            return;
        }
        if (player.hasPermission("anticheat.client.bypass")) {
            return;
        }
        UUID uuid = player.getUniqueId();
        if (kicked.containsKey(uuid)) {
            return;
        }

        // 1) brand
        String brand = player.getClientBrandName();
        if (brand != null && !brand.isEmpty()) {
            String lower = brand.toLowerCase(Locale.ROOT);
            for (String signature : s.clientSignatures) {
                if (lower.contains(signature)) {
                    markAndKick(player, brand);
                    return;
                }
            }
        }

        // 2) 已注册频道
        for (String channel : player.getListeningPluginChannels()) {
            if (channel == null) {
                continue;
            }
            String lower = channel.toLowerCase(Locale.ROOT);
            for (String signature : s.clientChannelSignatures) {
                if (lower.contains(signature)) {
                    markAndKick(player, "channel:" + channel);
                    return;
                }
            }
        }
    }

    private void markAndKick(Player player, String client) {
        Settings s = plugin.settings();
        UUID uuid = player.getUniqueId();
        if (kicked.containsKey(uuid)) {
            return;
        }
        detected.put(uuid, client);
        kicked.put(uuid, Boolean.TRUE);

        plugin.violations().flag(player, CheckType.CLIENT, client);
        plugin.getLogger().warning("检测到违规客户端: " + player.getName() + " -> " + client);

        if (!s.clientKick) {
            return;
        }

        String message = s.clientKickMessage.replace("%client%", client);
        Runnable kick = () -> {
            if (player.isOnline()) {
                player.kickPlayer(Text.color(message));
            }
        };
        if (Bukkit.isPrimaryThread()) {
            kick.run();
        } else {
            Bukkit.getScheduler().runTask(plugin, kick);
        }
    }

    public String detectedClient(UUID uuid) {
        return detected.get(uuid);
    }

    /** 供指令使用：列出当前所有被识别为违规客户端的玩家 */
    public Map<UUID, String> detectedAll() {
        return detected;
    }
}
