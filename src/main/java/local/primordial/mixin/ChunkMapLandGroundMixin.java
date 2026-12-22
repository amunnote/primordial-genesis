package local.primordial.mixin;

import net.minecraft.server.level.ChunkMap;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** As the overworld is made and before any chunk of it: the four guardians' ground goes into its noise (see LandGrounds). */
@Mixin(ChunkMap.class)
public abstract class ChunkMapLandGroundMixin {
    @Inject(method="<init>",at=@At("RETURN"))
    private void primordial$landGround(CallbackInfo info) {
        var self=(ChunkMapWorldgenAccessor)this;var level=self.primordial$level();var generator=self.primordial$generator();
        if(level.dimension()!=Level.OVERWORLD||!local.primordial.qinglong.GuardianAnchors.overworld(generator))return;
        var state=self.primordial$randomState();
        ((RandomStateRouterAccessor)(Object)state).primordial$setRouter(local.primordial.land.LandGrounds.lay(generator,state,level));
    }
}
