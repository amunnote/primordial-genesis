package local.primordial.affix;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * The [affixStrength] and [ownBosses] sections of primordial-common.toml: how strong each affix makes a monster, and how
 * strong this mod's own bosses are. Every default is the game as it was before they existed. They are read, and sent to
 * clients (for the guide's numbers), the same way as the gift options: see {@link local.primordial.sage.GiftConfig}.
 */
public final class StrengthConfig {
    private StrengthConfig() {}
    // what every ordinary affix adds
    public static ForgeConfigSpec.DoubleValue ATTACK_PER_AFFIX,HEALTH_PER_AFFIX,ARMOR_PER_AFFIX,PERCENT_PER_AFFIX;
    // an affix's percent: this much per level (L), up to a cap
    public static ForgeConfigSpec.DoubleValue SPACE_PER_LEVEL,CURSE_PER_LEVEL,SUMMON_PER_LEVEL,SEAL_PER_LEVEL,SHATTER_PER_LEVEL,
        REFLECTION_PER_LEVEL,RESISTANCES_PER_LEVEL,ARMOR_PIERCE_PER_LEVEL,REVIVAL_PER_LEVEL;
    public static ForgeConfigSpec.IntValue SPACE_CAP,CURSE_CAP,SUMMON_CAP,SEAL_CAP,SHATTER_CAP,REFLECTION_CAP,RESISTANCES_CAP,ARMOR_PIERCE_CAP,REVIVAL_CAP;
    // the ones that grow a step every ten levels
    public static ForgeConfigSpec.IntValue REGENERATION_CAP,HEALING_CAP,STRENGTH_TIER_CAP,RESISTANCE_TIER_CAP,SLOWNESS_TIER_CAP;
    // this mod's own bosses: multipliers on health and damage
    public static ForgeConfigSpec.DoubleValue SIN_HEALTH,SIN_DAMAGE,GUARDIAN_HEALTH,GUARDIAN_DAMAGE,PRIMORDIAL_HEALTH,PRIMORDIAL_DAMAGE,SAGE_HEALTH,SAGE_DAMAGE;

    /** adds both sections to the common config (called from AffixConfig while it is built) */
    static void define(ForgeConfigSpec.Builder b) {
        b.comment("How strong each affix makes a monster. L is the level the monster got its affixes at (the highest among the players near).",
            "The Primordial Lord gains nothing per affix, and its Space, Time and Regeneration keep numbers of their own.").push("affixStrength");
        ATTACK_PER_AFFIX=number(b,"attackPerAffix",3,1000,"Attack added by every ordinary affix. This and the next three reach monsters that get their affixes from now on.");
        HEALTH_PER_AFFIX=number(b,"healthPerAffix",5,10000,"Max health added by every ordinary affix.");
        ARMOR_PER_AFFIX=number(b,"armorPerAffix",2,1000,"Armor added by every ordinary affix.");
        PERCENT_PER_AFFIX=number(b,"percentPerAffix",0.1,10,"On top, the share of its own attack, health and armor added by every ordinary affix (0.1 = +10%).");
        SPACE_PER_LEVEL=number(b,"spacePerLevel",1,100,"Space: chance in percent each second to appear beside its target, per level.");
        SPACE_CAP=percent(b,"spaceCap",30,100,"Space: highest chance, in percent.");
        CURSE_PER_LEVEL=number(b,"cursePerLevel",2,100,"Curse: chance in percent of a harmful effect on a hit, per level.");
        CURSE_CAP=percent(b,"curseCap",100,100,"Curse: highest chance, in percent.");
        SUMMON_PER_LEVEL=number(b,"summonPerLevel",2,100,"Summon: chance in percent every 10 seconds of calling one of its kind, per level.");
        SUMMON_CAP=percent(b,"summonCap",100,100,"Summon: highest chance, in percent.");
        SEAL_PER_LEVEL=number(b,"sealPerLevel",1,100,"Seal: chance in percent of sealing the held item on a hit, per level.");
        SEAL_CAP=percent(b,"sealCap",30,100,"Seal: highest chance, in percent.");
        SHATTER_PER_LEVEL=number(b,"shatterPerLevel",1,100,"Shatter: chance in percent of breaking the shield on a hit, per level.");
        SHATTER_CAP=percent(b,"shatterCap",30,100,"Shatter: highest chance, in percent.");
        REFLECTION_PER_LEVEL=number(b,"reflectionPerLevel",1,100,"Reflection: percent of the harm taken that is thrown back, per level.");
        REFLECTION_CAP=percent(b,"reflectionCap",50,1000,"Reflection: most thrown back, in percent.");
        RESISTANCES_PER_LEVEL=number(b,"resistancesPerLevel",1,100,"Physical Resistance and Magic Resistance: percent of that harm turned aside, per level.");
        RESISTANCES_CAP=percent(b,"resistancesCap",30,100,"Physical Resistance and Magic Resistance: most turned aside, in percent (100 = immune).");
        ARMOR_PIERCE_PER_LEVEL=number(b,"armorPiercePerLevel",1,100,"Armor Pierce: percent of its victim's armor it ignores, per level.");
        ARMOR_PIERCE_CAP=percent(b,"armorPierceCap",100,100,"Armor Pierce: most ignored, in percent.");
        REVIVAL_PER_LEVEL=number(b,"timeRevivalPerLevel",2,100,"Time: percent of its max health it comes back with, per level.");
        REVIVAL_CAP=percent(b,"timeRevivalCap",100,100,"Time: most it comes back with, in percent.");
        REGENERATION_CAP=percent(b,"regenerationCap",10,100,"Regeneration heals 1% of max health a second, and 1% more every 10 levels, up to this percent.");
        HEALING_CAP=percent(b,"healingCap",30,100,"Healing gives those around 10% of max health every 5 seconds, and 5% more every 10 levels, up to this percent.");
        STRENGTH_TIER_CAP=percent(b,"strengthTierCap",3,10,"Strength: highest level of the effect (one more every 10 levels; 0 = none).");
        RESISTANCE_TIER_CAP=percent(b,"resistanceTierCap",3,4,"Resistance: highest level of the effect (one more every 10 levels; 0 = none; each level takes 20% off all harm).");
        SLOWNESS_TIER_CAP=percent(b,"slownessTierCap",3,7,"Slowness: highest level of the effect (one more every 10 levels; 0 = none).");
        b.pop();
        b.comment("This mod's own bosses, with what they call up (echoes, pillars, shades). 1 is the mod as designed, 2 is twice as much.",
            "Damage: every direct hit and spell. Attacks that take a share of the victim's max health, effects and fire stay as they are.",
            "Health: a boss already in the world follows too, keeping its share of health.").push("ownBosses");
        b.comment("The seven Sin Lords.").push("sinLords");SIN_HEALTH=health(b);SIN_DAMAGE=damage(b);b.pop();
        b.comment("The four guardians: Qinglong, Baihu, Zhuque, Xuanwu.").push("guardians");GUARDIAN_HEALTH=health(b);GUARDIAN_DAMAGE=damage(b);b.pop();
        b.comment("The Primordial Lord.").push("primordialLord");PRIMORDIAL_HEALTH=health(b);PRIMORDIAL_DAMAGE=damage(b);b.pop();
        b.comment("The First Sage.").push("firstSage");SAGE_HEALTH=health(b);SAGE_DAMAGE=damage(b);b.pop();
        b.pop();
    }
    private static ForgeConfigSpec.DoubleValue number(ForgeConfigSpec.Builder b,String name,double value,double most,String comment) {
        return local.primordial.sage.GiftConfig.put(b.comment(comment).defineInRange(name,value,0,most));
    }
    private static ForgeConfigSpec.IntValue percent(ForgeConfigSpec.Builder b,String name,int value,int most,String comment) {
        return local.primordial.sage.GiftConfig.put(b.comment(comment).defineInRange(name,value,0,most));
    }
    private static ForgeConfigSpec.DoubleValue health(ForgeConfigSpec.Builder b) {
        return local.primordial.sage.GiftConfig.put(b.comment("Max health, times this.").defineInRange("health",1D,0.05,100));
    }
    private static ForgeConfigSpec.DoubleValue damage(ForgeConfigSpec.Builder b) {
        return local.primordial.sage.GiftConfig.put(b.comment("Damage dealt, times this.").defineInRange("damage",1D,0,100));
    }
    public static double get(ForgeConfigSpec.DoubleValue value) {return local.primordial.sage.GiftConfig.get(value);}
    public static int get(ForgeConfigSpec.IntValue value) {return local.primordial.sage.GiftConfig.get(value);}
}
