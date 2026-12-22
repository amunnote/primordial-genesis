package local.primordial.sage;

import local.primordial.Primordial;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.server.ServerLifecycleHooks;

/** When primordial-common.toml is edited while a server runs, every player gets the new values and the bosses about follow them. */
@Mod.EventBusSubscriber(modid=Primordial.ID,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class GiftSync {
    private GiftSync() {}
    @SubscribeEvent public static void reloaded(ModConfigEvent.Reloading event) {
        if(event.getConfig().getSpec()!=local.primordial.affix.AffixConfig.SPEC)return;
        var server=ServerLifecycleHooks.getCurrentServer();
        if(server!=null)server.execute(()->{
            server.getPlayerList().getPlayers().forEach(local.primordial.network.MenuDropNetwork::syncGift);
            local.primordial.boss.BossStrength.refresh(server);
        });
    }
}
