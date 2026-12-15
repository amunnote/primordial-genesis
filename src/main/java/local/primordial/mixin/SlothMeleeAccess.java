package local.primordial.mixin;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
/** Sloth absolved: reads and stretches the wait between a drowsy mob attacks (see SinAbsolutions) */
@Mixin(MeleeAttackGoal.class)
public interface SlothMeleeAccess {
    @Accessor("ticksUntilNextAttack") int slothCooldown();
    @Accessor("ticksUntilNextAttack") void slothCooldown(int value);
    @Accessor("mob") PathfinderMob slothMob();
}
