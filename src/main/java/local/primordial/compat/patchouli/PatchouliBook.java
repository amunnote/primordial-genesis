package local.primordial.compat.patchouli;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import vazkii.patchouli.api.PatchouliAPI;

/** Only loaded when Patchouli is installed. */
public final class PatchouliBook {
    private PatchouliBook() {}
    public static void open(ServerPlayer player,ResourceLocation book) {PatchouliAPI.get().openBookGUI(player,book);}
    /**
     * $(primordial_cfg:sageGift.curses.healthPerLevel) in the guide's text writes that option's value as the server has
     * it; $(primordial_cfg:pct.sageGift.curses.pseudoWeaponShare) writes a share as a percent (0.75 → 75%).
     */
    public static void registerFunctions() {
        PatchouliAPI.get().registerFunction("primordial_cfg",(argument,style)->{
            boolean percent=argument.startsWith("pct.");
            Object value=local.primordial.sage.GiftConfig.byPath(percent?argument.substring(4):argument);
            if(value instanceof Number number)return percent?local.primordial.sage.SageText.percent(number.doubleValue()):local.primordial.sage.SageText.number(number.doubleValue());
            return value==null?"?":String.valueOf(value);
        });
    }
}
