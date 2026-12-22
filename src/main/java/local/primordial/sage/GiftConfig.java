package local.primordial.sage;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.util.thread.EffectiveSide;

/**
 * The [sageGift] and [alchemistGift] sections of primordial-common.toml, and the sync of every option clients must know. Every default is the game as it was before
 * they existed. The server's values rule: they are sent to each client on joining ({@link #snapshot}), and on the
 * client every reading goes through {@link #get}, so tooltips, the status page and the guide show the server's
 * numbers rather than whatever the player's own file says.
 */
public final class GiftConfig {
    private GiftConfig() {}
    /** every option, by its path ("sageGift.growth.damagePerAdvancement"), for the sync */
    private static final Map<String,ForgeConfigSpec.ConfigValue<?>> ALL=new HashMap<>();
    /** the server's values, on a client connected to one (null otherwise) */
    private static volatile Map<String,String> synced;

    // Sage's Gift: growth
    public static ForgeConfigSpec.DoubleValue DAMAGE_PER_ADVANCEMENT,DAMAGE_CAP,LUCK_PER_ADVANCEMENT,LUCK_CAP,REDUCTION_PER_ADVANCEMENT,REDUCTION_CAP,LUCK;
    public static ForgeConfigSpec.IntValue CHARM_SLOTS,ACCESSORY_SLOTS;
    public static ForgeConfigSpec.BooleanValue SAGE_GIVE_ON_FIRST_JOIN;
    // Sage's Gift: the seven curses
    public static ForgeConfigSpec.BooleanValue NO_HUNGER,LEVEL_CAP,HEALTH_CAP,NETHER_LIFESTEAL,NETHER_ARMOR,END_WEAPONS,END_HOSTILITY;
    public static ForgeConfigSpec.DoubleValue BENEFICIAL_DURATION,HARMFUL_DURATION,LEVELS_PER_LUCK,HEALTH_PER_LEVEL,PSEUDO_ARMOR_SHARE,
        TREASURE_SHARE,PSEUDO_WEAPON_SHARE,ORDINARY_WEAPON_SHARE;
    // Alchemist's Gift
    public static ForgeConfigSpec.BooleanValue ALCHEMIST_GIVE_ON_FIRST_JOIN;
    public static ForgeConfigSpec.DoubleValue ALCHEMIST_DAMAGE,MEND_PER_SECOND;
    public static ForgeConfigSpec.IntValue TUTOR_BELOW_LEVEL,TUTOR_INTERVAL_SECONDS;

    /** adds both sections to the common config (called from AffixConfig while it is built) */
    public static void define(ForgeConfigSpec.Builder b) {
        b.comment("Sage's Gift (贤者的馈赠): what it gives and the seven curses it lays. The defaults are the mod as designed.").push("sageGift");
        b.comment("What it gives. Slot counts take effect when the gift is next put on (or after a restart).").push("growth");
        SAGE_GIVE_ON_FIRST_JOIN=put(b,b.comment("Each player is given one on first joining a world.").define("giveOnFirstJoin",true));
        LUCK=put(b,b.comment("Luck while worn.").defineInRange("luck",10D,0,1000));
        CHARM_SLOTS=put(b,b.comment("Alchemical charm slots it opens.").defineInRange("charmSlots",1,0,16));
        ACCESSORY_SLOTS=put(b,b.comment("Alchemical accessory slots it opens.").defineInRange("accessorySlots",3,0,32));
        DAMAGE_PER_ADVANCEMENT=put(b,b.comment("All damage gained per completed advancement (0.01 = +1%).").defineInRange("damagePerAdvancement",0.01,0,1));
        DAMAGE_CAP=put(b,b.comment("Most all damage the advancements can give (0.33 = +33%).").defineInRange("damageCap",0.33,0,100));
        LUCK_PER_ADVANCEMENT=put(b,b.comment("Share of total luck gained per completed advancement (0.01 = +1%).").defineInRange("luckPerAdvancement",0.01,0,1));
        LUCK_CAP=put(b,b.comment("Most luck share the advancements can give (0.33 = +33%).").defineInRange("luckCap",0.33,0,100));
        REDUCTION_PER_ADVANCEMENT=put(b,b.comment("All damage reduction gained per completed advancement (0.005 = +0.5%).").defineInRange("reductionPerAdvancement",0.005,0,1));
        REDUCTION_CAP=put(b,b.comment("Most all damage reduction the advancements can give (0.33 = 33%; 1 or more takes no damage).").defineInRange("reductionCap",0.33,0,1));
        b.pop();
        b.comment("The curses. Curses 1 to 3 hold while it is worn; 4 and 5 once the wearer has been to the Nether; 6 and 7 once to the End.",
            "A Sin Absolution still lifts its own curse whatever is set here.").push("curses");
        NO_HUNGER=put(b,b.comment("Curse 1: no hunger. Hunger stays full, so natural healing stops; food can still be eaten for its effects.",
            "Off: hunger and natural healing work as usual. (The Alchemist's Gift's mendPerSecond is then a wearer's main healing.)").define("noHunger",true));
        BENEFICIAL_DURATION=put(b,b.comment("Curse 2: beneficial effects last this many times as long (1 = unchanged).").defineInRange("beneficialEffectDuration",0.5,0.01,100));
        HARMFUL_DURATION=put(b,b.comment("Curse 2: harmful effects last this many times as long (1 = unchanged).").defineInRange("harmfulEffectDuration",2D,0.01,100));
        LEVEL_CAP=put(b,b.comment("Curse 3: the experience level cannot pass the luck (times levelsPerLuck).").define("levelCap",true));
        LEVELS_PER_LUCK=put(b,b.comment("Curse 3: levels allowed per point of luck.").defineInRange("levelsPerLuck",1D,0.01,1000));
        HEALTH_CAP=put(b,b.comment("Curse 3: max health cannot pass the experience level (times healthPerLevel), at least 1.").define("healthCap",true));
        HEALTH_PER_LEVEL=put(b,b.comment("Curse 3: max health allowed per experience level.").defineInRange("healthPerLevel",1D,0.01,1000));
        NETHER_LIFESTEAL=put(b,b.comment("Curse 4: a creature that hurts the wearer heals by the harm it did.").define("netherLifesteal",true));
        NETHER_ARMOR=put(b,b.comment("Curse 5: worn equipment gives no armor or armor toughness.").define("netherArmor",true));
        PSEUDO_ARMOR_SHARE=put(b,b.comment("Curse 5: share of its armor that armor with an affix forged in keeps.").defineInRange("pseudoArmorShare",0.5,0,1));
        END_WEAPONS=put(b,b.comment("Curse 6: weapons deal only a share of their harm.").define("endWeapons",true));
        TREASURE_SHARE=put(b,b.comment("Curse 6: share kept by an alchemical treasure (tagged primordial:alchemical_weapons).").defineInRange("treasureShare",1D,0,1));
        PSEUDO_WEAPON_SHARE=put(b,b.comment("Curse 6: share kept by a weapon with an affix forged in.").defineInRange("pseudoWeaponShare",0.75,0,1));
        ORDINARY_WEAPON_SHARE=put(b,b.comment("Curse 6: share kept by any other weapon (or none).").defineInRange("ordinaryWeaponShare",0.5,0,1));
        END_HOSTILITY=put(b,b.comment("Curse 7: every creature able to attack turns on the wearer, pets included.").define("endHostility",true));
        b.pop(2);
        b.comment("Alchemist's Gift (炼金术士的手礼): the guidebook worn as an alchemical accessory.").push("alchemistGift");
        ALCHEMIST_GIVE_ON_FIRST_JOIN=put(b,b.comment("Each player is given one on first joining a world.").define("giveOnFirstJoin",true));
        ALCHEMIST_DAMAGE=put(b,b.comment("All damage while worn (0.05 = +5%).").defineInRange("damageBonus",0.05,0,10));
        TUTOR_BELOW_LEVEL=put(b,b.comment("Below this experience level the wearer slowly gains experience (0 = never).").defineInRange("tutorBelowLevel",10,0,10000));
        TUTOR_INTERVAL_SECONDS=put(b,b.comment("Seconds between each point of experience it gives.").defineInRange("tutorIntervalSeconds",2,1,3600));
        MEND_PER_SECOND=put(b,b.comment("Health restored each second while worn (1 = half a heart; 0 = none).",
            "Under Sage's Gift's first curse this is a wearer's main healing.").defineInRange("mendPerSecond",1D,0,1000));
        b.pop();
    }
    private static <T extends ForgeConfigSpec.ConfigValue<?>> T put(ForgeConfigSpec.Builder b,T value) {return put(value);}
    /** makes an option one of those sent to clients (StrengthConfig adds its own) */
    public static <T extends ForgeConfigSpec.ConfigValue<?>> T put(T value) {
        ALL.put(String.join(".",value.getPath()),value);return value;
    }

    /** an option's value: the server's on a client connected to one, else this side's own (its default before loading) */
    @SuppressWarnings("unchecked")
    public static <T> T get(ForgeConfigSpec.ConfigValue<T> value) {
        var server=synced;
        if(server!=null&&EffectiveSide.get().isClient()){
            var raw=server.get(String.join(".",value.getPath()));
            if(raw!=null)try{
                Object fallback=value.getDefault();
                if(fallback instanceof Boolean)return (T)Boolean.valueOf(raw);
                if(fallback instanceof Integer)return (T)Integer.valueOf(raw);
                if(fallback instanceof Double)return (T)Double.valueOf(raw);
            }catch(NumberFormatException ignored){}
        }
        return local.primordial.affix.AffixConfig.SPEC.isLoaded()?value.get():value.getDefault();
    }
    public static double get(ForgeConfigSpec.DoubleValue value) {return get((ForgeConfigSpec.ConfigValue<Double>)value);}
    public static int get(ForgeConfigSpec.IntValue value) {return get((ForgeConfigSpec.ConfigValue<Integer>)value);}
    public static boolean get(ForgeConfigSpec.BooleanValue value) {return get((ForgeConfigSpec.ConfigValue<Boolean>)value);}
    /** whether an option is at its default (the mod as designed) */
    public static boolean isDefault(ForgeConfigSpec.ConfigValue<?> value) {return java.util.Objects.equals(get(value),value.getDefault());}
    /** an option by its path, for the guide's text functions (null if there is none) */
    public static Object byPath(String path) {
        var value=ALL.get(path);
        return value==null?null:get(value);
    }

    /** the server's values, to send to a client */
    public static Map<String,String> snapshot() {
        var out=new HashMap<String,String>();
        for(var e:ALL.entrySet())out.put(e.getKey(),String.valueOf(local.primordial.affix.AffixConfig.SPEC.isLoaded()?e.getValue().get():e.getValue().getDefault()));
        return out;
    }
    /** on the client: the server's values arrived (null when leaving it) */
    public static void receive(Map<String,String> values) {synced=values==null?null:Map.copyOf(values);}
    public static List<String> paths() {return new ArrayList<>(ALL.keySet());}
}
