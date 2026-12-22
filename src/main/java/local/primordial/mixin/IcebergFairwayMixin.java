package local.primordial.mixin;

import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.IcebergFeature;
import net.minecraft.world.level.levelgen.feature.configurations.BlockStateConfiguration;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** No iceberg grows in the great isle's sea cave or on the water before it: a boat has to pass. */
@Mixin(IcebergFeature.class)
public abstract class IcebergFairwayMixin {
    @Inject(method="place",at=@At("HEAD"),cancellable=true)
    private void primordial$fairway(FeaturePlaceContext<BlockStateConfiguration> context,CallbackInfoReturnable<Boolean> info) {
        if(!local.primordial.qinglong.GuardianAnchors.overworld(context.chunkGenerator()))return;
        var at=context.origin();var isles=local.primordial.land.LandGrounds.here(local.primordial.xuanwu.TideIsles.class,at);
        if(isles!=null&&isles.fairway(at.getX(),at.getZ()))info.setReturnValue(false);
    }
}
