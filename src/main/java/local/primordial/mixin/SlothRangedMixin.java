package local.primordial.mixin;
import local.primordial.sage.SinAbsolutions;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
/** Sloth absolved: when a drowsy mob starts a new wait between attacks, that wait is a quarter longer */
@Mixin(RangedAttackGoal.class)
public abstract class SlothRangedMixin {
    @Unique private int slothBefore;
    @Inject(method="tick",at=@At("HEAD"))
    private void slothHead(CallbackInfo ci){slothBefore=((SlothRangedAccess)(Object)this).slothCooldown();}
    @Inject(method="tick",at=@At("RETURN"))
    private void slothTail(CallbackInfo ci){
        var access=(SlothRangedAccess)(Object)this;
        int after=access.slothCooldown(),slowed=SinAbsolutions.drowsyInterval(access.slothMob(),slothBefore,after);
        if(slowed!=after)access.slothCooldown(slowed);
    }
}
