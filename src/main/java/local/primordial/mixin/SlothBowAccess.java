package local.primordial.mixin;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
/** Sloth absolved: reads and stretches the wait between a drowsy mob attacks (see SinAbsolutions) */
@Mixin(RangedBowAttackGoal.class)
public interface SlothBowAccess {
    @Accessor("attackTime") int slothCooldown();
    @Accessor("attackTime") void slothCooldown(int value);
}
