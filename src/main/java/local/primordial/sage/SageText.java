package local.primordial.sage;

import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraftforge.common.ForgeConfigSpec;

/**
 * The words for Sage's Gift's curses and the Alchemist's Gift, with the numbers {@link GiftConfig} sets. While a curse
 * is as designed it reads as it always has; changed, it reads with its numbers; turned off, it says so.
 */
public final class SageText {
    private SageText() {}
    private static final String CURSE="tooltip.primordial.sage.curse";

    /** 0.5 → "0.5", 2.0 → "2" */
    public static String number(double value) {
        String text=String.format(Locale.ROOT,"%.3f",value);
        text=text.replaceAll("0+$","");
        return text.endsWith(".")?text.substring(0,text.length()-1):text;
    }
    /**
     * An option in the guide's text, $(primordial_cfg:...), by its path. In front of the path may stand a way to write it:
     * "pct." a share as a percent (0.75 → 75%); "x1400." that many times it (a boss's health); "lvl." a number put before
     * L, left out when 1 (L%, 2L%); "roman." a level (III).
     */
    public static String option(String argument) {
        int dot=argument.indexOf('.');String way=dot<0?"":argument.substring(0,dot);
        boolean times=way.matches("x[0-9]+"),known=times||way.equals("pct")||way.equals("lvl")||way.equals("roman");
        Object value=GiftConfig.byPath(known?argument.substring(dot+1):argument);
        if(!(value instanceof Number number))return value==null?"?":String.valueOf(value);
        double amount=number.doubleValue();
        if(times)return number(amount*Integer.parseInt(way.substring(1)));
        return switch(way){
            case "pct"->percent(amount);
            case "lvl"->amount==1?"":number(amount);
            case "roman"->{String[] levels={"0","I","II","III","IV","V","VI","VII","VIII","IX","X"};int level=(int)amount;yield level>=0&&level<levels.length?levels[level]:number(amount);}
            default->number(amount);
        };
    }
    /** 0.33 → "33%", 0.005 → "0.5%" */
    public static String percent(double share) {return number(share*100)+"%";}

    private static boolean unchanged(ForgeConfigSpec.ConfigValue<?>... values) {
        for(var value:values)if(!GiftConfig.isDefault(value))return false;
        return true;
    }
    /** whether curse 1 to 7 does anything as configured (a Sin Absolution aside) */
    public static boolean curseOn(int number) {
        return switch(number){
            case 1->GiftConfig.get(GiftConfig.NO_HUNGER);
            case 2->GiftConfig.get(GiftConfig.BENEFICIAL_DURATION)!=1||GiftConfig.get(GiftConfig.HARMFUL_DURATION)!=1;
            case 3->GiftConfig.get(GiftConfig.LEVEL_CAP)||GiftConfig.get(GiftConfig.HEALTH_CAP);
            case 4->GiftConfig.get(GiftConfig.NETHER_LIFESTEAL);
            case 5->GiftConfig.get(GiftConfig.NETHER_ARMOR);
            case 6->GiftConfig.get(GiftConfig.END_WEAPONS)&&(GiftConfig.get(GiftConfig.TREASURE_SHARE)<1
                ||GiftConfig.get(GiftConfig.PSEUDO_WEAPON_SHARE)<1||GiftConfig.get(GiftConfig.ORDINARY_WEAPON_SHARE)<1);
            case 7->GiftConfig.get(GiftConfig.END_HOSTILITY);
            default->false;
        };
    }
    /** curse 1 to 7 in words, with its numbers */
    public static MutableComponent curse(int number) {
        switch(number){
            case 2:
                if(unchanged(GiftConfig.BENEFICIAL_DURATION,GiftConfig.HARMFUL_DURATION))break;
                return Component.translatable(CURSE+"2.custom",number(GiftConfig.get(GiftConfig.BENEFICIAL_DURATION)),number(GiftConfig.get(GiftConfig.HARMFUL_DURATION)));
            case 3:
                if(unchanged(GiftConfig.LEVEL_CAP,GiftConfig.HEALTH_CAP,GiftConfig.LEVELS_PER_LUCK,GiftConfig.HEALTH_PER_LEVEL))break;
                MutableComponent level=GiftConfig.get(GiftConfig.LEVEL_CAP)?scaled("3.level",GiftConfig.get(GiftConfig.LEVELS_PER_LUCK)):null;
                MutableComponent health=GiftConfig.get(GiftConfig.HEALTH_CAP)?scaled("3.health",GiftConfig.get(GiftConfig.HEALTH_PER_LEVEL)):null;
                if(level!=null&&health!=null)return level.append(Component.translatable(CURSE+"3.and")).append(health);
                if(level!=null)return level;
                if(health!=null)return health;
                break;
            case 5:
                if(unchanged(GiftConfig.PSEUDO_ARMOR_SHARE))break;
                return Component.translatable(CURSE+"5.custom",percent(GiftConfig.get(GiftConfig.PSEUDO_ARMOR_SHARE)));
            case 6:
                if(unchanged(GiftConfig.TREASURE_SHARE,GiftConfig.PSEUDO_WEAPON_SHARE,GiftConfig.ORDINARY_WEAPON_SHARE))break;
                return Component.translatable(CURSE+"6.custom",percent(GiftConfig.get(GiftConfig.ORDINARY_WEAPON_SHARE)),
                    percent(GiftConfig.get(GiftConfig.PSEUDO_WEAPON_SHARE)),percent(GiftConfig.get(GiftConfig.TREASURE_SHARE)));
            default:
        }
        return Component.translatable(CURSE+number);
    }
    private static MutableComponent scaled(String key,double factor) {
        return factor==1?Component.translatable(CURSE+key):Component.translatable(CURSE+key+"_scaled",number(factor));
    }
    /** the status page's description of a group of curses (1-3, 4-5, 6-7): as it always read, or built from the curses */
    public static Component group(String original,int first,int last) {
        boolean asDesigned=true;
        for(int n=first;n<=last;n++)if(!curseOn(n)||!curse(n).getContents().equals(Component.translatable(CURSE+n).getContents()))asDesigned=false;
        if(asDesigned)return Component.translatable(original);
        MutableComponent out=Component.empty();
        boolean any=false;
        for(int n=first;n<=last;n++){
            if(!curseOn(n))continue;
            if(any)out.append(Component.translatable("tooltip.primordial.sage.separator"));
            out.append(curse(n));any=true;
        }
        return any?out:Component.translatable("tooltip.primordial.sage.all_off");
    }
    /** whether any of curses first to last does anything (a status row with none is left out) */
    public static boolean anyOn(int first,int last) {
        for(int n=first;n<=last;n++)if(curseOn(n))return true;
        return false;
    }
}
