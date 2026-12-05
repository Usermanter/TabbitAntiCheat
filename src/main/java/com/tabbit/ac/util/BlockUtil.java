package com.tabbit.ac.util;

import org.bukkit.Material;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** 方块判定工具：用名字比对，避免跨版本枚举常量缺失导致编译失败。 */
public final class BlockUtil {

    private BlockUtil() {
    }

    /** 可以"穿过去"的方块：不会阻挡玩家 */
    private static final Set<String> PASSABLE = new HashSet<>(Arrays.asList(
            "AIR", "CAVE_AIR", "VOID_AIR", "WATER", "LAVA", "BUBBLE_COLUMN",
            "LADDER", "VINE", "SCAFFOLDING", "COBWEB", "SWEET_BERRY_BUSH",
            "POWDER_SNOW", "KELP", "KELP_PLANT", "SEAGRASS", "TALL_SEAGRASS",
            "NETHER_PORTAL", "END_PORTAL", "END_GATEWAY", "LIGHT", "STRUCTURE_VOID",
            "GRASS", "TALL_GRASS", "FERN", "LARGE_FERN", "DEAD_BUSH", "SNOW",
            "TWISTING_VINES", "TWISTING_VINES_PLANT", "WEEPING_VINES", "WEEPING_VINES_PLANT",
            "CAVE_VINES", "CAVE_VINES_PLANT", "HANGING_ROOTS", "GLOW_LICHEN",
            "TORCH", "WALL_TORCH", "SOUL_TORCH", "SOUL_WALL_TORCH", "REDSTONE_TORCH",
            "REDSTONE_WALL_TORCH", "TRIPWIRE", "TRIPWIRE_HOOK", "FLOWER_POT", "RAIL",
            "POWERED_RAIL", "DETECTOR_RAIL", "ACTIVATOR_RAIL", "LEVER", "STONE_BUTTON",
            "OAK_BUTTON", "SIGN", "OAK_SIGN", "OAK_WALL_SIGN", "ITEM_FRAME", "PAINTING"
    ));

    /** 冰面类：摩擦力低，允许更快 */
    private static final Set<String> ICE = new HashSet<>(Arrays.asList(
            "ICE", "PACKED_ICE", "BLUE_ICE", "FROSTED_ICE"
    ));

    public static boolean isPassable(Material material) {
        if (material == null) {
            return true;
        }
        if (!material.isSolid()) {
            return true;
        }
        return PASSABLE.contains(material.name());
    }

    public static boolean isIce(Material material) {
        return material != null && ICE.contains(material.name());
    }

    public static boolean isLiquid(Material material) {
        if (material == null) {
            return false;
        }
        String name = material.name();
        return name.equals("WATER") || name.equals("LAVA")
                || name.equals("BUBBLE_COLUMN") || name.contains("WATER_CAULDRON");
    }

    public static boolean isWater(Material material) {
        return material != null && material.name().equals("WATER");
    }

    /** 攀爬类方块，附在上面时不算飞行 */
    public static boolean isClimbable(Material material) {
        if (material == null) {
            return false;
        }
        String name = material.name();
        return name.contains("LADDER") || name.contains("VINE") || name.equals("SCAFFOLDING")
                || name.equals("TWISTING_VINES") || name.equals("TWISTING_VINES_PLANT")
                || name.equals("WEEPING_VINES") || name.equals("WEEPING_VINES_PLANT")
                || name.startsWith("CAVE_VINES");
    }

    /** 矿石类方块（用于 XRay 统计） */
    public static boolean isOre(Material material) {
        if (material == null) {
            return false;
        }
        String name = material.name();
        if (!name.contains("ORE") && !name.equals("ANCIENT_DEBRIS")) {
            return false;
        }
        // 深层变种也算
        return true;
    }

    /** 普通"石头类"填充方块（XRay 分母） */
    public static boolean isStoneLike(Material material) {
        if (material == null) {
            return false;
        }
        String name = material.name();
        switch (name) {
            case "STONE":
            case "DEEPSLATE":
            case "TUFF":
            case "ANDESITE":
            case "DIORITE":
            case "GRANITE":
            case "DIRT":
            case "GRAVEL":
            case "NETHERRACK":
            case "BASALT":
            case "BLACKSTONE":
            case "CALCITE":
            case "SMOOTH_BASALT":
                return true;
            default:
                return false;
        }
    }
}
