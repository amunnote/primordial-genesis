package local.primordial.mixin;

import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The guardians' lands are dressed before a chunk's own features, whatever its biome: a pillar may stand over a river. */
@Mixin(ChunkGenerator.class)
public abstract class ChunkGeneratorLandGroundMixin {
    @Inject(method="applyBiomeDecoration",at=@At("HEAD"))
    private void primordial$landGround(WorldGenLevel level,ChunkAccess chunk,StructureManager structures,CallbackInfo info) {
        if(local.primordial.qinglong.GuardianAnchors.overworld((ChunkGenerator)(Object)this))local.primordial.land.LandGrounds.dress(level,chunk);
    }
}
