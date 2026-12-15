package local.primordial.sage;

import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import local.primordial.Primordial;
import local.primordial.affix.AffixDamage;
import local.primordial.affix.AffixEvents;
import local.primordial.affix.AffixState;
import local.primordial.affix.BossAffix;
import local.primordial.alchemy.AlchemyKnowledge;
import local.primordial.item.SinAbsolutionItem;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import top.theillusivec4.curios.api.CuriosApi;

/**
 * The seven absolutions (赦罪饰品): alchemical accessories, one a sin, each made from that sin's sigil and material. Each
 * lifts one curse of the Sage's Gift and adds a power:
 * <ul>
 * <li>Gluttony (curse 1): still no hunger, but health comes back as on a full stomach; each different food eaten while
 * it is worn quickens that by 1% (to +100%), and each one after that gives 2 max health.</li>
 * <li>Greed (curse 2): beneficial effects are not halved, and come one level higher.</li>
 * <li>Pride (curse 3): max health is not held to the level; the wearer's damage passes armor and resistances like true
 * damage; affixes of non-boss mobs with less health than the wearer do nothing to it.</li>
 * <li>Lust (curse 4): attackers no longer heal; a hit that leaves a non-boss creature at 12% health or less has a 25%
 * chance to kill it.</li>
 * <li>Envy (curse 5): equipment armor counts again; a foe's armor above the wearer's own is ignored.</li>
 * <li>Wrath (curse 6): ordinary weapons are not halved; up to +50% damage as the wearer's health falls.</li>
 * <li>Sloth (curse 7): nothing but a boss attacks the wearer unprovoked; monsters near it move and attack 20% slower.</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid=Primordial.ID)
public final class SinAbsolutions {
    public static final Map<BossAffix,RegistryObject<Item>> ITEMS=new EnumMap<>(BossAffix.class);
    public static final Map<BossAffix,ResourceLocation> RECIPES=new EnumMap<>(BossAffix.class);
    /** Gluttony: one point of health every this many ticks, as natural regeneration on a full stomach */
    public static final int REGEN_TICKS=80;
    public static final int FOODS_FOR_SPEED=100,HEALTH_PER_FOOD=2;
    /** Lust */
    public static final double EXECUTE_CHANCE=0.25,EXECUTE_HEALTH=0.12;
    /** Sloth: how far its drowsiness reaches, how much it slows, how long a struck mob may strike back */
    public static final double SLOTH_RADIUS=8,SLOTH_SLOW=0.2;
    public static final int PROVOKED_TICKS=600;
    /** Wrath: the most its fury adds, at no health left */
    public static final double WRATH_MAX=0.5;
    private static final String FOODS="primordial:gluttony_foods",REGEN="primordial:gluttony_regen",STACK_FOODS="Foods";
    private static final String PROVOKER="primordial:sloth_provoker",PROVOKED_UNTIL="primordial:sloth_provoked_until";
    private static final UUID GLUTTONY_HEALTH=UUID.fromString("7b82d337-6b84-477a-9136-095aae17c111");
    private static final UUID SLOTH_SPEED=UUID.fromString("7b82d337-6b84-477a-9136-095aae17c112");
    /** the mobs Sloth has slowed, and the game time until which each stays so (server thread only) */
    private static final Map<Mob,Long> DROWSY=new WeakHashMap<>();
    private SinAbsolutions() {}

    public static String id(BossAffix sin) {return sin.id()+"_absolution";}
    public static void register(DeferredRegister<Item> items) {
        for(var sin:BossAffix.values()){
            ITEMS.put(sin,items.register(id(sin),()->new SinAbsolutionItem(sin)));
            RECIPES.put(sin,AlchemyKnowledge.registerEpiphanyOnly(new ResourceLocation(Primordial.ID,id(sin))));
        }
    }
    public static boolean recipe(ResourceLocation id) {return RECIPES.containsValue(id);}
    /** which of the Sage's Gift's seven curses this sin's absolution lifts */
    public static int curse(BossAffix sin) {
        return switch(sin){case GLUTTONY->1;case GREED->2;case PRIDE->3;case LUST->4;case ENVY->5;case WRATH->6;case SLOTH->7;};
    }
    public static BossAffix lifting(int curse) {
        for(var sin:BossAffix.values())if(curse(sin)==curse)return sin;
        return null;
    }
    public static boolean wears(Entity entity,BossAffix sin) {
        if(!(entity instanceof Player player))return false;
        return CuriosApi.getCuriosInventory(player).map(inventory->{
            for(var found:inventory.findCurios(stack->stack.getItem() instanceof SinAbsolutionItem item&&item.sin()==sin))
                if(!found.slotContext().cosmetic())return true;
            return false;
        }).orElse(false);
    }
    /** on the client: the absolution the reader wears that lifts this curse of the Sage Gift, or null */
    public static Item clientAbsolver(int curse) {
        var sin=lifting(curse);
        if(sin==null||!net.minecraftforge.fml.loading.FMLEnvironment.dist.isClient()||!wears(Reader.player(),sin))return null;
        return ITEMS.get(sin).get();
    }
    private static final class Reader {
        static Player player() {return net.minecraft.client.Minecraft.getInstance().player;}
    }
    /** a boss: one by tag or boss bar, a Sin Lord or its kin, or a mob raised to a boss by a sin affix */
    public static boolean boss(Entity entity) {
        if(AffixEvents.isBoss(entity)||entity instanceof local.primordial.boss.SinEntity)return true;
        var state=entity instanceof Mob mob?AffixState.get(mob):null;
        return state!=null&&state.originalBoss!=null;
    }
    /** a sage who fells a boss that drops a sigil learns that sin's absolution */
    public static void sigilDropped(Player killer,BossAffix sin) {AlchemyKnowledge.epiphany(killer,RECIPES.get(sin));}

    // ------------------------------------------------------------------ Gluttony
    private static ListTag eaten(Player player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getList(FOODS,Tag.TAG_STRING);
    }
    /** how many different foods this player has eaten with Gluttony's absolution on */
    public static int foods(Player player) {return eaten(player).size();}
    /** the count as last written on the accessory itself, for its tooltip */
    public static int foods(ItemStack stack) {return stack.hasTag()?stack.getTag().getInt(STACK_FOODS):0;}
    /** records a food; returns whether it was a new one */
    public static boolean taste(Player player,Item food) {
        var key=ForgeRegistries.ITEMS.getKey(food);if(key==null)return false;
        var list=eaten(player);var name=StringTag.valueOf(key.toString());
        if(list.contains(name))return false;
        list.add(name);
        CompoundTag persisted=player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        persisted.put(FOODS,list);player.getPersistentData().put(Player.PERSISTED_NBT_TAG,persisted);
        return true;
    }
    /** how much faster health comes back: 1% a food, to double */
    public static double regenBonus(int foods) {return Math.min(FOODS_FOR_SPEED,Math.max(0,foods))/100.0;}
    public static int bonusHealth(int foods) {return Math.max(0,foods-FOODS_FOR_SPEED)*HEALTH_PER_FOOD;}
    @SubscribeEvent public static void ate(LivingEntityUseItemEvent.Finish event) {
        if(!(event.getEntity() instanceof Player player)||player.level().isClientSide||!event.getItem().isEdible()||!wears(player,BossAffix.GLUTTONY))return;
        var name=event.getItem().getHoverName();
        if(!taste(player,event.getItem().getItem()))return;
        int count=foods(player);boolean speed=count<=FOODS_FOR_SPEED;
        player.displayClientMessage(Component.translatable(speed?"message.primordial.absolution.taste":"message.primordial.absolution.feast",
            name,count,speed?count:bonusHealth(count)).withStyle(s->s.withColor(BossAffix.GLUTTONY.color())),true);
    }
    /** each tick, before the Sage's Gift settles its own curses (it runs last) */
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent event) {
        var player=event.player;
        if(event.phase!=TickEvent.Phase.END||player.level().isClientSide)return;
        boolean second=player.tickCount%20==0;
        var health=player.getAttribute(Attributes.MAX_HEALTH);
        var extra=health.getModifier(GLUTTONY_HEALTH);
        if(extra!=null||second){
            boolean gluttony=wears(player,BossAffix.GLUTTONY);
            double wanted=gluttony?bonusHealth(foods(player)):0;
            if(extra!=null&&extra.getAmount()!=wanted){health.removeModifier(GLUTTONY_HEALTH);extra=null;}
            if(extra==null&&wanted>0)health.addTransientModifier(new AttributeModifier(GLUTTONY_HEALTH,"gluttony_absolution",wanted,AttributeModifier.Operation.ADDITION));
            if(gluttony&&second)mirrorFoods(player);
        }
        regenerate(player);
        if(second&&player.isAlive()&&!player.isSpectator()&&wears(player,BossAffix.SLOTH))drowse(player);
    }
    private static void mirrorFoods(Player player) {
        int count=foods(player);
        CuriosApi.getCuriosInventory(player).ifPresent(inventory->{
            for(var found:inventory.findCurios(stack->stack.getItem() instanceof SinAbsolutionItem item&&item.sin()==BossAffix.GLUTTONY))
                if(foods(found.stack())!=count)found.stack().getOrCreateTag().putInt(STACK_FOODS,count);
        });
    }
    /** under the hunger curse nothing feeds natural regeneration: Gluttony gives it back, at a full stomach's pace */
    private static void regenerate(Player player) {
        var data=player.getPersistentData();
        if(!SageHeart.active(player)||!player.isAlive()||player.getHealth()>=player.getMaxHealth()
            ||!player.level().getGameRules().getBoolean(GameRules.RULE_NATURAL_REGENERATION)||!wears(player,BossAffix.GLUTTONY)){
            if(data.contains(REGEN))data.remove(REGEN);
            return;
        }
        double progress=data.getDouble(REGEN)+(1+regenBonus(foods(player)))/REGEN_TICKS;
        if(progress>=1){progress-=1;player.heal(1);}
        data.putDouble(REGEN,progress);
    }

    // ------------------------------------------------------------------ Pride
    /** the wearer's damage is as true damage: armor, resistances and protections do not lessen it (caps still hold) */
    public static boolean prideTrue(DamageSource source) {
        return source.getEntity() instanceof Player player&&AffixDamage.mitigable(source)
            &&!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)&&wears(player,BossAffix.PRIDE);
    }
    /** a non-boss mob with less health than Pride's wearer: its affixes do nothing to the wearer */
    public static boolean prideWard(Entity entity,AffixState state) {
        return state!=null&&state.mob!=null&&entity instanceof Player player&&state.mob.getHealth()<player.getHealth()&&!boss(state.mob)&&wears(player,BossAffix.PRIDE);
    }

    // ------------------------------------------------------------------ Envy
    /** against Envy's wearer a foe's armor counts only up to the wearer's own */
    public static double envyArmor(LivingEntity victim,Entity attacker,double armor) {
        if(!(attacker instanceof Player player)||victim==attacker)return armor;
        double own=player.getArmorValue();
        return armor>own&&wears(player,BossAffix.ENVY)?own:armor;
    }

    // ------------------------------------------------------------------ Wrath, Lust
    public static double wrathBonus(Player player) {
        float max=player.getMaxHealth();
        return max<=0?0:WRATH_MAX*Math.max(0,Math.min(1,1-player.getHealth()/max));
    }
    @SubscribeEvent public static void hurt(LivingHurtEvent event) {
        if(event.getEntity().level().isClientSide||!(event.getSource().getEntity() instanceof Player player)||player==event.getEntity())return;
        if(AffixDamage.scalable(event.getSource())&&wears(player,BossAffix.WRATH))event.setAmount((float)(event.getAmount()*(1+wrathBonus(player))));
    }
    /** for tests: the next roll of Lust's execution (null: by chance) */
    public static Boolean forcedExecution;
    @SubscribeEvent(priority=EventPriority.LOW) public static void damage(LivingDamageEvent event) {
        var victim=event.getEntity();
        if(victim.level().isClientSide||!(event.getSource().getEntity() instanceof Player player)||victim instanceof Player||event.getAmount()<=0)return;
        float left=victim.getHealth()-event.getAmount();
        if(left<=0||left>victim.getMaxHealth()*EXECUTE_HEALTH||boss(victim)||!wears(player,BossAffix.LUST))return;
        if(forcedExecution!=null?!forcedExecution:player.getRandom().nextDouble()>=EXECUTE_CHANCE)return;
        event.setAmount(Math.max(event.getAmount(),victim.getHealth()+victim.getAbsorptionAmount()+1));
        if(victim.level() instanceof ServerLevel level){
            level.sendParticles(ParticleTypes.HEART,victim.getX(),victim.getY()+victim.getBbHeight()*0.7,victim.getZ(),6,victim.getBbWidth()*0.4,0.3,victim.getBbWidth()*0.4,0.02);
            level.playSound(null,victim.getX(),victim.getY(),victim.getZ(),SoundEvents.AMETHYST_BLOCK_BREAK,SoundSource.PLAYERS,0.8F,0.6F);
        }
    }

    // ------------------------------------------------------------------ Sloth
    /** this mob was struck by this player a little while ago, and may strike back */
    public static boolean provoked(Mob mob,Player player) {
        var data=mob.getPersistentData();
        return data.hasUUID(PROVOKER)&&data.getUUID(PROVOKER).equals(player.getUUID())&&mob.level().getGameTime()<data.getLong(PROVOKED_UNTIL);
    }
    /** nothing but a boss, or what it struck first, sets upon Sloth's wearer */
    public static boolean slothSpares(Mob mob,Entity target) {
        return target instanceof Player player&&!boss(mob)&&!provoked(mob,player)&&wears(player,BossAffix.SLOTH);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void provoke(LivingAttackEvent event) {
        if(event.getEntity() instanceof Mob mob&&!mob.level().isClientSide&&event.getSource().getEntity() instanceof Player player){
            mob.getPersistentData().putUUID(PROVOKER,player.getUUID());
            mob.getPersistentData().putLong(PROVOKED_UNTIL,mob.level().getGameTime()+PROVOKED_TICKS);
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void target(LivingChangeTargetEvent event) {
        if(event.getEntity() instanceof Mob mob&&!mob.level().isClientSide&&event.getNewTarget()!=null&&slothSpares(mob,event.getNewTarget()))event.setCanceled(true);
    }
    /** once a second: monsters near the wearer grow drowsy, and those already after it without cause let it be */
    private static void drowse(Player player) {
        long until=player.level().getGameTime()+30;
        for(var mob:player.level().getEntitiesOfClass(Mob.class,player.getBoundingBox().inflate(SLOTH_RADIUS*2))){
            if(!mob.isAlive()||boss(mob))continue;
            if(mob.getTarget()==player&&!provoked(mob,player)){mob.setTarget(null);mob.getBrain().eraseMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.ATTACK_TARGET);}
            if(!(mob instanceof Enemy)||mob.distanceToSqr(player)>SLOTH_RADIUS*SLOTH_RADIUS)continue;
            DROWSY.put(mob,until);
            var speed=mob.getAttribute(Attributes.MOVEMENT_SPEED);
            if(speed!=null&&speed.getModifier(SLOTH_SPEED)==null)
                speed.addTransientModifier(new AttributeModifier(SLOTH_SPEED,"sloth_absolution",-SLOTH_SLOW,AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
    }
    public static boolean drowsy(Mob mob) {
        if(mob.level().isClientSide)return false;
        Long until=DROWSY.get(mob);
        return until!=null&&mob.level().getGameTime()<until;
    }
    /** a drowsy mob waits a quarter longer between its attacks (20% slower): scales a cooldown that was just reset */
    public static int drowsyInterval(Mob mob,int before,int after) {
        return after>before&&after>1&&drowsy(mob)?(int)Math.ceil(after/(1-SLOTH_SLOW)):after;
    }
    @SubscribeEvent public static void wake(TickEvent.ServerTickEvent event) {
        if(event.phase!=TickEvent.Phase.END||DROWSY.isEmpty()||event.getServer().getTickCount()%20!=0)return;
        DROWSY.entrySet().removeIf(entry->{
            var mob=entry.getKey();
            if(mob.isAlive()&&mob.level().getGameTime()<entry.getValue())return false;
            var speed=mob.getAttribute(Attributes.MOVEMENT_SPEED);
            if(speed!=null)speed.removeModifier(SLOTH_SPEED);
            return true;
        });
    }
}
