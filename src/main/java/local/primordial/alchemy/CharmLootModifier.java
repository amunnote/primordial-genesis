package local.primordial.alchemy;

import com.google.common.base.Suppliers;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import local.primordial.Primordial;
import local.primordial.item.AlchemyRecipeItem;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.common.loot.LootModifier;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Charms and accessories in chests, by one rule: whatever belongs to a dimension (a charm's recipe, a charm or an accessory
 * itself) can turn up in any chest of that dimension. The richer the chest, the likelier, and the more it leans to the
 * higher tiers; the alchemists' own buildings are likeliest of all. A chest gives at most one charm (a recipe or the
 * charm itself) and at most two accessories (recipes or the accessory itself), never the same one twice.
 * <p>
 * A recipe every player already knows is not given (as with AlchemyRecipeLootModifier), except in the Spirit Realm.
 */
public final class CharmLootModifier extends LootModifier {
    public static final Supplier<Codec<CharmLootModifier>> CODEC=Suppliers.memoize(()->RecordCodecBuilder.create(inst->
        codecStart(inst)
            .and(Codec.FLOAT.optionalFieldOf("charm_chance",0.12F).forGetter(m->m.charmChance))
            .and(Codec.FLOAT.optionalFieldOf("accessory_chance",0.06F).forGetter(m->m.accessoryChance))
            .apply(inst,CharmLootModifier::new)));
    /** how a chest's worth multiplies the chances: an ordinary chest, a richer one, a treasure, an alchemist's */
    public enum Worth {
        COMMON(0.5F),NORMAL(1),RARE(2),ALCHEMY(5),ALCHEMY_HEART(7);
        public final float factor;Worth(float factor){this.factor=factor;}
        boolean rich(){return this!=COMMON&&this!=NORMAL;}
    }
    /** something a chest can give: a recipe or an item; a charm or an accessory; its tier; the dimensions it belongs to (empty: all) */
    public record Entry(ResourceLocation id,boolean recipe,boolean charm,int tier,Set<ResourceKey<Level>> dimensions) {}

    static final ResourceKey<Level> OVERWORLD=Level.OVERWORLD,NETHER=Level.NETHER,END=Level.END;
    public static final List<Entry> ENTRIES=new ArrayList<>();
    static {
        // charm recipes, each in the dimensions of the places it used to be found
        charm("breaking_edge_charm",1,OVERWORLD);charm("spellbreaker_charm",1,OVERWORLD);
        charm("hundred_forged_charm",1,OVERWORLD);charm("crystal_vestment_charm",1,OVERWORLD);
        charm("conquest_charm",2,OVERWORLD,NETHER);charm("arcane_pact_charm",2,OVERWORLD,NETHER);
        charm("bulwark_pact_charm",2,OVERWORLD);charm("astral_pact_charm",2,OVERWORLD);
        charm("swift_pact_charm",2,OVERWORLD,NETHER);charm("swiftstring_pact_charm",2,OVERWORLD);
        charm("law_of_arms_charm",3,NETHER);charm("law_of_arcana_charm",3,END);
        charm("law_of_gale_charm",3,OVERWORLD);charm("law_of_tailwind_charm",3,OVERWORLD,END);
        charm("unyielding_body_charm",3,OVERWORLD,NETHER);charm("arcane_harmony_charm",3,OVERWORLD,END);
        // charms found as they are
        ENTRIES.add(new Entry(id("worn_traveler_charm"),false,true,1,Set.of(OVERWORLD)));
        ENTRIES.add(new Entry(id("iron_vitality_charm"),false,true,1,Set.of(OVERWORLD)));
        // accessories: the glowstone earring as it is, and every affix accessory's recipe, anywhere
        ENTRIES.add(new Entry(id("glowstone_earring"),false,false,1,Set.of(OVERWORLD)));
        for(var affix:local.primordial.affix.MobAffix.values())ENTRIES.add(new Entry(id(affix.name().toLowerCase(java.util.Locale.ROOT)+"_accessory"),true,false,2,Set.of()));
    }
    private static ResourceLocation id(String path){return new ResourceLocation(Primordial.ID,path);}
    @SafeVarargs private static void charm(String path,int tier,ResourceKey<Level>... dims){ENTRIES.add(new Entry(id(path),true,true,tier,Set.of(dims)));}

    /** what a chest is worth, by its loot table */
    public static Worth worth(ResourceLocation table) {
        String path=table.getPath();
        if(table.getNamespace().equals(Primordial.ID)){
            if(Set.of("chests/stargazer_tower_top","chests/abandoned_workshop_lab","chests/primordial_sanctum","chests/sky_sanctum","chests/sin_spire").contains(path))return Worth.ALCHEMY_HEART;
            if(path.startsWith("chests/guardian_"))return Worth.RARE;   // the four guardians' shrines
            return Worth.ALCHEMY;
        }
        if(!table.getNamespace().equals("minecraft"))return Worth.COMMON;
        return switch(path){
            case "chests/woodland_mansion","chests/stronghold_library","chests/ancient_city","chests/bastion_treasure",
                 "chests/end_city_treasure","chests/buried_treasure"->Worth.RARE;
            case "chests/simple_dungeon","chests/desert_pyramid","chests/jungle_temple","chests/underwater_ruin_big","chests/shipwreck_treasure",
                 "chests/stronghold_corridor","chests/stronghold_crossing","chests/nether_bridge","chests/bastion_other","chests/bastion_bridge",
                 "chests/bastion_hoglin_stable","chests/ancient_city_ice_box"->Worth.NORMAL;
            default->Worth.COMMON;
        };
    }
    /** how likely an entry is drawn from its pool: the lower tiers commoner; a rich chest leans to the higher */
    static float weight(Entry entry,Worth worth) {
        if(!entry.charm())return entry.recipe()?0.5F:8;   // the earring stands out among the 32 accessory recipes
        if(!entry.recipe())return 12;   // the charms found as they are: the commonest finds
        float base=entry.tier()==1?6:entry.tier()==2?3:1.5F;
        if(worth.rich())base*=entry.tier()==2?1.5F:entry.tier()==3?3:1;
        return base;
    }

    private final float charmChance,accessoryChance;
    public CharmLootModifier(LootItemCondition[] conditions,float charmChance,float accessoryChance) {
        super(conditions);this.charmChance=charmChance;this.accessoryChance=accessoryChance;
    }

    @Override protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot,LootContext context) {
        var table=context.getQueriedLootTableId();
        if(!table.getPath().startsWith("chests/")||table.getPath().equals("chests/spawn_bonus_chest"))return loot;
        var level=context.getLevel();var worth=worth(table);var random=context.getRandom();
        var taken=new ArrayList<Entry>();
        if(random.nextFloat()<Math.min(0.9F,charmChance*worth.factor)){var e=draw(level,worth,true,taken,random);if(e!=null){taken.add(e);loot.add(stack(e));}}
        for(int i=0;i<2;i++)if(random.nextFloat()<Math.min(0.9F,accessoryChance*worth.factor)){var e=draw(level,worth,false,taken,random);if(e!=null){taken.add(e);loot.add(stack(e));}}
        return loot;
    }
    /** one entry of the kind asked, for this chest's dimension, not yet taken, its recipe not known to everyone */
    static Entry draw(ServerLevel level,Worth worth,boolean charm,List<Entry> taken,RandomSource random) {
        boolean realm=level.dimension()==local.primordial.spirit.SpiritRealm.LEVEL;
        var knowledge=AlchemyWorldKnowledge.get(level.getServer());
        var pool=new ArrayList<Entry>();float total=0;
        for(var e:ENTRIES){
            if(e.charm()!=charm||taken.contains(e))continue;
            if(!e.dimensions().isEmpty()&&!e.dimensions().contains(level.dimension()))continue;
            if(e.recipe()?!realm&&knowledge.everyoneKnows(e.id()):!ForgeRegistries.ITEMS.containsKey(e.id()))continue;
            pool.add(e);total+=weight(e,worth);
        }
        if(pool.isEmpty())return null;
        float roll=random.nextFloat()*total;
        for(var e:pool){roll-=weight(e,worth);if(roll<0)return e;}
        return pool.get(pool.size()-1);
    }
    static ItemStack stack(Entry e) {return e.recipe()?AlchemyRecipeItem.create(e.id()):new ItemStack(ForgeRegistries.ITEMS.getValue(e.id()));}
    @Override public Codec<? extends IGlobalLootModifier> codec() {return CODEC.get();}
}
