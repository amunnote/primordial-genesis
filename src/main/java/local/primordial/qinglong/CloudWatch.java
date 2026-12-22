package local.primordial.qinglong;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import local.primordial.Primordial;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Tells each player of the seas of clouds near them, and lets those who fall into one drift down. */
@Mod.EventBusSubscriber(modid=Primordial.ID)
public final class CloudWatch {
    /** past the farthest a client draws */
    private static final double SIGHT=600;
    private static final Map<UUID,List<CloudCover>> TOLD=new ConcurrentHashMap<>();
    private static final java.util.Set<UUID> DRIFTING=ConcurrentHashMap.newKeySet();
    private CloudWatch() {}

    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent event) {
        if(event.phase!=TickEvent.Phase.END||!(event.player instanceof ServerPlayer player))return;
        boolean here=player.level().dimension()==Level.OVERWORLD;
        if(player.tickCount%40==1){
            var now=here?local.primordial.land.LandGrounds.clouds(player.getX(),player.getZ(),SIGHT).stream().map(CloudCover::of).toList():List.<CloudCover>of();
            if(!now.equals(TOLD.getOrDefault(player.getUUID(),List.of()))){TOLD.put(player.getUUID(),now);local.primordial.network.MenuDropNetwork.syncClouds(player,now);}
        }
        // whom the clouds have caught drifts until something is underfoot
        if(DRIFTING.contains(player.getUUID())){
            if(!here||player.onGround()||player.isInWater()||player.onClimbable()||player.getAbilities().flying||player.isFallFlying()||!player.isAlive()){DRIFTING.remove(player.getUUID());player.resetFallDistance();}
            else{
                player.resetFallDistance();
                if(player.tickCount%10==0)player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING,30,0,true,false,true));
            }
        }else if(here&&player.fallDistance>6&&!player.isSpectator()&&!player.getAbilities().flying&&!player.isFallFlying()&&!player.hasEffect(MobEffects.SLOW_FALLING)&&WorldConfig.get(WorldConfig.CLOUD_FALL))
            for(var land:local.primordial.land.LandGrounds.clouds(player.getX(),player.getZ(),0))if(catches(land,player.getX(),player.getY(),player.getZ())){
                DRIFTING.add(player.getUUID());player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING,30,0,true,false,true));player.resetFallDistance();break;
            }
    }
    /** whether a faller at this place is in the clouds; a fast one crosses four blocks a tick */
    public static boolean catches(CloudPeaks land,double x,double y,double z) {
        return y<land.clouds()+8&&y>land.clouds()-10&&CloudCover.of(land).cover(x,z)>0.3;
    }
    // a client forgets the clouds when it leaves; it keeps them through death and travel, where they are told again if changed
    @SubscribeEvent public static void joined(PlayerEvent.PlayerLoggedInEvent event) {TOLD.remove(event.getEntity().getUUID());}
    @SubscribeEvent public static void left(PlayerEvent.PlayerLoggedOutEvent event) {TOLD.remove(event.getEntity().getUUID());DRIFTING.remove(event.getEntity().getUUID());}
}
