package local.primordial.effect;

import local.primordial.mixin.RangedAttributeAccessor;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;

/**
 * Lifts vanilla's attribute ceilings where the realm needs more room.
 * <ul>
 * <li>Max health: vanilla holds it to 1024, too little for the realm's greatest bosses; lifted to a million, as
 * Attribute Fix and its kin do.</li>
 * <li>Armor: vanilla holds it to 30, which would cut off affix and boss armor; lifted to 1024.</li>
 * </ul>
 * A ceiling is only ever raised, never lowered: if another mod (Attribute Fix, say) has set it higher, that stands, and
 * lifting it again after every mod has loaded keeps it up whichever order they ran in. Applied on both sides, so
 * clients do not clamp the values they are sent. The ceilings are set in primordial-common.toml.
 */
public final class AttributeCeiling {
    public static final double MAX_HEALTH=1_000_000;
    public static final double ARMOR=1024;
    private AttributeCeiling() {}
    /**
     * Lifts to the ceilings set in primordial-common.toml (attributes; 0 leaves the game's own), or to the defaults
     * above while the config is not loaded yet.
     */
    public static void lift() {
        var config=local.primordial.affix.AffixConfig.SPEC;
        lift(Attributes.MAX_HEALTH,config.isLoaded()?local.primordial.affix.AffixConfig.MAX_HEALTH_CEILING.get():MAX_HEALTH);
        lift(Attributes.ARMOR,config.isLoaded()?local.primordial.affix.AffixConfig.ARMOR_CEILING.get():ARMOR);
    }
    private static void lift(Attribute attribute,double ceiling) {
        if(attribute instanceof RangedAttribute ranged){
            var bounds=(RangedAttributeAccessor)ranged;
            if(bounds.angelMaxValue()<ceiling)bounds.angelSetMaxValue(ceiling);
        }
    }
    public static double maxHealth() {return ceiling(Attributes.MAX_HEALTH,1024);}
    public static double armor() {return ceiling(Attributes.ARMOR,30);}
    private static double ceiling(Attribute attribute,double vanilla) {
        return attribute instanceof RangedAttribute ranged?((RangedAttributeAccessor)ranged).angelMaxValue():vanilla;
    }
}
