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
     * it (see SageText.option for the other ways to write one).
     */
    public static void registerFunctions() {
        PatchouliAPI.get().registerFunction("primordial_cfg",(argument,style)->local.primordial.sage.SageText.option(argument));
    }
}
