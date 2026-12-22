package local.primordial.smoke;

import java.util.HashMap;
import local.primordial.Primordial;
import local.primordial.item.AlchemyRecipeItem;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("primordial")
@PrefixGameTestTemplate(false)
public final class RecipeLootGameTests {
    /** a recipe for a charm or an accessory, or the charm or accessory itself (CharmLootModifier's) */
    static boolean charmOrAccessory(net.minecraft.world.item.ItemStack stack) {
        if(stack.getItem() instanceof AlchemyRecipeItem){var id=AlchemyRecipeItem.recipe(stack);return id!=null&&(id.getPath().endsWith("_charm")||id.getPath().endsWith("_accessory"));}
        var id=net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(stack.getItem());
        return id!=null&&(id.getPath().endsWith("_charm")||id.getPath().equals("glowstone_earring"));
    }
    static boolean charm(net.minecraft.world.item.ItemStack stack) {
        if(stack.getItem() instanceof AlchemyRecipeItem){var id=AlchemyRecipeItem.recipe(stack);return id!=null&&id.getPath().endsWith("_charm");}
        var id=net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(stack.getItem());return id!=null&&id.getPath().endsWith("_charm");
    }
    @GameTest(template="empty",timeoutTicks=400) public static void atMostOneRecipePerChest(GameTestHelper helper) {
        var level=helper.getLevel();
        var table=level.getServer().getLootData().getLootTable(new ResourceLocation(Primordial.ID,"chests/alchemy_laboratory"));
        var counts=new HashMap<String,Integer>();int rolls=3000,withCharm=0;
        for(int i=0;i<rolls;i++){
            var params=new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN,helper.absoluteVec(new net.minecraft.world.phys.Vec3(1,2,1))).create(LootContextParamSets.CHEST);
            int charms=0,accessories=0,others=0;
            for(var stack:table.getRandomItems(params)){
                if(charmOrAccessory(stack)){if(charm(stack))charms++;else accessories++;
                    counts.merge(stack.getItem() instanceof AlchemyRecipeItem?String.valueOf(AlchemyRecipeItem.recipe(stack)):stack.getItem().toString(),1,Integer::sum);}
                else if(stack.getItem() instanceof AlchemyRecipeItem)others+=stack.getCount();
            }
            // CharmLootModifier: at most one charm and two accessories; the other recipe rules still give at most one
            helper.assertTrue(charms<=1&&accessories<=2&&others<=1,"a chest held "+charms+" charms, "+accessories+" accessories, "+others+" other recipes");
            if(charms==1)withCharm++;
        }
        // an alchemist's chest: a charm 60% of the time (0.12 x5)
        helper.assertTrue(withCharm>rolls*0.5&&withCharm<rolls*0.7,"share of chests with a charm: "+withCharm+"/"+rolls);
        // the first tier is commoner than the third: the four of each together, as any two alone are often the other way round by chance
        int first=0,third=0;
        for(var id:java.util.List.of("breaking_edge_charm","spellbreaker_charm","hundred_forged_charm","crystal_vestment_charm"))first+=counts.getOrDefault(Primordial.ID+":"+id,0);
        for(var id:java.util.List.of("law_of_gale_charm","law_of_tailwind_charm","unyielding_body_charm","arcane_harmony_charm"))third+=counts.getOrDefault(Primordial.ID+":"+id,0);
        helper.assertTrue(first>third&&third>0,"first tier commoner than the third, and the third still found: "+first+" / "+third);
        // a charm of the nether alone is not found in the overworld's chests
        helper.assertTrue(!counts.containsKey(Primordial.ID+":law_of_arms_charm"),"the nether's law of arms stays in the nether: "+counts.keySet());
        helper.succeed();
    }
}
