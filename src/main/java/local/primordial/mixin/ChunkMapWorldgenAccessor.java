package local.primordial.mixin;

import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ChunkMap.class)
public interface ChunkMapWorldgenAccessor {
    @Accessor("randomState") RandomState primordial$randomState();
    @Accessor("level") ServerLevel primordial$level();
    @Accessor("generator") ChunkGenerator primordial$generator();
}
