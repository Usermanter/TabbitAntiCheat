package com.tabbit.ac.util;

import org.bukkit.ChatColor;

/** 颜色与文本工具。 */
public final class Text {

    private Text() {
    }

    /** 把 &amp; 颜色代码转换成实际颜色。 */
    public static String color(String input) {
        if (input == null) {
            return "";
        }
        return ChatColor.translateAlternateColorCodes('&', input);
    }

    /** 去掉所有颜色代码，用于纯文本比对。 */
    public static String strip(String input) {
        if (input == null) {
            return "";
        }
        return ChatColor.stripColor(color(input));
    }

    /** 秒级时间格式化，用于日志展示。 */
    public static String formatTime(long epochMillis) {
        java.text.SimpleDateFormat fmt = new java.text.SimpleDateFormat("MM-dd HH:mm:ss");
        return fmt.format(new java.util.Date(epochMillis));
    }

    public static String round(double value, int digits) {
        double scale = Math.pow(10, digits);
        return String.valueOf(Math.round(value * scale) / scale);
    }
}
