package com.tabbit.ac.command;

import com.tabbit.ac.AntiCheatPlugin;
import com.tabbit.ac.check.CheckType;
import com.tabbit.ac.config.Settings;
import com.tabbit.ac.data.PlayerData;
import com.tabbit.ac.data.ViolationEntry;
import com.tabbit.ac.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * /ac 指令实现。
 *
 * <pre>
 * /ac alerts            开关违规提示
 * /ac reload            重载配置
 * /ac logs &lt;玩家&gt;       查看违规记录
 * /ac exempt &lt;玩家&gt; [时长]  给予豁免
 * /ac unexempt &lt;玩家&gt;   取消豁免
 * /ac punish &lt;玩家&gt; [原因]  手动惩罚
 * /ac checks            查看检测开关
 * /ac info &lt;玩家&gt;       查看玩家状态
 * /ac reset &lt;玩家&gt;      清空违规计数
 * </pre>
 */
public class AntiCheatCommand implements CommandExecutor, TabCompleter {

    private final AntiCheatPlugin plugin;

    public AntiCheatCommand(AntiCheatPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!sender.hasPermission("anticheat.use")) {
            sender.sendMessage(Text.color("&c你没有权限使用该指令。"));
            return true;
        }
        if (args.length == 0) {
            help(sender, label);
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "alerts" -> alerts(sender);
            case "reload" -> reload(sender);
            case "logs" -> logs(sender, args);
            case "exempt", "bypass" -> exempt(sender, args);
            case "unexempt", "unbypass" -> unexempt(sender, args);
            case "punish", "kick" -> punish(sender, args);
            case "checks" -> checks(sender);
            case "info" -> info(sender, args);
            case "reset" -> reset(sender, args);
            case "help" -> help(sender, label);
            default -> help(sender, label);
        }
        return true;
    }

    // ------------------------------------------------------------------

    private void help(CommandSender sender, String label) {
        Settings s = plugin.settings();
        sender.sendMessage(Text.color("&8&m----------&r &c&lTabbitAntiCheat &8&m----------"));
        sender.sendMessage(Text.color("&e/" + label + " alerts &7- 开关违规提示"));
        sender.sendMessage(Text.color("&e/" + label + " reload &7- 重载 config.yml"));
        sender.sendMessage(Text.color("&e/" + label + " logs <玩家> &7- 查看违规记录"));
        sender.sendMessage(Text.color("&e/" + label + " exempt <玩家> [秒] &7- 给予豁免权"));
        sender.sendMessage(Text.color("&e/" + label + " unexempt <玩家> &7- 取消豁免"));
        sender.sendMessage(Text.color("&e/" + label + " punish <玩家> [原因] &7- 手动惩罚"));
        sender.sendMessage(Text.color("&e/" + label + " checks &7- 查看各项检测开关"));
        sender.sendMessage(Text.color("&e/" + label + " info <玩家> &7- 查看玩家状态"));
        sender.sendMessage(Text.color("&e/" + label + " reset <玩家> &7- 清空违规计数"));
        sender.sendMessage(Text.color("&8&m------------------------------------"));
    }

    private void alerts(CommandSender sender) {
        if (!sender.hasPermission("anticheat.alerts")) {
            sender.sendMessage(Text.color("&c你没有权限接收违规提示。"));
            return;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Text.color("&c控制台始终接收提示。"));
            return;
        }
        PlayerData data = plugin.dataOf(player);
        if (data == null) {
            return;
        }
        data.alertsOn = !data.alertsOn;
        player.sendMessage(Text.color(plugin.settings().prefix
                + (data.alertsOn ? "&a已开启&f违规提示。" : "&c已关闭&f违规提示。")));
    }

    private void reload(CommandSender sender) {
        if (!sender.hasPermission("anticheat.reload")) {
            sender.sendMessage(Text.color("&c你没有权限。"));
            return;
        }
        try {
            plugin.reload();
            sender.sendMessage(Text.color(plugin.settings().prefix + "&a配置已重新加载。"));
        } catch (Exception ex) {
            sender.sendMessage(Text.color(plugin.settings().prefix + "&c重载失败: " + ex.getMessage()));
            plugin.getLogger().warning("重载失败: " + ex);
        }
    }

    private void logs(CommandSender sender, String[] args) {
        if (!sender.hasPermission("anticheat.logs")) {
            sender.sendMessage(Text.color("&c你没有权限。"));
            return;
        }
        if (args.length < 2) {
            sender.sendMessage(Text.color("&c用法: /ac logs <玩家>"));
            return;
        }
        PlayerData data = findData(args[1]);
        if (data == null) {
            sender.sendMessage(Text.color("&c找不到该玩家的数据（需在线或其数据已加载）。"));
            return;
        }
        sender.sendMessage(Text.color("&8&m------&r &c" + data.name + " &7的违规记录 &8&m------"));
        if (data.logs().isEmpty()) {
            sender.sendMessage(Text.color("&a无违规记录。"));
            return;
        }
        int shown = 0;
        for (ViolationEntry entry : data.logs()) {
            if (shown >= 20) {
                break;
            }
            sender.sendMessage(Text.color("&7" + Text.formatTime(entry.time())
                    + " &c" + entry.check().display()
                    + " &7VL" + entry.vl()
                    + " &8" + entry.info()));
            shown++;
        }
        sender.sendMessage(Text.color("&7共 &e" + data.logs().size() + " &7条记录，显示最近 " + shown + " 条。"));
    }

    private void exempt(CommandSender sender, String[] args) {
        if (!sender.hasPermission("anticheat.exempt")) {
            sender.sendMessage(Text.color("&c你没有权限。"));
            return;
        }
        if (args.length < 2) {
            sender.sendMessage(Text.color("&c用法: /ac exempt <玩家> [秒数]"));
            return;
        }
        PlayerData data = findData(args[1]);
        if (data == null) {
            sender.sendMessage(Text.color("&c找不到该玩家。"));
            return;
        }
        long until = Long.MAX_VALUE;
        String desc = "永久";
        if (args.length >= 3) {
            try {
                long seconds = Long.parseLong(args[2]);
                until = System.currentTimeMillis() + seconds * 1000L;
                desc = seconds + " 秒";
            } catch (NumberFormatException ex) {
                sender.sendMessage(Text.color("&c时长必须是数字（秒）。"));
                return;
            }
        }
        data.setExempt(until, sender.getName());
        data.resetAllVl();
        sender.sendMessage(Text.color(plugin.settings().prefix
                + "&a已给予 &e" + data.name + " &a豁免权 &7(" + desc + "&7)"));
    }

    private void unexempt(CommandSender sender, String[] args) {
        if (!sender.hasPermission("anticheat.exempt")) {
            sender.sendMessage(Text.color("&c你没有权限。"));
            return;
        }
        if (args.length < 2) {
            sender.sendMessage(Text.color("&c用法: /ac unexempt <玩家>"));
            return;
        }
        PlayerData data = findData(args[1]);
        if (data == null) {
            sender.sendMessage(Text.color("&c找不到该玩家。"));
            return;
        }
        data.setExempt(0L, "");
        sender.sendMessage(Text.color(plugin.settings().prefix
                + "&c已取消 &e" + data.name + " &c的豁免权。"));
    }

    private void punish(CommandSender sender, String[] args) {
        if (!sender.hasPermission("anticheat.punish")) {
            sender.sendMessage(Text.color("&c你没有权限。"));
            return;
        }
        if (args.length < 2) {
            sender.sendMessage(Text.color("&c用法: /ac punish <玩家> [原因]"));
            return;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            sender.sendMessage(Text.color("&c该玩家不在线。"));
            return;
        }
        String reason = args.length >= 3
                ? String.join(" ", Arrays.copyOfRange(args, 2, args.length))
                : "Manual";
        plugin.violations().manualPunish(target, reason);
        sender.sendMessage(Text.color(plugin.settings().prefix
                + "&a已惩罚 &e" + target.getName() + " &7(" + reason + ")"));
    }

    private void checks(CommandSender sender) {
        Settings s = plugin.settings();
        sender.sendMessage(Text.color("&8&m------&r &c检测项目 &8&m------"));
        for (CheckType type : CheckType.values()) {
            boolean on = s.enabled(type);
            sender.sendMessage(Text.color((on ? "&a✔ " : "&c✘ ")
                    + "&f" + type.label()
                    + " &7max-vl=" + s.maxVl(type)));
        }
    }

    private void info(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(Text.color("&c用法: /ac info <玩家>"));
            return;
        }
        PlayerData data = findData(args[1]);
        if (data == null) {
            sender.sendMessage(Text.color("&c找不到该玩家。"));
            return;
        }
        Player online = Bukkit.getPlayer(data.uuid);
        sender.sendMessage(Text.color("&8&m------&r &c" + data.name + " &8&m------"));
        sender.sendMessage(Text.color("&7在线: &f" + (online != null)
                + " &7豁免: &f" + (data.isExempt() ? "是" : "否")
                + (data.exemptReason().isEmpty() ? "" : " &7(" + data.exemptReason() + ")")));
        if (online != null) {
            sender.sendMessage(Text.color("&7客户端: &f"
                    + (online.getClientBrandName() == null ? "未知" : online.getClientBrandName())
                    + " &7Ping: &f" + online.getPing()));
        }
        StringBuilder sb = new StringBuilder();
        for (CheckType type : CheckType.values()) {
            int vl = data.vl(type);
            if (vl > 0) {
                sb.append("&e").append(type.display()).append("&7=").append(vl).append(" ");
            }
        }
        sender.sendMessage(Text.color(sb.length() == 0 ? "&a所有检测均为 0" : sb.toString().trim()));
    }

    private void reset(CommandSender sender, String[] args) {
        if (!sender.hasPermission("anticheat.exempt")) {
            sender.sendMessage(Text.color("&c你没有权限。"));
            return;
        }
        if (args.length < 2) {
            sender.sendMessage(Text.color("&c用法: /ac reset <玩家>"));
            return;
        }
        PlayerData data = findData(args[1]);
        if (data == null) {
            sender.sendMessage(Text.color("&c找不到该玩家。"));
            return;
        }
        data.resetAllVl();
        data.logs().clear();
        sender.sendMessage(Text.color(plugin.settings().prefix
                + "&a已清空 &e" + data.name + " &a的违规数据。"));
    }

    // ------------------------------------------------------------------

    private PlayerData findData(String name) {
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) {
            return plugin.dataOf(online);
        }
        for (PlayerData data : plugin.allData().values()) {
            if (data.name.equalsIgnoreCase(name)) {
                return data;
            }
        }
        return null;
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                      @NotNull String alias, @NotNull String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            for (String sub : Arrays.asList("alerts", "reload", "logs", "exempt", "unexempt",
                    "punish", "checks", "info", "reset", "help")) {
                if (sub.startsWith(args[0].toLowerCase(Locale.ROOT))) {
                    out.add(sub);
                }
            }
            return out;
        }
        if (args.length == 2) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            if (Arrays.asList("logs", "exempt", "unexempt", "punish", "info", "reset").contains(sub)) {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    if (player.getName().toLowerCase(Locale.ROOT)
                            .startsWith(args[1].toLowerCase(Locale.ROOT))) {
                        out.add(player.getName());
                    }
                }
            }
        }
        return out;
    }
}
