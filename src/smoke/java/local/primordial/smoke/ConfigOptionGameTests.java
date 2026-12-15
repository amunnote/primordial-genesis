package local.primordial.smoke;

import java.util.List;
import java.util.function.Supplier;
import local.primordial.affix.AffixConfig;
import local.primordial.affix.AffixDistribution;
import local.primordial.affix.AffixEligibility;
import local.primordial.affix.AffixEvents;
import local.primordial.affix.MobAffix;
import local.primordial.effect.Protection;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** The options of primordial-common.toml do what they say, and each is put back as it was. */
@GameTestHolder("primordial")
@PrefixGameTestTemplate(false)
public final class ConfigOptionGameTests {
    /**
     * runs the check with the option set, then puts the option back. Only the value Forge keeps in memory is changed:
     * set() would also write the file, and the file watcher may later load a copy written mid-test.
     */
    private static <T> void with(ForgeConfigSpec.ConfigValue<T> option,T value,Runnable check) {
        try{
            var cached=ForgeConfigSpec.ConfigValue.class.getDeclaredField("cachedValue");cached.setAccessible(true);
            option.get();cached.set(option,value);
        }catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
        try{check.run();}finally{option.clearCache();}
    }
    private static boolean eligible(GameTestHelper helper,EntityType<? extends net.minecraft.world.entity.Mob> type) {
        var mob=helper.spawn(type,1,2,1);boolean eligible=AffixEvents.eligible(mob,AffixEvents.isBoss(mob));mob.discard();return eligible;
    }

    @GameTest(template="empty") public static void entityAndDimensionLists(GameTestHelper helper) {
        helper.assertTrue(eligible(helper,EntityType.ZOMBIE)&&eligible(helper,EntityType.SKELETON),"by default both may carry affixes");
        with(AffixConfig.ENTITY_BLACKLIST,List.of("minecraft:zombie"),()->{
            helper.assertTrue(!eligible(helper,EntityType.ZOMBIE),"a blacklisted mob gets none");
            helper.assertTrue(eligible(helper,EntityType.SKELETON),"others still do");
        });
        with(AffixConfig.ENTITY_BLACKLIST,List.of("minecraft:*"),()->helper.assertTrue(!eligible(helper,EntityType.SKELETON),"a whole mod, by modid:*"));
        with(AffixConfig.ENTITY_WHITELIST,List.of("minecraft:skeleton"),()->{
            helper.assertTrue(eligible(helper,EntityType.SKELETON),"a whitelisted mob may");
            helper.assertTrue(!eligible(helper,EntityType.ZOMBIE),"with a whitelist, no other may");
        });
        with(AffixConfig.DIMENSION_BLACKLIST,List.of(helper.getLevel().dimension().location().toString()),
            ()->helper.assertTrue(!eligible(helper,EntityType.ZOMBIE),"none in a blacklisted dimension"));
        helper.assertTrue(eligible(helper,EntityType.ZOMBIE),"all put back");
        helper.succeed();
    }

    @GameTest(template="empty") public static void disabledAffixesNeverRoll(GameTestHelper helper) {
        var zombie=helper.spawn(EntityType.ZOMBIE,1,2,1);
        helper.assertTrue(AffixEligibility.usable(zombie,MobAffix.RUIN),"ruin may roll by default");
        with(AffixConfig.DISABLED_AFFIXES,List.of("ruin","void"),()->{
            helper.assertTrue(!AffixEligibility.usable(zombie,MobAffix.RUIN)&&!AffixEligibility.usable(zombie,MobAffix.VOID),"disabled affixes are not usable");
            for(long seed=0;seed<200;seed++){
                var chosen=AffixDistribution.choose(32,seed,affix->AffixEligibility.usable(zombie,affix));
                helper.assertTrue(!chosen.contains(MobAffix.RUIN)&&!chosen.contains(MobAffix.VOID),"never chosen: "+chosen);
            }
        });
        helper.succeed();
    }

    @GameTest(template="empty") public static void affixCountLimits(GameTestHelper helper) {
        helper.assertTrue(AffixDistribution.maximum(100)==7,"2 + one per 20 levels by default: "+AffixDistribution.maximum(100));
        with(AffixConfig.MAX_AFFIXES,4,()->{
            helper.assertTrue(AffixDistribution.maximum(1000)==4,"capped at 4: "+AffixDistribution.maximum(1000));
            for(int i=0;i<50;i++)helper.assertTrue(AffixDistribution.count(1000,i/50.0,false)<=4,"no roll above the cap");
        });
        with(AffixConfig.LEVELS_PER_AFFIX,10,()->helper.assertTrue(AffixDistribution.maximum(100)==12,"one per 10 levels: "+AffixDistribution.maximum(100)));
        with(AffixConfig.BOSS_MIN_AFFIXES,8,()->helper.assertTrue(AffixDistribution.count(0,0,true)==8,"a boss rolls at least 8"));
        helper.assertTrue(AffixDistribution.count(0,0,true)==5,"5 by default");
        helper.succeed();
    }

    @GameTest(template="empty") public static void bossAndMoonSwitches(GameTestHelper helper) {
        var level=helper.getLevel();
        Supplier<Boolean> witherEligible=()->{
            var wither=helper.spawn(EntityType.WITHER,1,2,1);
            boolean rolled;
            wither.getPersistentData().remove(local.primordial.affix.AffixState.KEY);
            AffixEvents.roll(wither,level);rolled=local.primordial.affix.AffixState.get(wither)!=null;
            wither.discard();return rolled;
        };
        helper.assertTrue(witherEligible.get(),"a boss rolls affixes by default");
        with(AffixConfig.BOSS_AFFIXES,false,()->helper.assertTrue(!witherEligible.get(),"bossAffixes=false: none"));
        with(AffixConfig.FULL_MOON_AFFIX,false,()->helper.assertTrue(local.primordial.effect.MoonTide.extraAffixes(level)==0,"no extra affix whatever the moon"));
        with(AffixConfig.MOON_STRENGTH,false,()->helper.assertTrue(local.primordial.effect.MoonTide.health(level)==0&&local.primordial.effect.MoonTide.attack(level)==0,"no moon strength"));
        helper.succeed();
    }

    @GameTest(template="empty") public static void unguardedWearerDies(GameTestHelper helper) {
        var wearer=helper.makeMockSurvivalPlayer();TestSlots.wearAscensionCharm(wearer);
        wearer.kill();
        helper.assertTrue(wearer.isAlive(),"the charm holds against a kill");
        Protection.unguard(wearer.getUUID(),true);
        try{
            helper.assertTrue(!Protection.active(wearer),"unguarded by an operator's /kill");
            var plain=helper.makeMockSurvivalPlayer();plain.kill();
            helper.assertTrue(!plain.isAlive(),"a plain player dies to a kill: "+plain.getHealth());
            wearer.kill();
            helper.assertTrue(!wearer.isAlive(),"and then it dies: health "+wearer.getHealth()+" removed "+wearer.getRemovalReason());
            var drops=new java.util.ArrayList<net.minecraft.world.entity.item.ItemEntity>();
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(new net.minecraftforge.event.entity.living.LivingDropsEvent(wearer,wearer.damageSources().genericKill(),drops,0,false));
            helper.assertTrue(drops.stream().noneMatch(item->item.getItem().is(local.primordial.Primordial.CHARM.get())),"the charm is not dropped");
        }finally{Protection.unguard(wearer.getUUID(),false);}
        helper.assertTrue(Protection.active(wearer),"still wearing it, guarded again once it respawns");
        helper.succeed();
    }
}
