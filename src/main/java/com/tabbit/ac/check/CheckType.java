package com.tabbit.ac.check;

/**
 * 所有检测项。
 * configKey 与 config.yml 中 checks.&lt;key&gt; 一一对应。
 */
public enum CheckType {

    // ---- 移动 ----
    FLY("fly", "Fly", "飞行", Category.MOVEMENT),
    SPEED("speed", "Speed", "加速", Category.MOVEMENT),
    JESUS("jesus", "Jesus", "水上行走", Category.MOVEMENT),
    NOCLIP("noclip", "NoClip", "穿墙", Category.MOVEMENT),

    // ---- 战斗 ----
    KILLAURA("killaura", "KillAura", "杀戮光环", Category.COMBAT),
    AIMBOT("aimbot", "AimBot", "自动瞄准", Category.COMBAT),
    REACH("reach", "Reach", "攻击距离", Category.COMBAT),
    AUTOCLICKER("autoclicker", "AutoClicker", "自动连点", Category.COMBAT),
    CRITICALS("criticals", "Criticals", "假暴击", Category.COMBAT),

    // ---- 世界交互 ----
    XRAY("xray", "XRay", "矿物透视", Category.WORLD),
    SCAFFOLD("scaffold", "Scaffold", "自动搭桥", Category.WORLD),
    NUKER("nuker", "Nuker", "瞬间破坏", Category.WORLD),

    // ---- 综合 ----
    CHAT("chat", "Chat", "刷屏/广告", Category.MISC),
    ANTIBOT("antibot", "AntiBot", "机器人", Category.MISC),
    CLIENT("client-check", "BadClient", "违规客户端", Category.MISC);

    public enum Category {
        MOVEMENT, COMBAT, WORLD, MISC
    }

    private final String configKey;
    private final String display;
    private final String chinese;
    private final Category category;

    CheckType(String configKey, String display, String chinese, Category category) {
        this.configKey = configKey;
        this.display = display;
        this.chinese = chinese;
        this.category = category;
    }

    public String configKey() {
        return configKey;
    }

    public String display() {
        return display;
    }

    public String chinese() {
        return chinese;
    }

    public Category category() {
        return category;
    }

    public String label() {
        return display + "(" + chinese + ")";
    }

    public static CheckType byName(String name) {
        for (CheckType type : values()) {
            if (type.display.equalsIgnoreCase(name)
                    || type.configKey.equalsIgnoreCase(name)
                    || type.name().equalsIgnoreCase(name)
                    || type.chinese.equals(name)) {
                return type;
            }
        }
        return null;
    }
}
