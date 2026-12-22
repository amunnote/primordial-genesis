package local.primordial.affix;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * Client-side choices, each player's own (primordial-client.toml): how affixed mobs' name tags are drawn, whether this
 * player sees and hears damage feedback, the boss bars and the battle music. Also set in game: Mods, the mod, Config.
 */
public final class AffixClientConfig {
    public enum Nameplate {
        /** the name and every affix, wrapped onto more lines when too wide */
        FULL,
        /** the name and the first few affixes, then "+N" for the rest */
        COMPACT,
        /** the name and how many affixes it has */
        COUNT,
        /** the name alone */
        NAME
    }
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.EnumValue<Nameplate> NAMEPLATE;
    public static final ForgeConfigSpec.IntValue MAX_AFFIXES, MAX_WIDTH, BOSS_MUSIC_VOLUME;
    public static final ForgeConfigSpec.BooleanValue DAMAGE_PARTICLES, DAMAGE_SOUNDS, BOSS_BARS, CLOUD_SEA;
    static {
        var builder=new ForgeConfigSpec.Builder();builder.push("nameplate");
        NAMEPLATE=builder.comment("How affixes show on a mob's name tag (the name itself is not changed, so death messages and other mods still see every affix).",
            "FULL: every affix, wrapped onto more lines when too wide.",
            "COMPACT: the first maxAffixes affixes, then +N for the rest.",
            "COUNT: only how many affixes the mob has.",
            "NAME: only the mob's name.").defineEnum("mode",Nameplate.FULL);
        MAX_AFFIXES=builder.comment("COMPACT: how many affixes to show before +N.").defineInRange("maxAffixes",3,0,32);
        MAX_WIDTH=builder.comment("FULL and COMPACT: a name tag wider than this (in pixels of the game's font) wraps onto more lines.").defineInRange("maxWidth",160,40,1000);
        builder.pop();
        builder.comment("Hit effects by damage kind; only what you see and hear (the server can also turn them off for everyone).").push("damageFeedback");
        DAMAGE_PARTICLES=builder.comment("Particles where a hit lands.").define("particles",true);
        DAMAGE_SOUNDS=builder.comment("Sounds of magic, true, fixed and adaptive hits.").define("sounds",true);
        builder.pop();
        builder.push("bosses");
        BOSS_BARS=builder.comment("This mod's own boss bars for its bosses (false: the game's plain bars).").define("customBossBars",true);
        BOSS_MUSIC_VOLUME=builder.comment("Battle music volume, in percent of the game's music volume (0: none, and the usual music goes on).").defineInRange("battleMusicVolume",100,0,100);
        builder.pop();
        builder.push("world");
        CLOUD_SEA=builder.comment("The sea of clouds over the Thunder Grove's stone pillars, and the haze under it.").define("cloudSea",true);
        builder.pop();
        SPEC=builder.build();
    }
    private AffixClientConfig() {}
    private static <T> T get(ForgeConfigSpec.ConfigValue<T> value) {return SPEC.isLoaded()?value.get():value.getDefault();}
    public static boolean damageParticles() {return get(DAMAGE_PARTICLES);}
    public static boolean damageSounds() {return get(DAMAGE_SOUNDS);}
    public static boolean bossBars() {return get(BOSS_BARS);}
    public static boolean cloudSea() {return get(CLOUD_SEA);}
    public static float bossMusicVolume() {return get(BOSS_MUSIC_VOLUME)/100F;}
}
