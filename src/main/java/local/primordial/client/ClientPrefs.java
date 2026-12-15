package local.primordial.client;

import local.primordial.Primordial;
import local.primordial.affix.AffixClientConfig;
import local.primordial.network.MenuDropNetwork;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Tells the server this player's own damage feedback choices (primordial-client.toml): the server sends the particles
 * and sounds, so it has to know whom to leave out. Sent on joining and whenever the settings screen closes.
 */
@Mod.EventBusSubscriber(modid=Primordial.ID,value=Dist.CLIENT)
public final class ClientPrefs {
    private ClientPrefs() {}
    @SubscribeEvent public static void joined(ClientPlayerNetworkEvent.LoggingIn event) {send();}
    public static void send() {
        if(Minecraft.getInstance().getConnection()==null)return;
        MenuDropNetwork.CHANNEL.sendToServer(new MenuDropNetwork.FeedbackPrefs(AffixClientConfig.damageParticles(),AffixClientConfig.damageSounds()));
    }
}
