package local.primordial.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LevelRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Among the cloud peaks the game's own clouds stay away: they would hang through the pillars above the sea of clouds. */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererCloudSeaMixin {
    @Inject(method="renderClouds",at=@At("HEAD"),cancellable=true)
    private void primordial$cloudSea(PoseStack pose,Matrix4f projection,float partial,double x,double y,double z,CallbackInfo info) {
        if(local.primordial.client.CloudSeaClient.over(x,z))info.cancel();
    }
}
