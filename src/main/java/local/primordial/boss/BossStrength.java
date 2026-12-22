package local.primordial.boss;

import java.util.UUID;
import local.primordial.Primordial;
import local.primordial.affix.AffixCombat;
import local.primordial.affix.AffixDamage;
import local.primordial.affix.StrengthConfig;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** [ownBosses] in primordial-common.toml: the health and damage of this mod's bosses and of what they call up. */
@Mod.EventBusSubscriber(modid=Primordial.ID)
public final class BossStrength {
    private static final UUID HEALTH=UUID.fromString("b0550001-5c3e-4d7a-9a61-2f0e7c8d1a01");
    private BossStrength() {}

    private static ForgeConfigSpec.DoubleValue option(Entity entity,ForgeConfigSpec.DoubleValue sins,ForgeConfigSpec.DoubleValue guardians,
                                                      ForgeConfigSpec.DoubleValue primordial,ForgeConfigSpec.DoubleValue sage) {
        if(entity instanceof PrimordialLord||entity instanceof SinPillar)return primordial;
        if(entity instanceof FirstSage)return sage;
        if(entity instanceof SinBoss boss)return boss.sin()!=null?sins:guardians;
        return entity instanceof SinEntity?sins:null;   // Envy's shades
    }
    public static double health(Entity entity) {
        var option=option(entity,StrengthConfig.SIN_HEALTH,StrengthConfig.GUARDIAN_HEALTH,StrengthConfig.PRIMORDIAL_HEALTH,StrengthConfig.SAGE_HEALTH);
        return option==null?1:StrengthConfig.get(option);
    }
    public static double damage(Entity entity) {
        var option=option(entity,StrengthConfig.SIN_DAMAGE,StrengthConfig.GUARDIAN_DAMAGE,StrengthConfig.PRIMORDIAL_DAMAGE,StrengthConfig.SAGE_DAMAGE);
        return option==null?1:StrengthConfig.get(option);
    }

    /** gives a boss the max health configured, keeping its share of health (the modifier is saved, so a reload keeps it too) */
    public static void apply(LivingEntity boss) {
        var instance=boss.getAttribute(Attributes.MAX_HEALTH);
        if(instance==null||!(boss instanceof SinEntity))return;
        double wanted=health(boss)-1;
        var existing=instance.getModifier(HEALTH);
        if(existing==null?wanted==0:Math.abs(existing.getAmount()-wanted)<1e-9)return;
        float share=boss.getMaxHealth()>0?boss.getHealth()/boss.getMaxHealth():1;
        if(existing!=null)instance.removeModifier(HEALTH);
        if(wanted!=0)instance.addPermanentModifier(new AttributeModifier(HEALTH,"primordial.boss_strength",wanted,AttributeModifier.Operation.MULTIPLY_TOTAL));
        if(boss.isAlive())boss.setHealth(Math.max(1,boss.getMaxHealth()*share));
    }
    @SubscribeEvent(priority=EventPriority.LOW) public static void join(EntityJoinLevelEvent event) {
        if(!event.getLevel().isClientSide&&event.getEntity() instanceof LivingEntity living&&living instanceof SinEntity)apply(living);
    }
    /** the config was edited while the server runs */
    public static void refresh(net.minecraft.server.MinecraftServer server) {
        for(var level:server.getAllLevels())for(var entity:level.getAllEntities())if(entity instanceof LivingEntity living&&living instanceof SinEntity)apply(living);
    }
    /**
     * Its hits and spells. What is dealt as a secondary hit stays as it is: a share of the victim's max health (the
     * Genesis, the Final Transmutation) and harm thrown back at whoever dealt it.
     */
    @SubscribeEvent(priority=EventPriority.HIGH) public static void hurt(LivingHurtEvent event) {
        var source=event.getSource();
        if(event.getEntity().level().isClientSide||!(source.getEntity() instanceof SinEntity)||AffixCombat.secondary()||!AffixDamage.scalable(source))return;
        double times=damage(source.getEntity());
        if(times!=1)event.setAmount((float)(event.getAmount()*times));
    }
}
