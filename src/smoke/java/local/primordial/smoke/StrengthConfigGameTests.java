package local.primordial.smoke;

import java.nio.file.Files;
import java.util.EnumSet;
import java.util.regex.Pattern;
import local.primordial.affix.AffixCombat;
import local.primordial.affix.AffixScaling;
import local.primordial.affix.AffixState;
import local.primordial.affix.MobAffix;
import local.primordial.affix.StrengthConfig;
import local.primordial.boss.BossStrength;
import local.primordial.boss.SinBosses;
import local.primordial.sage.SageText;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** [affixStrength] and [ownBosses]: the defaults are the mod as designed, and each option does what it says. */
@GameTestHolder("primordial")
@PrefixGameTestTemplate(false)
public final class StrengthConfigGameTests {
    /** as in ConfigOptionGameTests: only the value kept in memory is changed */
    private static <T> void with(ForgeConfigSpec.ConfigValue<T> option,T value,Runnable check) {
        try{
            var cached=ForgeConfigSpec.ConfigValue.class.getDeclaredField("cachedValue");cached.setAccessible(true);
            option.get();cached.set(option,value);
        }catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
        try{check.run();}finally{option.clearCache();}
    }
    private static boolean close(double a,double b) {return Math.abs(a-b)<0.001;}

    /** every formula as it was written before the options, at levels that reach each cap */
    @GameTest(template="empty") public static void defaultsAreTheDesign(GameTestHelper helper) {
        for(int level:new int[]{-5,0,1,7,10,15,29,30,31,49,50,51,99,100,101,500,Integer.MAX_VALUE}){
            long l=Math.max(0L,level);int tenth=(int)((l+9)/10);
            int[] was={(int)Math.min(30,l),(int)Math.min(100,l*2),(int)Math.min(50,l),(int)Math.min(100,l),Math.min(10,tenth),Math.min(3,tenth),
                (int)Math.min(30,10+5*(l/10)),(int)Math.min(3,1+l/10)};
            helper.assertTrue(AffixScaling.spaceChance(level)==was[0]&&AffixScaling.sealChance(level)==was[0]&&AffixScaling.shatterChance(level)==was[0]
                &&AffixScaling.resistancePercent(level)==was[0],"L%, at most 30, at "+level);
            helper.assertTrue(AffixScaling.curseChance(level)==was[1]&&AffixScaling.summonChance(level)==was[1]&&AffixScaling.revivalHealthPercent(level)==was[1],"2L%, at most 100, at "+level);
            helper.assertTrue(AffixScaling.reflectPercent(level)==was[2]&&AffixScaling.armorPiercePercent(level)==was[3],"reflection and pierce at "+level);
            helper.assertTrue(AffixScaling.regenerationPercent(level)==was[4]&&AffixScaling.strengthTier(level)==was[5]&&AffixScaling.resistanceTier(level)==was[5],"the steps of ten at "+level);
            helper.assertTrue(AffixScaling.healingPercent(level)==was[6]&&AffixScaling.slownessTier(level)==was[7],"healing and slowness at "+level);
        }
        var zombie=new Zombie(helper.getLevel());double attack=zombie.getAttributeValue(Attributes.ATTACK_DAMAGE),health=zombie.getAttributeValue(Attributes.MAX_HEALTH),armor=zombie.getAttributeValue(Attributes.ARMOR);
        AffixState.assign(zombie,40,EnumSet.of(MobAffix.SPACE,MobAffix.SEAL),null);
        helper.assertTrue(close(zombie.getAttributeValue(Attributes.ATTACK_DAMAGE),(attack+6)*1.2)&&close(zombie.getMaxHealth(),(health+10)*1.2)&&close(zombie.getAttributeValue(Attributes.ARMOR),(armor+4)*1.2),
            "two affixes: +6 attack, +10 health, +4 armor and 20% more");
        helper.succeed();
    }

    @GameTest(template="empty") public static void affixNumbersFollow(GameTestHelper helper) {
        with(StrengthConfig.SEAL_PER_LEVEL,0.5,()->helper.assertTrue(AffixScaling.sealChance(41)==20,"half a percent a level: "+AffixScaling.sealChance(41)));
        with(StrengthConfig.RESISTANCES_CAP,75,()->helper.assertTrue(AffixScaling.resistancePercent(200)==75,"a higher cap: "+AffixScaling.resistancePercent(200)));
        with(StrengthConfig.SPACE_CAP,0,()->helper.assertTrue(AffixScaling.spaceChance(100)==0,"a cap of 0 turns it off"));
        with(StrengthConfig.HEALTH_PER_AFFIX,0D,()->with(StrengthConfig.PERCENT_PER_AFFIX,0.5,()->{
            var zombie=new Zombie(helper.getLevel());double health=zombie.getAttributeValue(Attributes.MAX_HEALTH);
            AffixState.assign(zombie,40,EnumSet.of(MobAffix.SPACE,MobAffix.SEAL),null);
            helper.assertTrue(close(zombie.getMaxHealth(),health*2),"no flat health, +50% each: "+zombie.getMaxHealth());
        }));
        // a slowness of level 0 is no effect at all (not a broken one)
        with(StrengthConfig.SLOWNESS_TIER_CAP,0,()->{
            var bearer=helper.spawn(EntityType.ZOMBIE,1,2,1);var state=AffixState.assign(bearer,40,EnumSet.of(MobAffix.SLOWNESS),null);
            var pig=helper.spawn(EntityType.PIG,2,2,1);
            AffixCombat.landed(null,state,bearer,pig.damageSources().mobAttack(pig),1);
            helper.assertTrue(pig.getActiveEffects().isEmpty(),"no slowness");
            bearer.discard();pig.discard();
        });
        helper.succeed();
    }

    @GameTest(template="empty") public static void bossHealthFollows(GameTestHelper helper) {
        with(StrengthConfig.SIN_HEALTH,2.0,()->with(StrengthConfig.GUARDIAN_HEALTH,0.5,()->with(StrengthConfig.SAGE_HEALTH,3.0,()->{
            var pride=helper.spawn(SinBosses.PRIDE.get(),1,3,1);var tiger=helper.spawn(SinBosses.BAIHU.get(),3,2,3);
            var sage=helper.spawn(SinBosses.FIRST_SAGE.get(),3,2,1);var lord=helper.spawn(SinBosses.PRIMORDIAL.get(),1,2,3);
            helper.assertTrue(close(pride.getMaxHealth(),1200)&&close(pride.getHealth(),1200),"a Sin Lord twice, and full: "+pride.getHealth()+"/"+pride.getMaxHealth());
            helper.assertTrue(close(tiger.getMaxHealth(),700)&&close(tiger.getHealth(),700),"a guardian half: "+tiger.getHealth()+"/"+tiger.getMaxHealth());
            helper.assertTrue(close(sage.getMaxHealth(),12000),"the First Sage three times: "+sage.getMaxHealth());
            helper.assertTrue(close(lord.getMaxHealth(),1500),"the Primordial Lord untouched: "+lord.getMaxHealth());
            // saved and read back, wounded: neither healed nor hurt by it
            pride.setHealth(300);
            var tag=new net.minecraft.nbt.CompoundTag();pride.saveWithoutId(tag);
            var again=SinBosses.PRIDE.get().create(helper.getLevel());again.load(tag);BossStrength.apply(again);
            helper.assertTrue(close(again.getMaxHealth(),1200)&&close(again.getHealth(),300),"after a reload: "+again.getHealth()+"/"+again.getMaxHealth());
            // the option changed while it lives: its share of health stays
            with(StrengthConfig.SIN_HEALTH,1.0,()->BossStrength.apply(again));
            helper.assertTrue(close(again.getMaxHealth(),600)&&close(again.getHealth(),150),"back to 1, a quarter left: "+again.getHealth()+"/"+again.getMaxHealth());
            for(var boss:new LivingEntity[]{pride,tiger,sage,lord})boss.discard();
        })));
        helper.succeed();
    }

    @GameTest(template="empty") public static void bossDamageFollows(GameTestHelper helper) {
        var tiger=helper.spawn(SinBosses.BAIHU.get(),1,2,1);var golem=helper.spawn(EntityType.IRON_GOLEM,3,2,3);
        double[] usual={blow(golem,()->golem.hurt(tiger.damageSources().indirectMagic(tiger,tiger),10))};
        helper.assertTrue(close(usual[0],10),"10 by default: "+usual[0]);
        with(StrengthConfig.GUARDIAN_DAMAGE,2.5,()->{
            double more=blow(golem,()->golem.hurt(tiger.damageSources().indirectMagic(tiger,tiger),10));
            helper.assertTrue(close(more,25),"two and a half times: "+more);
            double share=blow(golem,()->AffixCombat.secondary(()->golem.hurt(tiger.damageSources().indirectMagic(tiger,tiger),10)));
            helper.assertTrue(close(share,10),"a share of the victim's health stays as it is: "+share);
            double other=blow(golem,()->golem.hurt(golem.damageSources().magic(),10));
            helper.assertTrue(close(other,10),"no one else's harm changes: "+other);
        });
        tiger.discard();golem.discard();
        helper.succeed();
    }
    private static double blow(LivingEntity victim,Runnable hit) {
        victim.setHealth(victim.getMaxHealth());victim.invulnerableTime=0;hit.run();return victim.getMaxHealth()-victim.getHealth();
    }

    /** every $(primordial_cfg:...) in the guide names an option that exists, and reads as the design at the defaults */
    @GameTest(template="empty") public static void guideNumbersResolve(GameTestHelper helper) throws Exception {
        helper.assertTrue(SageText.option("x1400.ownBosses.guardians.health").equals("1400")&&SageText.option("lvl.affixStrength.sealPerLevel").isEmpty()
            &&SageText.option("roman.affixStrength.slownessTierCap").equals("III")&&SageText.option("pct.affixStrength.percentPerAffix").equals("10%")
            &&SageText.option("affixStrength.attackPerAffix").equals("3"),"the ways to write an option");
        with(StrengthConfig.GUARDIAN_HEALTH,1.5,()->helper.assertTrue(SageText.option("x1400.ownBosses.guardians.health").equals("2100"),"and it follows"));
        var root=net.minecraftforge.fml.ModList.get().getModFileById("primordial").getFile().findResource("assets","primordial","patchouli_books");
        var used=Pattern.compile("\\$\\(primordial_cfg:([^)]*)\\)");int found=0;
        java.util.List<java.nio.file.Path> pages;
        try(var walk=Files.walk(root)){pages=walk.filter(path->path.toString().endsWith(".json")).toList();}
        for(var page:pages){var match=used.matcher(Files.readString(page));
            while(match.find()){found++;helper.assertTrue(!SageText.option(match.group(1)).contains("?"),page.getFileName()+" names no option: "+match.group(1));}}
        helper.assertTrue(found>80,"the guide's numbers were read: "+found);
        helper.succeed();
    }
}
