package local.primordial.smoke;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Map;
import local.primordial.Primordial;
import local.primordial.item.AlchemistGiftItem;
import local.primordial.item.SageHeartItem;
import local.primordial.sage.GiftConfig;
import local.primordial.sage.SageHeart;
import local.primordial.sage.SageProgress;
import local.primordial.sage.SageText;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;

/** The [sageGift] and [alchemistGift] options: the defaults are the mod as designed, and each one changes what it says. */
@GameTestHolder("primordial")
@PrefixGameTestTemplate(false)
public final class GiftConfigGameTests {
    /** sets the option in memory only (see ConfigOptionGameTests.with), runs the check, then puts it back */
    private static <T> void with(ForgeConfigSpec.ConfigValue<T> option,T value,Runnable check) {
        try{
            var cached=ForgeConfigSpec.ConfigValue.class.getDeclaredField("cachedValue");cached.setAccessible(true);
            option.get();cached.set(option,value);
        }catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
        try{check.run();}finally{option.clearCache();}
    }
    private static Player wearer(GameTestHelper helper) {return wearer(helper,helper.makeMockPlayer());}
    private static Player wearer(GameTestHelper helper,Player player) {
        CuriosApi.getCuriosInventory(player).orElseThrow(IllegalStateException::new)
            .setEquippedCurio(Primordial.SAGE_SLOT,0,new ItemStack(Primordial.SAGE_HEART.get()));
        TestSlots.tick(player);
        return player;
    }
    private static void unlock(Player player) {
        CompoundTag saved=player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        saved.putBoolean("primordial:sage_nether_unlocked",true);saved.putBoolean("primordial:sage_end_unlocked",true);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG,saved);
    }
    private static String key(Component component) {
        return component.getContents() instanceof TranslatableContents translatable?translatable.getKey():"";
    }
    private static boolean close(double a,double b) {return Math.abs(a-b)<0.0001;}

    @GameTest(template="empty") public static void defaultsAreTheDesign(GameTestHelper helper) {
        helper.assertTrue(close(SageProgress.damageBonus(10),0.10)&&close(SageProgress.damageBonus(50),0.33),"damage +1% each, at most 33%");
        helper.assertTrue(close(SageProgress.reductionBonus(10),0.05)&&close(SageProgress.reductionBonus(100),0.33),"reduction +0.5% each, at most 33%");
        helper.assertTrue(close(SageProgress.luckBonus(20),0.20),"luck +1% each");
        helper.assertTrue(close(SageHeart.treasureShare(),1)&&close(SageHeart.pseudoShare(),0.75)&&close(SageHeart.ordinaryShare(),0.5)&&close(SageHeart.pseudoArmorShare(),0.5),"weapon and armor shares");
        helper.assertTrue(AlchemistGiftItem.tutorLevel()==10&&AlchemistGiftItem.tutorInterval()==40&&close(AlchemistGiftItem.mend(),1),"Alchemist's Gift: level 10, every 2 s, 1 health a second");
        for(int n=1;n<=7;n++){
            helper.assertTrue(SageText.curseOn(n),"curse "+n+" is on");
            helper.assertTrue(key(SageText.curse(n)).equals("tooltip.primordial.sage.curse"+n),"curse "+n+" reads as it always has: "+key(SageText.curse(n)));
        }
        helper.assertTrue(SageText.percent(0.005).equals("0.5%")&&SageText.percent(0.33).equals("33%")&&SageText.number(2.0).equals("2"),"numbers read cleanly");
        var paths=new HashSet<>(GiftConfig.paths());
        long gifts=paths.stream().filter(path->path.startsWith("sageGift.")||path.startsWith("alchemistGift.")).count();
        helper.assertTrue(gifts==30&&paths.contains("sageGift.curses.healthPerLevel")&&paths.contains("alchemistGift.mendPerSecond"),"every option is synced: "+gifts);
        helper.succeed();
    }

    @GameTest(template="empty") public static void levelAndHealthCaps(GameTestHelper helper) {
        var player=wearer(helper);
        player.getAttribute(Attributes.LUCK).setBaseValue(0);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(40);
        int luck=(int)player.getAttributeValue(Attributes.LUCK);
        with(GiftConfig.LEVELS_PER_LUCK,2D,()->{
            player.experienceLevel=1000;SageHeart.maintain(player);
            helper.assertTrue(player.experienceLevel==luck*2,"level capped at twice the luck: "+player.experienceLevel+" luck "+luck);
        });
        with(GiftConfig.LEVEL_CAP,false,()->{
            player.experienceLevel=1000;SageHeart.maintain(player);
            helper.assertTrue(player.experienceLevel==1000,"no level cap");
        });
        with(GiftConfig.HEALTH_PER_LEVEL,2D,()->{
            player.experienceLevel=6;SageHeart.maintain(player);
            helper.assertTrue(close(player.getMaxHealth(),12),"level 6 allows 12 health: "+player.getMaxHealth());
        });
        with(GiftConfig.HEALTH_CAP,false,()->{
            player.experienceLevel=6;SageHeart.maintain(player);
            helper.assertTrue(close(player.getMaxHealth(),40),"no health cap: "+player.getMaxHealth());
            helper.assertTrue(key(SageText.curse(3)).equals("tooltip.primordial.sage.curse3.level"),"curse 3 then speaks only of the level");
        });
        player.experienceLevel=6;SageHeart.maintain(player);
        helper.assertTrue(close(player.getMaxHealth(),6),"back to the default: "+player.getMaxHealth());
        helper.succeed();
    }

    @GameTest(template="empty") public static void hungerAndEffectDurations(GameTestHelper helper) {
        var player=wearer(helper);
        with(GiftConfig.NO_HUNGER,false,()->{
            player.getFoodData().setFoodLevel(3);SageHeart.maintain(player);
            helper.assertTrue(player.getFoodData().getFoodLevel()==3,"hunger works when the first curse is off");
            helper.assertTrue(!SageHeart.hungerLocked(player)&&!SageText.curseOn(1),"and it says so");
            // the game's own upkeep runs again: effort costs food, a full stomach heals, and one cannot eat past full
            var food=player.getFoodData();
            food.setFoodLevel(20);food.setSaturation(0);food.setExhaustion(4.5F);food.tick(player);SageHeart.maintain(player);
            helper.assertTrue(food.getFoodLevel()==19,"effort costs food: "+food.getFoodLevel());
            food.setFoodLevel(20);food.setSaturation(0);
            helper.assertTrue(!player.canEat(false),"full: nothing more to eat");
            player.setHealth(1);float before=player.getHealth();
            with(GiftConfig.HEALTH_CAP,false,()->{SageHeart.maintain(player);for(int i=0;i<90;i++)food.tick(player);});
            helper.assertTrue(player.getHealth()>before,"natural healing is back: "+player.getHealth());
        });
        player.getFoodData().setFoodLevel(3);SageHeart.maintain(player);
        helper.assertTrue(player.getFoodData().getFoodLevel()==20,"held full by default");
        helper.assertTrue(SageHeart.hungerLocked(player)&&player.canEat(false),"locked by default: no bar, and food can always be eaten");
        player.getFoodData().setExhaustion(4.5F);player.getFoodData().tick(player);
        helper.assertTrue(player.getFoodData().getFoodLevel()==20,"effort costs nothing by default");
        with(GiftConfig.BENEFICIAL_DURATION,1D,()->with(GiftConfig.HARMFUL_DURATION,3D,()->{
            var speed=SageHeart.effect(player,new MobEffectInstance(MobEffects.MOVEMENT_SPEED,200));
            var poison=SageHeart.effect(player,new MobEffectInstance(MobEffects.POISON,200));
            helper.assertTrue(speed.getDuration()==200&&poison.getDuration()==600,"durations x1 and x3: "+speed.getDuration()+" "+poison.getDuration());
            helper.assertTrue(key(SageText.curse(2)).equals("tooltip.primordial.sage.curse2.custom"),"curse 2 reads with its numbers");
        }));
        with(GiftConfig.BENEFICIAL_DURATION,1D,()->with(GiftConfig.HARMFUL_DURATION,1D,()->
            helper.assertTrue(!SageText.curseOn(2),"durations x1 is no curse")));
        helper.succeed();
    }

    /** the hearts on screen stop where the third curse does, and only while it holds */
    @GameTest(template="empty") public static void heartsShownFollowTheCurse(GameTestHelper helper) {
        var bare=helper.makeMockPlayer();
        helper.assertTrue(SageHeart.shownHealthCeiling(bare)==Float.MAX_VALUE,"no limit without the gift");
        var player=wearer(helper);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
        int luck=(int)player.getAttributeValue(Attributes.LUCK);
        helper.assertTrue(SageHeart.shownHealthCeiling(player)==luck,"by default never past the luck: "+SageHeart.shownHealthCeiling(player)+" luck "+luck);
        with(GiftConfig.HEALTH_PER_LEVEL,4D,()->helper.assertTrue(SageHeart.shownHealthCeiling(player)==luck*4,"4 health a level: "+SageHeart.shownHealthCeiling(player)));
        with(GiftConfig.LEVELS_PER_LUCK,3D,()->helper.assertTrue(SageHeart.shownHealthCeiling(player)==luck*3,"3 levels a point of luck: "+SageHeart.shownHealthCeiling(player)));
        with(GiftConfig.HEALTH_CAP,false,()->helper.assertTrue(SageHeart.shownHealthCeiling(player)==400,"no health cap: all of it shows"));
        with(GiftConfig.LEVEL_CAP,false,()->helper.assertTrue(SageHeart.shownHealthCeiling(player)==400,"levels unbounded: max health alone decides"));
        helper.succeed();
    }

    @GameTest(template="empty") public static void netherAndEndCurses(GameTestHelper helper) {
        var player=wearer(helper,helper.makeMockSurvivalPlayer());unlock(player);
        var zombie=helper.spawn(EntityType.ZOMBIE,1,2,1);
        helper.assertTrue(SageHeart.enemyOf(zombie,player),"the End's curse turns creatures on the wearer");
        with(GiftConfig.END_HOSTILITY,false,()->helper.assertTrue(!SageHeart.enemyOf(zombie,player),"not when it is off"));
        with(GiftConfig.ORDINARY_WEAPON_SHARE,0.2,()->{
            helper.assertTrue(close(SageHeart.weaponShare(ItemStack.EMPTY),0.2),"an ordinary weapon keeps 20%");
            helper.assertTrue(key(SageText.curse(6)).equals("tooltip.primordial.sage.curse6.custom"),"curse 6 reads with its numbers");
        });
        with(GiftConfig.PSEUDO_ARMOR_SHARE,0.4,()->{
            helper.assertTrue(close(SageHeart.pseudoArmorShare(),0.4),"pseudo armor keeps 40%");
            var args=((TranslatableContents)SageText.curse(5).getContents()).getArgs();
            helper.assertTrue(args.length==1&&"40%".equals(args[0]),"curse 5 says 40%");
        });
        with(GiftConfig.NETHER_LIFESTEAL,false,()->{
            var lines=new ArrayList<Component>();SageHeartItem.appendCurses(lines,true,3);
            var line=lines.get(3);
            helper.assertTrue(line.getSiblings().get(0).getStyle().isStrikethrough(),"a curse turned off is struck through");
            helper.assertTrue(line.getSiblings().stream().anyMatch(part->key(part).equals("tooltip.primordial.sage.disabled")),"and marked as turned off");
        });
        zombie.discard();
        helper.succeed();
    }

    @GameTest(template="empty") public static void growthAndSlots(GameTestHelper helper) {
        with(GiftConfig.DAMAGE_PER_ADVANCEMENT,0.02,()->with(GiftConfig.DAMAGE_CAP,0.5,()->
            helper.assertTrue(close(SageProgress.damageBonus(10),0.2)&&close(SageProgress.damageBonus(40),0.5),"+2% each, at most 50%")));
        var player=helper.makeMockPlayer();
        var context=new SlotContext(Primordial.SAGE_SLOT,player,0,false,true);
        var stack=new ItemStack(Primordial.SAGE_HEART.get());
        with(GiftConfig.LUCK,25D,()->with(GiftConfig.CHARM_SLOTS,2,()->with(GiftConfig.ACCESSORY_SLOTS,0,()->{
            var modifiers=((SageHeartItem)stack.getItem()).getAttributeModifiers(context,java.util.UUID.randomUUID(),stack);
            var luck=modifiers.get(Attributes.LUCK);
            helper.assertTrue(luck.size()==1&&close(luck.iterator().next().getAmount(),25),"luck 25");
            var amounts=new ArrayList<Double>();
            for(var entry:modifiers.entries())if(entry.getKey()!=Attributes.LUCK)amounts.add(entry.getValue().getAmount());
            helper.assertTrue(amounts.size()==1&&close(amounts.get(0),2),"two charm slots and no accessory slot: "+amounts);
        })));
        helper.succeed();
    }

    @GameTest(template="empty") public static void alchemistGiftOptions(GameTestHelper helper) {
        with(GiftConfig.TUTOR_BELOW_LEVEL,30,()->with(GiftConfig.TUTOR_INTERVAL_SECONDS,5,()->with(GiftConfig.MEND_PER_SECOND,0D,()->{
            helper.assertTrue(AlchemistGiftItem.tutorLevel()==30&&AlchemistGiftItem.tutorInterval()==100&&AlchemistGiftItem.mend()==0,"level 30, every 5 s, no mending");
            var lines=new ArrayList<Component>();
            new ItemStack(Primordial.ALCHEMIST_GIFT.get()).getItem().appendHoverText(new ItemStack(Primordial.ALCHEMIST_GIFT.get()),helper.getLevel(),lines,net.minecraft.world.item.TooltipFlag.NORMAL);
            helper.assertTrue(lines.stream().noneMatch(line->key(line).equals("tooltip.primordial.alchemist_gift.mend")),"no mending line");
            helper.assertTrue(lines.stream().anyMatch(line->line.getContents() instanceof TranslatableContents t&&t.getKey().equals("tooltip.primordial.alchemist_gift.tutor")
                &&Integer.valueOf(30).equals(t.getArgs()[0])&&Integer.valueOf(5).equals(t.getArgs()[1])),"the tutor line says 30 and 5");
        })));
        with(GiftConfig.ALCHEMIST_DAMAGE,0D,()->{
            var modifiers=((AlchemistGiftItem)Primordial.ALCHEMIST_GIFT.get()).getAttributeModifiers(
                new SlotContext(Primordial.ALCHEMICAL_ACCESSORY_SLOT,helper.makeMockPlayer(),0,false,true),java.util.UUID.randomUUID(),new ItemStack(Primordial.ALCHEMIST_GIFT.get()));
            helper.assertTrue(modifiers.isEmpty(),"no damage bonus at 0");
        });
        helper.succeed();
    }

    @GameTest(template="empty") public static void firstJoinHandouts(GameTestHelper helper) {
        with(GiftConfig.ALCHEMIST_GIVE_ON_FIRST_JOIN,false,()->with(GiftConfig.SAGE_GIVE_ON_FIRST_JOIN,false,()->{
            var player=helper.makeMockPlayer();
            MinecraftForge.EVENT_BUS.post(new net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent(player));
            helper.assertTrue(!player.getInventory().contains(new ItemStack(Primordial.ALCHEMIST_GIFT.get())),"no Alchemist's Gift handed out");
            helper.assertTrue(!player.getInventory().contains(new ItemStack(Primordial.SAGE_HEART.get())),"no Sage's Gift handed out");
        }));
        var player=helper.makeMockPlayer();
        MinecraftForge.EVENT_BUS.post(new net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent(player));
        helper.assertTrue(player.getInventory().contains(new ItemStack(Primordial.ALCHEMIST_GIFT.get()))
            &&player.getInventory().contains(new ItemStack(Primordial.SAGE_HEART.get())),"both handed out by default");
        helper.succeed();
    }

    @GameTest(template="empty") public static void serverValuesRuleTheClient(GameTestHelper helper) {
        var snapshot=GiftConfig.snapshot();
        helper.assertTrue(snapshot.size()==GiftConfig.paths().size()&&"1.0".equals(snapshot.get("sageGift.curses.healthPerLevel")),"the snapshot holds every value: "+snapshot.get("sageGift.curses.healthPerLevel"));
        GiftConfig.receive(Map.of("sageGift.curses.healthPerLevel","3.0"));
        try{
            // on the server thread a client's copy never counts
            helper.assertTrue(close(GiftConfig.get(GiftConfig.HEALTH_PER_LEVEL),1),"the server reads its own value");
            helper.assertTrue(Double.valueOf(1).equals(GiftConfig.byPath("sageGift.curses.healthPerLevel")),"by path as well");
        }finally{GiftConfig.receive(null);}
        helper.assertTrue(GiftConfig.byPath("sageGift.nothing")==null,"an unknown path has no value");
        helper.succeed();
    }
}
