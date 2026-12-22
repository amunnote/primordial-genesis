package local.primordial.affix;

import net.minecraftforge.common.ForgeConfigSpec;

/** The level formulas (numbers in StrengthConfig); encounter selection rules are configured separately. */
public final class AffixScaling {
    private AffixScaling() {}
    public static int spaceChance(int level) { return cappedPercent(level, StrengthConfig.SPACE_PER_LEVEL, StrengthConfig.SPACE_CAP); }
    public static int revivalHealthPercent(int level) { return cappedPercent(level, StrengthConfig.REVIVAL_PER_LEVEL, StrengthConfig.REVIVAL_CAP); }
    public static int curseChance(int level) { return cappedPercent(level, StrengthConfig.CURSE_PER_LEVEL, StrengthConfig.CURSE_CAP); }
    public static int summonChance(int level) { return cappedPercent(level, StrengthConfig.SUMMON_PER_LEVEL, StrengthConfig.SUMMON_CAP); }
    public static int sealChance(int level) { return cappedPercent(level, StrengthConfig.SEAL_PER_LEVEL, StrengthConfig.SEAL_CAP); }
    public static int reflectPercent(int level) { return cappedPercent(level, StrengthConfig.REFLECTION_PER_LEVEL, StrengthConfig.REFLECTION_CAP); }
    public static int resistancePercent(int level) { return cappedPercent(level, StrengthConfig.RESISTANCES_PER_LEVEL, StrengthConfig.RESISTANCES_CAP); }
    public static int armorPiercePercent(int level) { return cappedPercent(level, StrengthConfig.ARMOR_PIERCE_PER_LEVEL, StrengthConfig.ARMOR_PIERCE_CAP); }
    public static int shatterChance(int level) { return cappedPercent(level, StrengthConfig.SHATTER_PER_LEVEL, StrengthConfig.SHATTER_CAP); }
    public static int regenerationPercent(int level) { return Math.min(StrengthConfig.get(StrengthConfig.REGENERATION_CAP), ceilTenth(level)); }
    public static int strengthTier(int level) { return Math.min(StrengthConfig.get(StrengthConfig.STRENGTH_TIER_CAP), ceilTenth(level)); }
    public static int resistanceTier(int level) { return Math.min(StrengthConfig.get(StrengthConfig.RESISTANCE_TIER_CAP), ceilTenth(level)); }
    public static int healingPercent(int level) { return Math.min(StrengthConfig.get(StrengthConfig.HEALING_CAP),10+5*(Math.max(0,level)/10)); }
    /** 0 when the affix is configured to slow no one */
    public static int slownessTier(int level) { return Math.min(StrengthConfig.get(StrengthConfig.SLOWNESS_TIER_CAP),1+Math.max(0,level)/10); }
    private static int ceilTenth(int level) { return (int) ((Math.max(0L, level) + 9) / 10); }
    private static int cappedPercent(int level, ForgeConfigSpec.DoubleValue perLevel, ForgeConfigSpec.IntValue maximum) {
        return (int) Math.min(StrengthConfig.get(maximum), Math.max(0L, level) * StrengthConfig.get(perLevel) + 1e-9);
    }
}
