package com.tabbit.ac.listener;

import com.tabbit.ac.AntiCheatPlugin;
import com.tabbit.ac.check.CheckType;
import com.tabbit.ac.config.Settings;
import com.tabbit.ac.data.PlayerData;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * 聊天检测：刷屏 / 重复 / 全大写 / 广告。
 */
public class ChatListener implements Listener {

    /** 简易 IP / 域名 / QQ 群 广告特征 */
    private static final Pattern AD_PATTERN = Pattern.compile(
            "(?i)(\\b\\d{1,3}(\\.\\d{1,3}){3}\\b)"          // IP
                    + "|((https?://|www\\.)\\S+)"                 // 网址
                    + "|([a-z0-9-]+\\.(com|net|org|cn|xyz|top|vip|cc|io|me)\\b)" // 域名
                    + "|(群号\\s*[:：]?\\s*\\d{5,})"
                    + "|((加|进)(群|Q群)\\S*)"
    );

    private final AntiCheatPlugin plugin;

    public ChatListener(AntiCheatPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        if (player.hasPermission("anticheat.chat.bypass")) {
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
        if (!s.enabled(CheckType.CHAT)) {
            return;
        }

        String message = PlainTextComponentSerializer.plainText().serialize(event.message()).trim();
        if (message.isEmpty()) {
            return;
        }

        long now = System.currentTimeMillis();
        String reason = null;

        // 1) 频率
        if (data.lastChat > 0 && now - data.lastChat < s.chatMinInterval) {
            reason = "发送过快 " + (now - data.lastChat) + "ms";
        }

        // 2) 重复内容
        if (reason == null) {
            if (message.equalsIgnoreCase(data.lastChatText)) {
                data.duplicateCount++;
                if (data.duplicateCount >= s.chatDuplicateLimit) {
                    reason = "重复刷屏 x" + data.duplicateCount;
                    data.duplicateCount = 0;
                }
            } else {
                data.duplicateCount = 0;
            }
        }

        // 3) 全大写
        if (reason == null && message.length() >= 12 && capsRatio(message) > s.chatCapsRatio) {
            reason = "大写刷屏";
        }

        // 4) 广告
        if (reason == null && s.chatBlockAds && AD_PATTERN.matcher(message).find()) {
            reason = "疑似广告";
        }

        data.lastChat = now;
        data.lastChatText = message;

        if (reason != null) {
            plugin.violations().flag(player, CheckType.CHAT, reason);
            if (s.chatCancel) {
                event.setCancelled(true);
            }
        }
    }

    private double capsRatio(String text) {
        int letters = 0;
        int caps = 0;
        for (char c : text.toCharArray()) {
            if (Character.isLetter(c)) {
                letters++;
                if (Character.isUpperCase(c)) {
                    caps++;
                }
            }
        }
        if (letters < 6) {
            return 0;
        }
        return (double) caps / letters;
    }
}
