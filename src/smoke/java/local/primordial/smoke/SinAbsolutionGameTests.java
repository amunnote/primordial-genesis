package local.primordial.smoke;

import local.primordial.Primordial;
import local.primordial.affix.AffixCombat;
import local.primordial.affix.BossAffix;
import local.primordial.alchemy.AlchemyKnowledge;
import local.primordial.sage.SageHeart;
import local.primordial.sage.SinAbsolutions;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import top.theillusivec4.curios.api.CuriosApi;

/** The seven absolutions: each lifts its curse of the Sage Gift and adds its power. */
@GameTestHolder("primordial")
@PrefixGameTestTemplate(false)
public final class SinAbsolutionGameTests {
    /** the accessory slots come with the Gift, so the Gift goes on first; a high level keeps its health cap out of the way */
    private static void wear(Player player,BossAffix sin) {wear(player,sin,0);}
    private static void wear(Player player,BossAffix sin,int index) {
        var worn=CuriosApi.getCuriosInventory(player).orElseThrow(IllegalStateException::new);
        if(!worn.isEquipped(Primordial.SAGE_HEART.get())){if(player.experienceLevel<100)player.experienceLevel=100;PurificationCrystalGameTests.sageGift(player);}
        CuriosApi.getCuriosInventory(player).orElseThrow(IllegalStateException::new)
            .setEquippedCurio(Primordial.ALCHEMICAL_ACCESSORY_SLOT,index,new ItemStack(SinAbsolutions.ITEMS.get(sin).get()));
        TestSlots.tick(player);
    }
    @GameTest(template="empty") public static void eachBringsItsOwnSlotAndNoneTwice(GameTestHelper helper) {
        var player=helper.makeMockSurvivalPlayer();player.experienceLevel=100;
        PurificationCrystalGameTests.sageGift(player);
        String slot=Primordial.ALCHEMICAL_ACCESSORY_SLOT;
        helper.assertTrue(TestSlots.slots(player,slot)==3,"the Gift opens three accessory slots: "+TestSlots.slots(player,slot));
        // what the Curios screen asks before an item may be placed: the slot's tag (wear() below sets the stack directly and skips it)
        for(var sin:BossAffix.values())helper.assertTrue(CuriosApi.isStackValid(new top.theillusivec4.curios.api.SlotContext(slot,player,0,false,true),
            new ItemStack(SinAbsolutions.ITEMS.get(sin).get())),sin+" may be placed in an alchemical accessory slot");
        int index=0;
        for(var sin:BossAffix.values()){
            wear(player,sin,index++);
            helper.assertTrue(TestSlots.slots(player,slot)==3+index,sin+" brings a slot of its own: "+TestSlots.slots(player,slot));
        }
        for(var sin:BossAffix.values())helper.assertTrue(SinAbsolutions.wears(player,sin),"all seven worn together: "+sin);
        var pride=SinAbsolutions.ITEMS.get(BossAffix.PRIDE).get();
        int at=java.util.Arrays.asList(BossAffix.values()).indexOf(BossAffix.PRIDE);
        var item=(top.theillusivec4.curios.api.type.capability.ICurioItem)pride;
        helper.assertTrue(!item.canEquip(new top.theillusivec4.curios.api.SlotContext(slot,player,8,false,true),new ItemStack(pride)),"a second of the same is refused");
        helper.assertTrue(item.canEquip(new top.theillusivec4.curios.api.SlotContext(slot,player,at,false,true),new ItemStack(pride)),"its own slot is still its own");
        var fresh=helper.makeMockSurvivalPlayer();PurificationCrystalGameTests.sageGift(fresh);
        helper.assertTrue(item.canEquip(new top.theillusivec4.curios.api.SlotContext(slot,fresh,0,false,true),new ItemStack(pride)),"the first is welcome");
        CuriosApi.getCuriosInventory(player).orElseThrow(IllegalStateException::new).setEquippedCurio(slot,0,ItemStack.EMPTY);
        TestSlots.tick(player);
        helper.assertTrue(TestSlots.slots(player,slot)==9,"taken off, its slot goes with it: "+TestSlots.slots(player,slot));
        helper.succeed();
    }
    /** after a reload the Gift's slots are read back as cached; putting an absolution on must not make Curios drop them */
    @GameTest(template="empty") public static void theGiftsSlotsOutliveAReload(GameTestHelper helper) {
        var player=helper.makeMockSurvivalPlayer();player.experienceLevel=100;
        PurificationCrystalGameTests.sageGift(player);
        String slot=Primordial.ALCHEMICAL_ACCESSORY_SLOT;
        var inventory=CuriosApi.getCuriosInventory(player).orElseThrow(IllegalStateException::new);
        // what loading a save does: Curios reads the item-given slot modifiers back as cached ones ("CachedModifiers")
        inventory.getCurios().values().forEach(handler->handler.getCachedModifiers().addAll(handler.getModifiers().values()));
        boolean cached=inventory.getStacksHandler(slot).map(handler->!handler.getCachedModifiers().isEmpty()).orElse(false);
        helper.assertTrue(cached,"the reload leaves the Gift's accessory slots cached, as a real one does");
        helper.assertTrue(TestSlots.slots(player,slot)==3,"three accessory slots after the reload: "+TestSlots.slots(player,slot));
        inventory.setEquippedCurio(slot,0,new ItemStack(SinAbsolutions.ITEMS.get(BossAffix.PRIDE).get()));
        TestSlots.tick(player);TestSlots.tick(player);
        helper.assertTrue(TestSlots.slots(player,slot)==4,"the Gift's three and the absolution's own: "+TestSlots.slots(player,slot));
        inventory.setEquippedCurio(slot,1,new ItemStack(SinAbsolutions.ITEMS.get(BossAffix.WRATH).get()));
        TestSlots.tick(player);
        helper.assertTrue(TestSlots.slots(player,slot)==5,"a second absolution adds one more: "+TestSlots.slots(player,slot));
        helper.succeed();
    }
    private static void unlock(Player player) {
        CompoundTag saved=player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        saved.putBoolean("primordial:sage_nether_unlocked",true);
        saved.putBoolean("primordial:sage_end_unlocked",true);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG,saved);
    }
    private static void tick(Player player) {SinAbsolutions.tick(new TickEvent.PlayerTickEvent(TickEvent.Phase.END,player));}

    @GameTest(template="empty") public static void sevenOfThemEachWithItsCurseAndRecipe(GameTestHelper helper) {
        var curses=new java.util.TreeSet<Integer>();
        for(var sin:BossAffix.values()){
            helper.assertTrue(SinAbsolutions.ITEMS.get(sin).isPresent(),sin+" has an absolution");
            curses.add(SinAbsolutions.curse(sin));
            helper.assertTrue(SinAbsolutions.lifting(SinAbsolutions.curse(sin))==sin,sin+" maps back from its curse");
            var recipe=SinAbsolutions.RECIPES.get(sin);
            helper.assertTrue(AlchemyKnowledge.epiphanyOnly(recipe)&&!AlchemyKnowledge.findable(recipe),sin+": the recipe comes by epiphany only");
            helper.assertTrue(SinAbsolutions.recipe(recipe),"known as an absolution recipe");
        }
        helper.assertTrue(curses.size()==7&&curses.first()==1&&curses.last()==7,"the seven curses, one each: "+curses);
        var player=helper.makeMockSurvivalPlayer();
        helper.assertTrue(!SinAbsolutions.wears(player,BossAffix.PRIDE),"not worn at first");
        wear(player,BossAffix.PRIDE);
        helper.assertTrue(SinAbsolutions.wears(player,BossAffix.PRIDE)&&!SinAbsolutions.wears(player,BossAffix.ENVY),"worn in the accessory slot, and only that one");
        helper.succeed();
    }
    @GameTest(template="empty") public static void prideFreesHealthAndStrikesTrue(GameTestHelper helper) {
        var player=helper.makeMockSurvivalPlayer();PurificationCrystalGameTests.sageGift(player);
        player.getAttribute(Attributes.LUCK).setBaseValue(100);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(40);
        player.experienceLevel=6;SageHeart.maintain(player);
        helper.assertTrue(Math.abs(player.getMaxHealth()-6)<0.001,"cursed: max health held to the level, got "+player.getMaxHealth());
        var zombie=helper.spawn(EntityType.ZOMBIE,1,2,1);
        var source=player.damageSources().playerAttack(player);
        helper.assertTrue(!SinAbsolutions.prideTrue(source),"an ordinary hit without the absolution");
        wear(player,BossAffix.PRIDE);SageHeart.maintain(player);
        helper.assertTrue(Math.abs(player.getMaxHealth()-40)<0.001,"absolved: max health free of the level, got "+player.getMaxHealth());
        helper.assertTrue(SinAbsolutions.prideTrue(source),"the wearer hits as true damage");
        Float through=AffixCombat.piercedArmor(zombie,source,10);
        helper.assertTrue(through!=null&&Math.abs(through-10)<0.001,"armor takes nothing from it: "+through);
        // a non-boss mob with less health than the wearer: its affixes do nothing
        var state=local.primordial.affix.AffixState.assign(zombie,10,java.util.EnumSet.of(local.primordial.affix.MobAffix.ARMOR_PIERCE),null);
        player.setHealth(40);zombie.setHealth(5);
        helper.assertTrue(SinAbsolutions.prideWard(player,state),"a weaker mob is warded against");
        helper.assertTrue(!local.primordial.affix.AffixAccessories.acts(state,local.primordial.affix.MobAffix.ARMOR_PIERCE,player),"so its affix does not act");
        player.setHealth(3);
        helper.assertTrue(!SinAbsolutions.prideWard(player,state),"but not one with more health than the wearer");
        helper.succeed();
    }
    @GameTest(template="empty") public static void greedKeepsAndRaisesBoons(GameTestHelper helper) {
        var player=helper.makeMockSurvivalPlayer();PurificationCrystalGameTests.sageGift(player);
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST,200,0));
        var cursed=player.getEffect(MobEffects.DAMAGE_BOOST);
        helper.assertTrue(cursed.getDuration()<=100&&cursed.getAmplifier()==0,"cursed: halved, level as given: "+cursed);
        player.removeAllEffects();
        wear(player,BossAffix.GREED);
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST,200,0));
        var kept=player.getEffect(MobEffects.DAMAGE_BOOST);
        helper.assertTrue(kept.getDuration()>100&&kept.getAmplifier()==1,"absolved: full time, one level higher: "+kept);
        player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,200,0));
        var harm=player.getEffect(MobEffects.WEAKNESS);
        helper.assertTrue(harm.getDuration()>300&&harm.getAmplifier()==0,"harm is still doubled and not raised: "+harm);
        helper.succeed();
    }
    @GameTest(template="empty") public static void gluttonyRegeneratesAndGrowsByTasting(GameTestHelper helper) {
        var player=helper.makeMockSurvivalPlayer();PurificationCrystalGameTests.sageGift(player);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20);
        player.setHealth(5);
        for(int i=0;i<90;i++)tick(player);
        helper.assertTrue(player.getHealth()==5,"cursed and unabsolved: no natural regeneration, "+player.getHealth());
        wear(player,BossAffix.GLUTTONY);
        for(int i=0;i<SinAbsolutions.REGEN_TICKS+1;i++)tick(player);
        helper.assertTrue(player.getHealth()>=6&&player.getHealth()<7,"absolved: a point every "+SinAbsolutions.REGEN_TICKS+" ticks, "+player.getHealth());
        helper.assertTrue(SinAbsolutions.taste(player,Items.APPLE)&&!SinAbsolutions.taste(player,Items.APPLE),"a food counts once");
        helper.assertTrue(SinAbsolutions.foods(player)==1,"one food tasted");
        helper.assertTrue(SinAbsolutions.regenBonus(1)==0.01&&SinAbsolutions.regenBonus(250)==1.0,"1% a food, to 100%");
        helper.assertTrue(SinAbsolutions.bonusHealth(100)==0&&SinAbsolutions.bonusHealth(103)==6,"2 max health a food past the hundredth");
        int given=0;
        for(var item:net.minecraftforge.registries.ForgeRegistries.ITEMS){
            if(SinAbsolutions.foods(player)>=103)break;
            if(SinAbsolutions.taste(player,item))given++;
        }
        helper.assertTrue(SinAbsolutions.foods(player)==103,"103 foods tasted (the registry gave "+given+")");
        double before=player.getMaxHealth();tick(player);
        helper.assertTrue(Math.abs(player.getMaxHealth()-before-6)<0.001,"three foods past the hundredth: +6 max health, "+before+" -> "+player.getMaxHealth());
        var stack=CuriosApi.getCuriosInventory(player).orElseThrow(IllegalStateException::new).findFirstCurio(SinAbsolutions.ITEMS.get(BossAffix.GLUTTONY).get()).orElseThrow().stack();
        helper.assertTrue(SinAbsolutions.foods(stack)==103,"the count is written on the accessory for its tooltip");
        CuriosApi.getCuriosInventory(player).orElseThrow(IllegalStateException::new).setEquippedCurio(Primordial.ALCHEMICAL_ACCESSORY_SLOT,0,ItemStack.EMPTY);
        TestSlots.tick(player);tick(player);
        helper.assertTrue(Math.abs(player.getMaxHealth()-before)<0.001,"taken off: the health goes with it, "+player.getMaxHealth());
        helper.succeed();
    }
    @GameTest(template="empty") public static void lustStopsTheLeechAndExecutes(GameTestHelper helper) {
        var player=helper.makeMockSurvivalPlayer();
        wear(player,BossAffix.LUST);
        try{
            var spared=helper.spawn(EntityType.ZOMBIE,1,2,1);spared.setHealth(10);
            SinAbsolutions.forcedExecution=false;
            spared.hurt(player.damageSources().playerAttack(player),9);
            helper.assertTrue(spared.isAlive()&&spared.getHealth()<=spared.getMaxHealth()*SinAbsolutions.EXECUTE_HEALTH,"the roll failed: left alive at low health, "+spared.getHealth());
            var doomed=helper.spawn(EntityType.ZOMBIE,2,2,1);doomed.setHealth(10);
            SinAbsolutions.forcedExecution=true;
            doomed.hurt(player.damageSources().playerAttack(player),9);
            helper.assertTrue(!doomed.isAlive(),"the roll held: killed outright, health "+doomed.getHealth());
            var hale=helper.spawn(EntityType.ZOMBIE,1,2,2);
            hale.hurt(player.damageSources().playerAttack(player),4);
            helper.assertTrue(hale.isAlive(),"a hit that leaves it above the threshold kills nothing");
        }finally{SinAbsolutions.forcedExecution=null;}
        helper.succeed();
    }
    @GameTest(template="empty") public static void envyCountsArmorOnlyToItsOwn(GameTestHelper helper) {
        var player=helper.makeMockSurvivalPlayer();var foe=helper.makeMockSurvivalPlayer();
        player.getAttribute(Attributes.ARMOR).setBaseValue(5);foe.getAttribute(Attributes.ARMOR).setBaseValue(20);
        helper.assertTrue(SinAbsolutions.envyArmor(foe,player,20)==20,"without the absolution all of the foe armor counts");
        wear(player,BossAffix.ENVY);SageHeart.maintain(player);
        helper.assertTrue(SinAbsolutions.envyArmor(foe,player,20)==5,"with it only as much as the wearer has");
        helper.assertTrue(SinAbsolutions.envyArmor(foe,player,3)==3,"less armor than the wearer is untouched");
        var source=player.damageSources().playerAttack(player);
        Float through=AffixCombat.piercedArmor(foe,source,10);
        float expected=net.minecraft.world.damagesource.CombatRules.getDamageAfterAbsorb(10,5,0);
        helper.assertTrue(through!=null&&Math.abs(through-expected)<0.001,"a hit is cut by 5 armor, not 20: "+through+" vs "+expected);
        helper.succeed();
    }
    @GameTest(template="empty") public static void slothIsLeftAloneUnlessItStrikes(GameTestHelper helper) {
        var player=helper.makeMockSurvivalPlayer();PurificationCrystalGameTests.sageGift(player);unlock(player);
        var zombie=helper.spawn(EntityType.ZOMBIE,1,2,1);
        helper.assertTrue(SageHeart.enemyOf(zombie,player),"cursed: every creature is its enemy");
        wear(player,BossAffix.SLOTH);
        helper.assertTrue(!SageHeart.enemyOf(zombie,player),"absolved: the curse sets nothing on it");
        helper.assertTrue(SinAbsolutions.slothSpares(zombie,player),"an unprovoked mob spares the wearer");
        zombie.setTarget(player);
        helper.assertTrue(zombie.getTarget()==null,"and cannot take it as a target");
        helper.assertTrue(SinAbsolutions.drowsyInterval(zombie,0,20)==20,"not drowsy yet: attacks at its own pace");
        player.setPos(zombie.getX()+1,zombie.getY(),zombie.getZ());player.tickCount=20;tick(player);
        helper.assertTrue(SinAbsolutions.drowsy(zombie),"a monster near the wearer grows drowsy");
        helper.assertTrue(SinAbsolutions.drowsyInterval(zombie,0,20)==25,"its attacks come a quarter further apart");
        helper.assertTrue(SinAbsolutions.drowsyInterval(zombie,20,19)==19,"a cooldown merely running down is left alone");
        double base=zombie.getAttributeBaseValue(Attributes.MOVEMENT_SPEED);
        helper.assertTrue(zombie.getAttributeValue(Attributes.MOVEMENT_SPEED)<base*0.85,"and it moves slower: "+zombie.getAttributeValue(Attributes.MOVEMENT_SPEED)+" of "+base);
        zombie.hurt(player.damageSources().playerAttack(player),1);
        helper.assertTrue(SinAbsolutions.provoked(zombie,player)&&!SinAbsolutions.slothSpares(zombie,player),"struck, it may strike back");
        zombie.setTarget(player);
        helper.assertTrue(zombie.getTarget()==player,"and takes the wearer as its target");
        helper.succeed();
    }
    @GameTest(template="empty") public static void wrathGrowsAsHealthFalls(GameTestHelper helper) {
        var player=helper.makeMockSurvivalPlayer();player.experienceLevel=100;
        PurificationCrystalGameTests.sageGift(player);unlock(player);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20);player.setHealth(20);
        helper.assertTrue(SinAbsolutions.wrathBonus(player)==0,"nothing at full health");
        player.setHealth(10);
        helper.assertTrue(Math.abs(SinAbsolutions.wrathBonus(player)-0.25)<0.001,"+25% at half health");
        var plain=helper.spawn(EntityType.IRON_GOLEM,1,2,1);
        plain.hurt(player.damageSources().playerAttack(player),10);
        float without=plain.getMaxHealth()-plain.getHealth();
        helper.assertTrue(Math.abs(without-5)<0.01,"cursed: a bare hand keeps half its harm, "+without);
        wear(player,BossAffix.WRATH);player.setHealth(10);
        var raged=helper.spawn(EntityType.IRON_GOLEM,2,2,2);
        raged.hurt(player.damageSources().playerAttack(player),10);
        float with=raged.getMaxHealth()-raged.getHealth();
        helper.assertTrue(without>0&&Math.abs(with-12.5)<0.01,"absolved: whole again, and a quarter harder at half health: "+without+" -> "+with);
        helper.succeed();
    }
}
