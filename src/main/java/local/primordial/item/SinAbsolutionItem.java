package local.primordial.item;

import java.util.List;
import local.primordial.Primordial;
import local.primordial.affix.BossAffix;
import local.primordial.sage.SinAbsolutions;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICurioItem;

/**
 * An absolution (赦罪饰品): an alchemical accessory made from one sin's sigil and that sin's material, each with a name and
 * a shape of its own (a horn of plenty, a ring, a crown, a heart lock, a mirror, a fang, a bell). It lifts one curse
 * of the Sage's Gift and adds a power of its own; what it does lives in {@link SinAbsolutions}.
 */
public final class SinAbsolutionItem extends Item implements ICurioItem {
    private final BossAffix sin;
    public SinAbsolutionItem(BossAffix sin) {super(new Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());this.sin=sin;}
    public BossAffix sin() {return sin;}

    @Override public boolean canEquip(SlotContext context,ItemStack stack) {
        return !context.cosmetic()&&Primordial.ALCHEMICAL_ACCESSORY_SLOT.equals(context.identifier())&&!wornElsewhere(context);
    }
    /** no two of the same: true when the wearer already has this absolution in another slot than the one asked about */
    private boolean wornElsewhere(SlotContext context) {
        if(context.entity()==null)return false;
        return top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(context.entity()).map(inventory->{
            for(var found:inventory.findCurios(this)){
                var at=found.slotContext();
                if(!at.cosmetic()&&!(at.identifier().equals(context.identifier())&&at.index()==context.index()))return true;
            }
            return false;
        }).orElse(false);
    }
    /** each brings a slot of its own, so wearing it costs none: all seven can be worn together */
    @Override public com.google.common.collect.Multimap<net.minecraft.world.entity.ai.attributes.Attribute,net.minecraft.world.entity.ai.attributes.AttributeModifier> getAttributeModifiers(SlotContext context,java.util.UUID uuid,ItemStack stack) {
        com.google.common.collect.Multimap<net.minecraft.world.entity.ai.attributes.Attribute,net.minecraft.world.entity.ai.attributes.AttributeModifier> modifiers=com.google.common.collect.HashMultimap.create();
        if(context.cosmetic())return modifiers;
        top.theillusivec4.curios.api.CuriosApi.addSlotModifier(modifiers,Primordial.ALCHEMICAL_ACCESSORY_SLOT,uuid,1,net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADDITION);
        return modifiers;
    }
    @Override public boolean canEquipFromUse(SlotContext context,ItemStack stack) {return canEquip(context,stack);}
    @Override public void appendHoverText(ItemStack stack,Level level,List<Component> lines,TooltipFlag flag) {
        String key="tooltip.primordial.absolution."+sin.id();
        lines.add(Component.translatable("tooltip.primordial.absolution.lifts",SinAbsolutions.curse(sin)).withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable(key+".lift").withStyle(ChatFormatting.GREEN));
        switch(sin){
            case GLUTTONY->{
                int foods=SinAbsolutions.foods(stack);
                lines.add(Component.translatable(key+".power",SinAbsolutions.FOODS_FOR_SPEED,SinAbsolutions.HEALTH_PER_FOOD).withStyle(s->s.withColor(sin.color())));
                lines.add(Component.translatable(key+".count",foods,Math.min(SinAbsolutions.FOODS_FOR_SPEED,foods),SinAbsolutions.bonusHealth(foods)).withStyle(ChatFormatting.GRAY));
            }
            case LUST->lines.add(Component.translatable(key+".power",Math.round(SinAbsolutions.EXECUTE_CHANCE*100),Math.round(SinAbsolutions.EXECUTE_HEALTH*100)).withStyle(s->s.withColor(sin.color())));
            case SLOTH->lines.add(Component.translatable(key+".power",(int)SinAbsolutions.SLOTH_RADIUS,Math.round(SinAbsolutions.SLOTH_SLOW*100)).withStyle(s->s.withColor(sin.color())));
            case WRATH->lines.add(Component.translatable(key+".power",Math.round(SinAbsolutions.WRATH_MAX*100)).withStyle(s->s.withColor(sin.color())));
            default->lines.add(Component.translatable(key+".power").withStyle(s->s.withColor(sin.color())));
        }
        lines.add(Component.translatable("tooltip.primordial.absolution.unique").withStyle(ChatFormatting.DARK_GRAY));
        lines.add(Component.translatable("tooltip.primordial.affix_accessory.slot").withStyle(ChatFormatting.DARK_GRAY));
    }
}
