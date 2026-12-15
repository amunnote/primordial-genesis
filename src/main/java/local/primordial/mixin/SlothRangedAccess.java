package local.primordial.mixin;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
/** Sloth absolved: reads and stretches the wait between a drowsy mob attacks (see SinAbsolutions) */
@Mixin(RangedAttackGoal.class)
public interface SlothRangedAccess {
    @Accessor("attackTime") int slothCooldown();
    @Accessor("attackTime") void slothCooldown(int value);
    @Accessor("mob") Mob slothMob();
}
