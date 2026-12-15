package local.primordial.mixin;
import local.primordial.sage.SinAbsolutions;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
/** Sloth absolved: when a drowsy archer starts a new wait between shots, that wait is a quarter longer */
@Mixin(RangedBowAttackGoal.class)
public abstract class SlothBowMixin {
    @Unique private Mob slothMob;
    @Unique private int slothBefore;
    @Inject(method="<init>",at=@At("RETURN"))
    private void slothInit(net.minecraft.world.entity.monster.Monster mob,double speed,int interval,float radius,CallbackInfo ci){slothMob=mob;}
    @Inject(method="tick",at=@At("HEAD"))
    private void slothHead(CallbackInfo ci){slothBefore=((SlothBowAccess)(Object)this).slothCooldown();}
    @Inject(method="tick",at=@At("RETURN"))
    private void slothTail(CallbackInfo ci){
        if(slothMob==null)return;
        var access=(SlothBowAccess)(Object)this;
        int after=access.slothCooldown(),slowed=SinAbsolutions.drowsyInterval(slothMob,slothBefore,after);
        if(slowed!=after)access.slothCooldown(slowed);
    }
}
