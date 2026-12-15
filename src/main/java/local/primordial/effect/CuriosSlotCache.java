package local.primordial.effect;

import local.primordial.Primordial;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotAttribute;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;

/**
 * Keeps the slots a worn item gives to another slot type through a reload.
 * <p>
 * Curios reads the slot modifiers of a save back as "cached" ones and, on a later tick, drops every cached modifier it
 * cannot trace to a worn item. It looks for that item only among the slots the modifier resizes, though. The Sage's
 * Gift sits in its own slot and gives the alchemical charm and accessory slots, so after a reload the first change to
 * those slots (an absolution going on, which adds a slot of its own) made Curios take the Gift's three accessory slots
 * for stale and remove them. Before Curios's own tick, every modifier that a worn item really gives is marked current.
 */
@Mod.EventBusSubscriber(modid=Primordial.ID)
public final class CuriosSlotCache {
    private CuriosSlotCache() {}

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void tick(LivingEvent.LivingTickEvent event) {
        if(event.getEntity() instanceof Player player&&!player.level().isClientSide)
            CuriosApi.getCuriosInventory(player).ifPresent(CuriosSlotCache::confirm);
    }

    /** takes out of the cache each slot modifier that some worn item gives, wherever that item is worn */
    public static void confirm(ICuriosItemHandler inventory) {
        var curios=inventory.getCurios();
        if(curios.values().stream().allMatch(handler->handler.getCachedModifiers().isEmpty()))return;
        curios.forEach((id,handler)->{
            var stacks=handler.getStacks();var renders=handler.getRenders();
            for(int index=0;index<stacks.getSlots();index++){
                var stack=stacks.getStackInSlot(index);
                if(stack.isEmpty())continue;
                var context=new SlotContext(id,inventory.getWearer(),index,false,renders.size()<=index||renders.get(index));
                CuriosApi.getAttributeModifiers(context,CuriosApi.getSlotUuid(context),stack).forEach((attribute,modifier)->{
                    if(attribute instanceof SlotAttribute slot){
                        var target=curios.get(slot.getIdentifier());
                        if(target!=null)target.getCachedModifiers().removeIf(cached->cached.getId().equals(modifier.getId()));
                    }
                });
            }
        });
    }
}
