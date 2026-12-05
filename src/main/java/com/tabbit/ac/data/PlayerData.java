package com.tabbit.ac.data;

import com.tabbit.ac.check.CheckType;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 单个玩家的运行时检测状态。
 * 所有字段都是内存态，不做持久化（除豁免外），重连即重置。
 */
public class PlayerData {

    public final UUID uuid;
    public String name;

    /** 每项检测的违规等级 */
    private final Map<CheckType, Integer> violations = new EnumMap<>(CheckType.class);
    /** 每项检测最后一次违规时间，用于自动衰减 */
    private final Map<CheckType, Long> lastFlagAt = new EnumMap<>(CheckType.class);
    /** 通用计数器（各类 buffer） */
    private final Map<String, Integer> buffers = new HashMap<>();
    /** 违规日志 */
    private final Deque<ViolationEntry> logs = new ArrayDeque<>();

    /** 是否接收违规提示（/ac alerts） */
    public boolean alertsOn = true;

    /** 豁免截止时间（毫秒），0 表示无豁免，Long.MAX_VALUE 表示永久 */
    private long exemptUntil = 0L;
    /** 豁免来源说明 */
    private String exemptReason = "";

    // ---------------- 移动 ----------------
    public Location lastGround;      // 最近一次站在地面上的位置（回拉用）
    public Location lastLocation;    // 上一次位置
    public int lastMoveTick = -1;    // 去重：同一 tick 只处理一次
    public long lastTeleport;        // 最近传送时间
    public int airTicks;             // 连续离地 tick
    public int hoverTicks;           // 空中悬停 tick
    public int riseTicks;            // 空中持续上升 tick
    public int speedBuffer;          // 超速缓冲
    public int jesusTicks;           // 水面站立 tick
    public int noclipTicks;          // 卡在方块里 tick
    public int groundTicks;          // 连续在地面 tick

    // ---------------- 战斗 ----------------
    public final Deque<Long> attackTimes = new ArrayDeque<>();   // 攻击时间戳（统计 CPS）
    public final Deque<Long> swingTimes = new ArrayDeque<>();    // 挥臂时间戳（连点）
    public final Map<UUID, Long> targets = new HashMap<>();      // 最近攻击目标
    public long lastAttack;
    public double lastYaw = Double.NaN;
    public double lastPitch = Double.NaN;
    public double aimGcd;            // 视角最小公约数
    public int aimSamples;

    // ---------------- 世界 ----------------
    public int stoneMined;
    public int oreMined;
    public int scaffoldBuffer;
    public int breakTick = -1;
    public int breaksThisTick;
    public final Deque<Long> breakTimes = new ArrayDeque<>();

    // ---------------- 聊天 ----------------
    public long lastChat;
    public String lastChatText = "";
    public int duplicateCount;

    public PlayerData(Player player) {
        this.uuid = player.getUniqueId();
        this.name = player.getName();
    }

    // ---------------- 违规等级 ----------------

    public int vl(CheckType type) {
        return violations.getOrDefault(type, 0);
    }

    public int addVl(CheckType type) {
        int next = vl(type) + 1;
        violations.put(type, next);
        lastFlagAt.put(type, System.currentTimeMillis());
        return next;
    }

    public void resetVl(CheckType type) {
        violations.put(type, 0);
        lastFlagAt.remove(type);
    }

    public void resetAllVl() {
        violations.clear();
        lastFlagAt.clear();
    }

    /** 超过 decayMillis 没有再次违规的检测，自动降一级，避免长时间误判积累 */
    public void decay(long decayMillis) {
        long now = System.currentTimeMillis();
        for (CheckType type : CheckType.values()) {
            int current = vl(type);
            if (current <= 0) {
                continue;
            }
            Long last = lastFlagAt.get(type);
            if (last != null && now - last >= decayMillis) {
                violations.put(type, current - 1);
                lastFlagAt.put(type, now);
            }
        }
    }

    // ---------------- buffer ----------------

    public int buffer(String key) {
        return buffers.getOrDefault(key, 0);
    }

    public int addBuffer(String key, int amount) {
        int next = Math.max(0, buffer(key) + amount);
        buffers.put(key, next);
        return next;
    }

    public void clearBuffer(String key) {
        buffers.remove(key);
    }

    // ---------------- 日志 ----------------

    public void log(ViolationEntry entry, int maxEntries) {
        logs.addFirst(entry);
        while (logs.size() > maxEntries) {
            logs.removeLast();
        }
    }

    public Deque<ViolationEntry> logs() {
        return logs;
    }

    // ---------------- 豁免 ----------------

    public boolean isExempt() {
        if (exemptUntil == 0L) {
            return false;
        }
        if (exemptUntil == Long.MAX_VALUE) {
            return true;
        }
        if (System.currentTimeMillis() > exemptUntil) {
            exemptUntil = 0L;
            exemptReason = "";
            return false;
        }
        return true;
    }

    public void setExempt(long until, String reason) {
        this.exemptUntil = until;
        this.exemptReason = reason == null ? "" : reason;
    }

    public long exemptUntil() {
        return exemptUntil;
    }

    public String exemptReason() {
        return exemptReason;
    }

    /** 回拉到最近的安全地面位置 */
    public void setback(Player player) {
        Location target = lastGround;
        if (target == null || target.getWorld() == null
                || !target.getWorld().equals(player.getWorld())) {
            return;
        }
        Location from = player.getLocation();
        if (from.distanceSquared(target) < 0.0001) {
            return;
        }
        player.setFallDistance(0f);
        player.teleport(target);
        player.setVelocity(new org.bukkit.util.Vector(0, 0, 0));
    }
}
