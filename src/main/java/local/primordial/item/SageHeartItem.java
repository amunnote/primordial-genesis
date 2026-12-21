package local.primordial.item;

import local.primordial.sage.GiftConfig;
import local.primordial.sage.SageText;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import java.util.List;
import java.util.UUID;
import local.primordial.Primordial;
import local.primordial.effect.Protection;
import local.primordial.sage.SageHeart;
import local.primordial.sage.SageProgress;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICurio;
import top.theillusivec4.curios.api.type.capability.ICurioItem;

public final class SageHeartItem extends Item implements ICurioItem {
    public SageHeartItem() { super(new Properties().stacksTo(1).fireResistant()); }
    @Override public Component getName(ItemStack stack) { return RainbowText.animated(Component.translatable(getDescriptionId(stack))); }
    @Override public boolean canEquip(SlotContext context, ItemStack stack) {
        return !context.cosmetic() && Primordial.SAGE_SLOT.equals(context.identifier());
    }
    @Override public boolean canEquipFromUse(SlotContext context, ItemStack stack) { return true; }
    @Override public boolean canUnequip(SlotContext context, ItemStack stack) {
        return Protection.active(context.entity())
            || context.entity() instanceof net.minecraft.world.entity.player.Player player && player.isCreative();
    }
    @Override public ICurio.DropRule getDropRule(SlotContext context, DamageSource source, int looting, boolean recentlyHit, ItemStack stack) {
        return ICurio.DropRule.ALWAYS_KEEP;
    }
    @Override public Multimap<Attribute, AttributeModifier> getAttributeModifiers(SlotContext context, UUID uuid, ItemStack stack) {
        Multimap<Attribute, AttributeModifier> modifiers=HashMultimap.create();
        if(context.cosmetic())return modifiers;
        double luck=GiftConfig.get(GiftConfig.LUCK);
        if(luck>0)modifiers.put(Attributes.LUCK,new AttributeModifier(uuid,"primordial.sage_luck",luck,AttributeModifier.Operation.ADDITION));
        int charms=GiftConfig.get(GiftConfig.CHARM_SLOTS),accessories=GiftConfig.get(GiftConfig.ACCESSORY_SLOTS);
        if(charms>0)CuriosApi.addSlotModifier(modifiers,Primordial.ALCHEMICAL_SLOT,uuid,charms,AttributeModifier.Operation.ADDITION);
        if(accessories>0)CuriosApi.addSlotModifier(modifiers,Primordial.ALCHEMICAL_ACCESSORY_SLOT,uuid,accessories,AttributeModifier.Operation.ADDITION);
        return modifiers;
    }
    @Override public void onUnequip(SlotContext context, ItemStack replacement, ItemStack stack) {
        if(context.entity() instanceof net.minecraft.world.entity.player.Player player) {
            // Curios calls this while iterating its slots. Resizing those slots here can
            // invalidate the active iteration; finish the change on the next player tick.
            SageHeart.scheduleSlotRelease(player);
        }
    }
    @Override public List<Component> getAttributesTooltip(List<Component> lines, ItemStack stack) { return List.of(); }
    @Override public List<Component> getTagsTooltip(List<Component> lines, ItemStack stack) {
        return List.of(Component.translatable("tooltip.primordial.sage.slot").withStyle(ChatFormatting.GOLD));
    }
    @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.primordial.sage.intro").withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable("tooltip.primordial.sage.progress").withStyle(ChatFormatting.GOLD));
        double damageCap=GiftConfig.get(GiftConfig.DAMAGE_CAP),reductionCap=GiftConfig.get(GiftConfig.REDUCTION_CAP),luckCap=GiftConfig.get(GiftConfig.LUCK_CAP);
        boolean oneCap=damageCap==reductionCap&&reductionCap==luckCap;
        growth(lines,GiftConfig.get(GiftConfig.DAMAGE_PER_ADVANCEMENT),"damage_label",oneCap?-1:damageCap);
        growth(lines,GiftConfig.get(GiftConfig.REDUCTION_PER_ADVANCEMENT),"reduction_label",oneCap?-1:reductionCap);
        growth(lines,GiftConfig.get(GiftConfig.LUCK_PER_ADVANCEMENT),"luck_growth_label",oneCap?-1:luckCap);
        if(oneCap)lines.add(Component.translatable("tooltip.primordial.sage.max_prefix").withStyle(ChatFormatting.GOLD)
            .append(Component.literal(SageText.percent(damageCap)).withStyle(ChatFormatting.GREEN)));
        gives(lines,"+"+SageText.number(GiftConfig.get(GiftConfig.LUCK)),"luck_label");
        gives(lines,"+"+GiftConfig.get(GiftConfig.CHARM_SLOTS),"charm_slots_label");
        gives(lines,"+"+GiftConfig.get(GiftConfig.ACCESSORY_SLOTS),"accessory_slots_label");
        lines.add(Component.translatable("tooltip.primordial.sage.warning").withStyle(ChatFormatting.RED));
        boolean client=net.minecraftforge.fml.loading.FMLEnvironment.dist.isClient();
        appendAdvancementBonus(lines,client&&net.minecraft.client.gui.screens.Screen.hasShiftDown());
        appendCurses(lines,client&&net.minecraft.client.gui.screens.Screen.hasAltDown(),SageProgress.clientUnlocks());
    }
    private static void growth(List<Component> lines,double share,String label,double cap) {
        if(share<=0)return;
        var line=Component.literal(SageText.percent(share)).withStyle(ChatFormatting.GREEN)
            .append(Component.translatable("tooltip.primordial.sage."+label).withStyle(ChatFormatting.GOLD));
        if(cap>=0)line.append(Component.translatable("tooltip.primordial.sage.cap",SageText.percent(cap)).withStyle(ChatFormatting.GOLD));
        lines.add(line);
    }
    private static void gives(List<Component> lines,String amount,String label) {
        if(amount.equals("+0"))return;
        lines.add(Component.literal(amount).withStyle(ChatFormatting.GREEN).append(Component.translatable("tooltip.primordial.sage."+label).withStyle(ChatFormatting.GOLD)));
    }
    public static void appendAdvancementBonus(List<Component> lines,boolean shift) {
        if(shift){
            int count=SageProgress.clientCount();
            lines.add(Component.translatable("tooltip.primordial.sage.current_damage").withStyle(ChatFormatting.GOLD)
                .append(Component.literal("+"+SageText.percent(SageProgress.damageBonus(count))).withStyle(ChatFormatting.GREEN)));
            lines.add(Component.translatable("tooltip.primordial.sage.current_reduction").withStyle(ChatFormatting.GOLD)
                .append(Component.literal("+"+SageText.percent(SageProgress.reductionBonus(count))).withStyle(ChatFormatting.GREEN)));
            lines.add(Component.translatable("tooltip.primordial.sage.current_luck").withStyle(ChatFormatting.GOLD)
                .append(Component.literal("+"+SageText.percent(SageProgress.luckBonus(count))).withStyle(ChatFormatting.GREEN)));
        }else lines.add(Component.translatable("tooltip.primordial.sage.shift_prefix").withStyle(ChatFormatting.GOLD)
            .append(Component.literal("Shift").withStyle(ChatFormatting.GREEN))
            .append(Component.translatable("tooltip.primordial.sage.shift_suffix").withStyle(ChatFormatting.GOLD)));
    }
    public static void appendCurses(List<Component> lines,boolean alt,int unlocks) {
        if(!alt){
            lines.add(Component.translatable("tooltip.primordial.sage.alt_prefix").withStyle(ChatFormatting.GOLD)
                .append(Component.literal("Alt").withStyle(ChatFormatting.GREEN))
                .append(Component.translatable("tooltip.primordial.sage.alt_suffix").withStyle(ChatFormatting.GOLD)));
            return;
        }
        for(int number=1;number<=7;number++){
            boolean unlocked=number<=3||(number<=5&&(unlocks&1)!=0)||(number>=6&&(unlocks&2)!=0);
            boolean on=SageText.curseOn(number);
            // a curse the reader has lifted with its sin absolution is struck out, and says by what
            var absolver=local.primordial.sage.SinAbsolutions.clientAbsolver(number);
            Component curse=SageText.curse(number)
                .withStyle(unlocked&&on&&absolver==null?new ChatFormatting[]{ChatFormatting.RED}:new ChatFormatting[]{ChatFormatting.GRAY,ChatFormatting.STRIKETHROUGH});
            var line=Component.translatable("tooltip.primordial.sage.curse_number",number).withStyle(unlocked?ChatFormatting.RED:ChatFormatting.GRAY).append(curse);
            if(number>=4)line.append(Component.translatable(number<=5?"tooltip.primordial.sage.nether_unlock":"tooltip.primordial.sage.end_unlock")
                .withStyle(ChatFormatting.LIGHT_PURPLE));
            if(!on)line.append(Component.translatable("tooltip.primordial.sage.disabled").withStyle(ChatFormatting.DARK_GRAY));
            else if(absolver!=null)line.append(Component.translatable("tooltip.primordial.sage.absolved",absolver.getDescription()).withStyle(ChatFormatting.GREEN));
            lines.add(line);
        }
    }
}
