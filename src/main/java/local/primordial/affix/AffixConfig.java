package local.primordial.affix;

import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.registries.ForgeRegistries;

/** primordial-common.toml: the server's rules (in single player, the game's own). */
public final class AffixConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue ENABLED, BLOCK_CONSUMPTION, DAMAGE_FEEDBACK, DAMAGE_FEEDBACK_SOUNDS;
    public static final ForgeConfigSpec.IntValue RADIUS;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> ENTITY_BLACKLIST, ENTITY_WHITELIST, DIMENSION_BLACKLIST, DISABLED_AFFIXES;
    public static final ForgeConfigSpec.IntValue MAX_AFFIXES, LEVELS_PER_AFFIX, BOSS_MIN_AFFIXES;
    public static final ForgeConfigSpec.BooleanValue BOSS_AFFIXES, BOSS_SIN_AFFIX, MOON_STRENGTH, FULL_MOON_AFFIX;
    public static final ForgeConfigSpec.DoubleValue MAX_HEALTH_CEILING, ARMOR_CEILING;
    public static final ForgeConfigSpec.BooleanValue KILL_COMMAND_BYPASS;
    static {
        var builder=new ForgeConfigSpec.Builder();builder.push("levelAffixes");
        ENABLED=builder.comment("Enable natural hostile mob affixes and boss affixes.").define("enabled",true);
        // renamed from playerRadius (64), so existing config files pick up the wider default: natural spawns happen
        // up to 128 blocks from a player, and with 64 most of them had no player in range and spawned without affixes
        RADIUS=builder.comment("Highest experience level of survival/adventure players within this radius is frozen when a mob gets its affixes.").defineInRange("playerSearchRadius",128,16,256);
        BLOCK_CONSUMPTION=builder.comment("Gluttony consumes whitelisted terrain materials in all chunks, including player-placed blocks; respects mobGriefing.").define("gluttonyConsumesBlocks",true);
        ENTITY_BLACKLIST=builder.comment("Mobs that never get affixes: entity ids, or a whole mod as \"modid:*\". Example: [\"minecraft:creeper\", \"somemod:*\"]")
            .defineListAllowEmpty("entityBlacklist",List.of(),AffixConfig::idPattern);
        ENTITY_WHITELIST=builder.comment("If not empty, only these mobs (ids or \"modid:*\") can get affixes; the blacklist still applies on top.")
            .defineListAllowEmpty("entityWhitelist",List.of(),AffixConfig::idPattern);
        DIMENSION_BLACKLIST=builder.comment("Dimensions where no mob gets affixes, e.g. [\"minecraft:the_end\"].")
            .defineListAllowEmpty("dimensionBlacklist",List.of(),AffixConfig::idPattern);
        DISABLED_AFFIXES=builder.comment("Affixes that never roll, by id: space, time, armor_pierce, causality, regeneration, curse, summon, seal, magic,",
                "reflection, damage_cap, strength, resistance, split, physical_resistance, magic_resistance, thunder, slowness, shared,",
                "healing, malice, desaturation, void, ruin, shatter, undying, blood_pact, growth, enlightenment, befuddlement, amplify, mastery.")
            .defineListAllowEmpty("disabledAffixes",List.of(),value->value instanceof String s&&MobAffix.byId(s)!=null);
        MAX_AFFIXES=builder.comment("Most ordinary affixes a mob can roll (32 = no cap beyond the number of affixes).").defineInRange("maxAffixes",32,1,32);
        LEVELS_PER_AFFIX=builder.comment("The most affixes a mob can roll is 2, plus 1 for every this many levels of the nearest strongest player.").defineInRange("levelsPerAffix",20,1,1000);
        builder.pop();
        builder.comment("Bosses: tagged primordial:bosses (the Wither, the Ender Dragon, the Warden, forge:bosses, c:bosses) or any mob with a boss bar, from any mod.",
            "This mod's own bosses are not affected by these (see ownBosses).").push("bosses");
        BOSS_AFFIXES=builder.comment("Bosses get affixes at all.").define("bossAffixes",true);
        BOSS_MIN_AFFIXES=builder.comment("Fewest affixes a boss rolls.").defineInRange("bossMinAffixes",5,0,32);
        BOSS_SIN_AFFIX=builder.comment("Bosses also get one of the seven sin affixes (Pride, Greed...).").define("bossSinAffix",true);
        builder.pop();
        builder.comment("The moon's tide in the Overworld.").push("moonTide");
        MOON_STRENGTH=builder.comment("Monsters grow stronger toward the full moon and weaker toward the new moon (health and attack).").define("strengthByPhase",true);
        FULL_MOON_AFFIX=builder.comment("Monsters rolled under a full moon get one more affix.").define("fullMoonExtraAffix",true);
        builder.pop();
        builder.comment("Attribute ceilings. A ceiling is only ever raised: if another mod (Attribute Fix...) sets one higher, that stands.",
            "0 leaves the game's own ceiling as it is. Takes effect after a restart.").push("attributes");
        MAX_HEALTH_CEILING=builder.comment("Max health ceiling (the game's own is 1024; this mod's greatest bosses need more).").defineInRange("maxHealthCeiling",1_000_000D,0,Double.MAX_VALUE);
        ARMOR_CEILING=builder.comment("Armor ceiling (the game's own is 30; affix and boss armor goes above it).").defineInRange("armorCeiling",1024D,0,Double.MAX_VALUE);
        builder.pop();
        builder.push("ascensionCharm");
        KILL_COMMAND_BYPASS=builder.comment("The /kill command (operators only) kills an Ascension Charm wearer too. Nothing else gets through its protection.").define("killCommandBypass",false);
        builder.pop();
        builder.push("damageFeedback");
        DAMAGE_FEEDBACK=builder.comment("Particles where a hit lands, by its kind: physical, magic, true, fixed, adaptive. Each player can also turn them off in primordial-client.toml.").define("particles",true);
        DAMAGE_FEEDBACK_SOUNDS=builder.comment("A sound for magic, true, fixed and adaptive hits (physical keeps the game's own). Each player can also turn them off in primordial-client.toml.").define("sounds",true);
        builder.pop();
        StrengthConfig.define(builder);
        local.primordial.sage.GiftConfig.define(builder);
        SPEC=builder.build();
    }
    private AffixConfig() {}

    private static boolean idPattern(Object value) {
        return value instanceof String s&&(s.endsWith(":*")?ResourceLocation.isValidNamespace(s.substring(0,s.length()-2)):ResourceLocation.tryParse(s)!=null);
    }
    private static <T> T get(ForgeConfigSpec.ConfigValue<T> value) {return SPEC.isLoaded()?value.get():value.getDefault();}
    public static boolean enabled() {return get(ENABLED);}
    static boolean matches(List<? extends String> patterns,ResourceLocation id) {
        if(id==null)return false;
        for(String pattern:patterns)if(pattern.equals(id.getNamespace()+":*")||pattern.equals(id.toString()))return true;
        return false;
    }
    /** whether this kind of mob may carry affixes, by the entity lists */
    public static boolean entityAllowed(EntityType<?> type) {
        var id=ForgeRegistries.ENTITY_TYPES.getKey(type);
        var whitelist=get(ENTITY_WHITELIST);
        if(!whitelist.isEmpty()&&!matches(whitelist,id))return false;
        return !matches(get(ENTITY_BLACKLIST),id);
    }
    public static boolean dimensionAllowed(Level level) {return !matches(get(DIMENSION_BLACKLIST),level.dimension().location());}
    public static boolean affixAllowed(MobAffix affix) {return !get(DISABLED_AFFIXES).contains(affix.id());}
    public static int maxAffixes() {return get(MAX_AFFIXES);}
    public static int levelsPerAffix() {return get(LEVELS_PER_AFFIX);}
    public static boolean bossAffixes() {return get(BOSS_AFFIXES);}
    public static int bossMinAffixes() {return get(BOSS_MIN_AFFIXES);}
    public static boolean bossSinAffix() {return get(BOSS_SIN_AFFIX);}
    public static boolean moonStrength() {return get(MOON_STRENGTH);}
    public static boolean fullMoonAffix() {return get(FULL_MOON_AFFIX);}
    public static boolean killCommandBypass() {return get(KILL_COMMAND_BYPASS);}
    public static boolean damageParticles() {return get(DAMAGE_FEEDBACK);}
    public static boolean damageSounds() {return get(DAMAGE_FEEDBACK_SOUNDS);}
}
