package com.tabbit.ac.config;

import com.tabbit.ac.check.CheckType;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** 配置读取器：把 config.yml 拍平成字段，/ac reload 时整体重建。 */
public class Settings {

    // 全局
    public String prefix = "&8[&cAC&8] &r";
    public String alertFormat = "&c[AC] &f玩家 &e%player% &f涉嫌 &c%check% &f作弊 &7(VL %vl%) &8%info%";
    public long alertCooldown = 700L;
    public int maxLogEntries = 200;
    public boolean logToConsole = true;

    public List<String> punishCommands = new ArrayList<>();
    public String punishBroadcast = "&c[AC] &e%player% &f因 &c%check% &f被系统踢出";

    // 各检测
    private final java.util.EnumMap<CheckType, Boolean> enabled = new java.util.EnumMap<>(CheckType.class);
    private final java.util.EnumMap<CheckType, Integer> maxVl = new java.util.EnumMap<>(CheckType.class);

    // 移动
    public int flyHoverTicks = 8;
    public int flyRiseTicks = 16;
    public boolean flySetback = true;
    public double speedMax = 0.45;
    public double speedLiquidMultiplier = 1.9;
    public double speedIceMultiplier = 1.7;
    public boolean speedSetback = true;
    public int jesusTicks = 8;
    public boolean jesusSetback = true;
    public boolean noclipSetback = true;

    // 战斗
    public double killauraMaxAngle = 75.0;
    public int killauraMultiTargets = 4;
    public double aimbotGcd = 0.006;
    public int aimbotMinSamples = 40;
    public long aimbotCombatWindow = 8000L;
    public double reachMax = 3.15;
    public double reachPingCompensation = 0.35;
    public int autoclickerMaxCps = 16;
    public int autoclickerConsistMinCps = 8;
    public double autoclickerStddev = 6.0;
    public boolean criticalsCancelDamage = false;

    // 世界
    public int xrayMinStone = 120;
    public double xrayRatio = 0.12;
    public double scaffoldMaxAngle = 70.0;
    public int scaffoldBufferLimit = 4;
    public int nukerPerTick = 3;
    public int nukerPerSecond = 16;
    public boolean nukerCancel = true;

    // 聊天
    public long chatMinInterval = 700L;
    public int chatDuplicateLimit = 3;
    public double chatCapsRatio = 0.75;
    public boolean chatBlockAds = true;
    public boolean chatCancel = true;

    // 反机器人
    public int antibotWindow = 10;
    public int antibotMaxJoins = 12;
    public int antibotIdleTicks = 100;
    public String antibotKick = "&c服务器检测到异常连接，请稍后再试";

    // 客户端
    public boolean clientKick = true;
    public int[] clientRecheckTicks = {40, 100, 200};
    public String clientKickMessage = "&c检测到违规客户端";
    public List<String> clientSignatures = new ArrayList<>();
    public List<String> clientChannelSignatures = new ArrayList<>();

    public static Settings load(FileConfiguration cfg) {
        Settings s = new Settings();

        s.prefix = cfg.getString("settings.prefix", s.prefix);
        s.alertFormat = cfg.getString("settings.alert-format", s.alertFormat);
        s.alertCooldown = cfg.getLong("settings.alert-cooldown", s.alertCooldown);
        s.maxLogEntries = Math.max(10, cfg.getInt("settings.max-log-entries", s.maxLogEntries));
        s.logToConsole = cfg.getBoolean("settings.log-to-console", s.logToConsole);

        s.punishCommands = new ArrayList<>(cfg.getStringList("punish.commands"));
        if (s.punishCommands.isEmpty()) {
            s.punishCommands.add("kick %player% &c[AC] &f检测到作弊行为: &e%check%");
        }
        s.punishBroadcast = cfg.getString("punish.broadcast", s.punishBroadcast);

        for (CheckType type : CheckType.values()) {
            String base = "checks." + type.configKey();
            boolean on = cfg.getBoolean(base + ".enabled", true);
            int max = cfg.getInt(base + ".max-vl", 6);
            s.enabled.put(type, on);
            s.maxVl.put(type, Math.max(1, max));
        }

        s.flyHoverTicks = cfg.getInt("checks.fly.hover-ticks", s.flyHoverTicks);
        s.flyRiseTicks = cfg.getInt("checks.fly.rise-ticks", s.flyRiseTicks);
        s.flySetback = cfg.getBoolean("checks.fly.setback", s.flySetback);

        s.speedMax = cfg.getDouble("checks.speed.max-speed", s.speedMax);
        s.speedLiquidMultiplier = cfg.getDouble("checks.speed.liquid-multiplier", s.speedLiquidMultiplier);
        s.speedIceMultiplier = cfg.getDouble("checks.speed.ice-multiplier", s.speedIceMultiplier);
        s.speedSetback = cfg.getBoolean("checks.speed.setback", s.speedSetback);

        s.jesusTicks = cfg.getInt("checks.jesus.ticks", s.jesusTicks);
        s.jesusSetback = cfg.getBoolean("checks.jesus.setback", s.jesusSetback);
        s.noclipSetback = cfg.getBoolean("checks.noclip.setback", s.noclipSetback);

        s.killauraMaxAngle = cfg.getDouble("checks.killaura.max-angle", s.killauraMaxAngle);
        s.killauraMultiTargets = cfg.getInt("checks.killaura.multi-targets", s.killauraMultiTargets);

        s.aimbotGcd = cfg.getDouble("checks.aimbot.gcd-threshold", s.aimbotGcd);
        s.aimbotMinSamples = cfg.getInt("checks.aimbot.min-samples", s.aimbotMinSamples);
        s.aimbotCombatWindow = cfg.getLong("checks.aimbot.combat-window", s.aimbotCombatWindow);

        s.reachMax = cfg.getDouble("checks.reach.max-reach", s.reachMax);
        s.reachPingCompensation = cfg.getDouble("checks.reach.ping-compensation", s.reachPingCompensation);

        s.autoclickerMaxCps = cfg.getInt("checks.autoclicker.max-cps", s.autoclickerMaxCps);
        s.autoclickerConsistMinCps = cfg.getInt("checks.autoclicker.consist-min-cps", s.autoclickerConsistMinCps);
        s.autoclickerStddev = cfg.getDouble("checks.autoclicker.consist-stddev", s.autoclickerStddev);
        s.criticalsCancelDamage = cfg.getBoolean("checks.criticals.cancel-damage", s.criticalsCancelDamage);

        s.xrayMinStone = cfg.getInt("checks.xray.min-stone", s.xrayMinStone);
        s.xrayRatio = cfg.getDouble("checks.xray.ratio", s.xrayRatio);
        s.scaffoldMaxAngle = cfg.getDouble("checks.scaffold.max-angle", s.scaffoldMaxAngle);
        s.scaffoldBufferLimit = cfg.getInt("checks.scaffold.buffer", s.scaffoldBufferLimit);
        s.nukerPerTick = cfg.getInt("checks.nuker.per-tick", s.nukerPerTick);
        s.nukerPerSecond = cfg.getInt("checks.nuker.per-second", s.nukerPerSecond);
        s.nukerCancel = cfg.getBoolean("checks.nuker.cancel", s.nukerCancel);

        s.chatMinInterval = cfg.getLong("checks.chat.min-interval", s.chatMinInterval);
        s.chatDuplicateLimit = cfg.getInt("checks.chat.duplicate-limit", s.chatDuplicateLimit);
        s.chatCapsRatio = cfg.getDouble("checks.chat.caps-ratio", s.chatCapsRatio);
        s.chatBlockAds = cfg.getBoolean("checks.chat.block-advertisement", s.chatBlockAds);
        s.chatCancel = cfg.getBoolean("checks.chat.cancel", s.chatCancel);

        s.antibotWindow = cfg.getInt("checks.antibot.window", s.antibotWindow);
        s.antibotMaxJoins = cfg.getInt("checks.antibot.max-joins", s.antibotMaxJoins);
        s.antibotIdleTicks = cfg.getInt("checks.antibot.idle-ticks", s.antibotIdleTicks);
        s.antibotKick = cfg.getString("checks.antibot.kick-message", s.antibotKick);

        s.clientKick = cfg.getBoolean("client-check.kick", s.clientKick);
        List<Integer> recheck = cfg.getIntegerList("client-check.recheck-ticks");
        if (!recheck.isEmpty()) {
            s.clientRecheckTicks = recheck.stream().mapToInt(Integer::intValue).toArray();
        }
        s.clientKickMessage = cfg.getString("client-check.kick-message", s.clientKickMessage);
        s.clientSignatures = normalize(cfg.getStringList("client-check.signatures"));
        s.clientChannelSignatures = normalize(cfg.getStringList("client-check.channel-signatures"));

        return s;
    }

    private static List<String> normalize(List<String> input) {
        List<String> out = new ArrayList<>();
        for (String raw : input) {
            if (raw == null) {
                continue;
            }
            String trimmed = raw.trim().toLowerCase(Locale.ROOT);
            if (!trimmed.isEmpty()) {
                out.add(trimmed);
            }
        }
        return out;
    }

    public boolean enabled(CheckType type) {
        return enabled.getOrDefault(type, Boolean.TRUE);
    }

    public int maxVl(CheckType type) {
        return maxVl.getOrDefault(type, 6);
    }
}
