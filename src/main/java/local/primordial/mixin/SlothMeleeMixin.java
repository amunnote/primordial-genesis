package local.primordial.mixin;
import local.primordial.sage.SinAbsolutions;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
/** Sloth absolved: when a drowsy mob starts a new wait between attacks, that wait is a quarter longer */
@Mixin(MeleeAttackGoal.class)
public abstract class SlothMeleeMixin {
    @Unique private int slothBefore;
    @Inject(method="tick",at=@At("HEAD"))
    private void slothHead(CallbackInfo ci){slothBefore=((SlothMeleeAccess)(Object)this).slothCooldown();}
    @Inject(method="tick",at=@At("RETURN"))
    private void slothTail(CallbackInfo ci){
        var access=(SlothMeleeAccess)(Object)this;
        int after=access.slothCooldown(),slowed=SinAbsolutions.drowsyInterval(access.slothMob(),slothBefore,after);
        if(slowed!=after)access.slothCooldown(slowed);
    }
}
