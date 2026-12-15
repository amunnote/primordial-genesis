package local.primordial.effect;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import local.primordial.Primordial;
import local.primordial.affix.AffixConfig;
import local.primordial.network.MenuDropNetwork;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.event.CommandEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

/**
 * killCommandBypass (primordial-common.toml): an operator's /kill gets through the Ascension Charm. The wearers it names
 * are left unguarded ({@link Protection#active} is false for them) from the command until they respawn, so their death
 * runs as anyone's; clients are told too, as their own guards would otherwise hold the dying player in place. A target
 * still alive a couple of seconds later (another mod stopped the kill) is guarded again.
 */
@Mod.EventBusSubscriber(modid=Primordial.ID)
public final class KillCommandBypass {
    /** each unguarded player, and the game time it was unguarded */
    private static final Map<UUID,Long> SINCE=new ConcurrentHashMap<>();
    private static final int GRACE=40;
    private KillCommandBypass() {}

    @SubscribeEvent(priority=EventPriority.LOWEST) public static void command(CommandEvent event) {
        if(event.isCanceled()||!AffixConfig.killCommandBypass())return;
        var parse=event.getParseResults();var nodes=parse.getContext().getNodes();
        if(nodes.isEmpty()||!"kill".equals(nodes.get(0).getNode().getName())||!parse.getExceptions().isEmpty()||parse.getReader().canRead())return;
        var source=parse.getContext().getSource();
        if(!source.hasPermission(2))return;
        Collection<? extends Entity> targets;
        try{
            targets=nodes.size()>1?EntityArgument.getEntities(parse.getContext().build(parse.getReader().getString()),"targets"):List.of(source.getEntityOrException());
        }catch(CommandSyntaxException noTargets){return;}
        for(var target:targets)if(target instanceof ServerPlayer player&&Protection.active(player))unguard(player);
    }
    public static void unguard(ServerPlayer player) {
        SINCE.put(player.getUUID(),player.level().getGameTime());
        set(player.getUUID(),true);
    }
    private static void guard(UUID id) {
        if(SINCE.remove(id)!=null)set(id,false);
    }
    private static void set(UUID id,boolean unguarded) {
        Protection.unguard(id,unguarded);
        MenuDropNetwork.CHANNEL.send(PacketDistributor.ALL.noArg(),new MenuDropNetwork.Unguarded(id,unguarded));
    }

    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent event) {
        if(event.phase!=TickEvent.Phase.END||!(event.player instanceof ServerPlayer player))return;
        var since=SINCE.get(player.getUUID());
        if(since!=null&&player.isAlive()&&player.level().getGameTime()-since>GRACE)guard(player.getUUID());
    }
    @SubscribeEvent public static void respawned(PlayerEvent.PlayerRespawnEvent event) {guard(event.getEntity().getUUID());}
    @SubscribeEvent public static void left(PlayerEvent.PlayerLoggedOutEvent event) {guard(event.getEntity().getUUID());}
}
