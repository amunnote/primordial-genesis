package local.primordial.client;

import com.mojang.blaze3d.systems.RenderSystem;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import local.primordial.Primordial;
import local.primordial.affix.AffixClientConfig;
import local.primordial.sage.GiftConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.CustomizeGuiOverlayEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Decorate only boss UUIDs announced by this mod. Health and the localized name come from vanilla. */
@Mod.EventBusSubscriber(modid=Primordial.ID, value=Dist.CLIENT)
public final class BossBars {
    public record State(String boss, int entity, int flags, int count, float meter, int accent) {
        public boolean enraged() { return (flags & 1) != 0; }
        boolean a() { return (flags & 2) != 0; }
        boolean b() { return (flags & 4) != 0; }
        boolean vanished() { return boss.equals("envy_lord") && a(); }
    }

    // All UVs are in logical pixels. The texture has four texels per unit, with no baked-in text.
    private static final int WIDTH=256, HEIGHT=64, CENTER=128, LEFT=37, TOP=14, BAR=182, DEPTH=6;
    private record Theme(ResourceLocation texture, int colour) {}
    private static final Map<String, Theme> THEMES = new java.util.HashMap<>();
    private static void theme(String name, int colour) {
        THEMES.put(name, new Theme(ResourceLocation.fromNamespaceAndPath(Primordial.ID,
                "textures/gui/bossbar/" + name + ".png"), colour));
    }
    static {
        theme("qinglong", 0xD4F3D4);
        theme("baihu", 0xFFF2D0);
        theme("zhuque", 0xFFDBBE);
        theme("xuanwu", 0xCEF4FF);
        theme("pride_lord", 0xFFF3CC);
        theme("wrath_lord", 0xFFE1C5);
        theme("envy_lord", 0xDEFFE2);
        theme("greed_lord", 0xFFF1CF);
        theme("lust_lord", 0xFFE1F2);
        theme("gluttony_lord", 0xFFEBD5);
        theme("sloth_lord", 0xE8E7FF);
        theme("first_sage", 0xF3DFFF);
        theme("primordial_lord", 0xFFF3CD);
    }

    private static final class Display {
        State state;
        double last = Double.NaN;
        float trail;
        float follow(float hp, double now) {
            double elapsed=now-last;
            // A new encounter, a pause between appearances, or healing starts with a clean bar.
            if (!(elapsed >= 0 && elapsed < 20) || hp >= trail) trail=hp;
            else trail=hp+(trail-hp)*(float)Math.exp(-0.18*elapsed);
            last=now;
            return trail;
        }
    }
    // Boss removal is a vanilla packet. Bound old entries without keeping references to any world or entity.
    private static final Map<UUID, Display> BARS = new LinkedHashMap<>(32,0.75F,true) {
        @Override protected boolean removeEldestEntry(Map.Entry<UUID, Display> entry) { return size()>512; }
    };
    private BossBars() {}

    public static void update(UUID id, String boss, int entity, int flags, int count, float meter, int accent) {
        if (!THEMES.containsKey(boss)) return;
        Display display=BARS.computeIfAbsent(id, key -> new Display());
        display.state=new State(boss,entity,flags,count,meter,accent);
    }

    public static State state(UUID id) {
        Display display=BARS.get(id);
        return display==null ? null : display.state;
    }

    @SubscribeEvent public static void leave(ClientPlayerNetworkEvent.LoggingOut event) {
        BARS.clear();
        GiftConfig.receive(null);
    }

    @SubscribeEvent public static void draw(CustomizeGuiOverlayEvent.BossEventProgress event) {
        var bar=event.getBossEvent();
        Display display=BARS.get(bar.getId());
        if (display==null || !AffixClientConfig.bossBars()) return;
        GuiGraphics g=event.getGuiGraphics();
        Minecraft mc=Minecraft.getInstance();
        State s=display.state;
        Theme t=THEMES.get(s.boss());
        Component label=row(s);
        double time=mc.level==null ? 0 : mc.level.getGameTime()+(double)mc.getFrameTime();
        float hp=Mth.clamp(bar.getProgress(),0,1);
        // The event position is vanilla's 182px bar, nine pixels below its title.
        // Preserve a gap for the next bar and fit three encounters at the minimum GUI height.
        float scale=Math.min(1F,Math.min((g.guiWidth()-6)/256F,(g.guiHeight()/3-13)/72F));
        scale=Math.max(0.5F,scale);
        event.setCanceled(true);
        // Vanilla stops at y >= height/3. Rounding up can hide the third bar at GUI height 240.
        event.setIncrement(Mth.floor(36*scale));
        var pose=g.pose();
        pose.pushPose();
        try {
            pose.translate(event.getX()+91, event.getY()-9, 0);
            pose.scale(scale,scale,1);
            pose.translate(-CENTER,0,0);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            track(g,t.texture(),s,hp,display.follow(hp,time),time);
            heading(g,mc.font,t,bar.getName());
            // Batch the meter segments and diamond pixels into a single GUI draw call.
            if (label!=null) g.drawManaged(()->status(g,mc.font,t,s,label,time));
            else if (s.boss().equals("pride_lord")) {
                g.fill(101,27,155,28,0xFF1C1011);
                g.fill(101,26,155,27,0xFFFFD66B);
                emblem(g,t.texture(),CENTER,27,11,10);
            }
        } finally {
            g.setColor(1,1,1,1);
            pose.popPose();
            RenderSystem.disableBlend();
        }
    }

    private static void track(GuiGraphics g, ResourceLocation tex, State s, float hp, float trail, double time) {
        int filled=hp<=0 ? 0 : Mth.clamp(Math.round(hp*BAR),1,BAR);
        int lost=Math.round(trail*BAR);
        g.blit(tex,LEFT,TOP,0,44,BAR,DEPTH,WIDTH,HEIGHT);
        if (lost>filled) g.fill(LEFT+filled,TOP,LEFT+lost,TOP+DEPTH,0xE6FFF0D7);
        boolean hidden=s.vanished();
        RenderSystem.enableBlend();
        if (hidden) g.setColor(1,1,1,0.35F+0.15F*(float)Math.sin(time*0.6));
        // Oscillate within the sample strip. No discontinuity when an animation wraps.
        float offset=30+30*(float)Math.sin(time*flow(s.boss())/30);
        if (filled>0) g.blit(tex,LEFT,TOP,offset,36,filled,DEPTH,WIDTH,HEIGHT);
        g.setColor(1,1,1,1);
        if (!hidden && filled>1) {
            int lead=(int)((time*1.55)%(BAR+38))-7;
            for(int n=0;n<4;n++){
                int x=lead+n;
                if (x>=0 && x<filled) g.fill(LEFT+x,TOP,LEFT+x+1,TOP+DEPTH,n==1?0x4AFFFFFF:0x20FFFFFF);
            }
        }
        if (s.boss().equals("xuanwu") && s.a()) {
            g.drawManaged(()->{
                for(int i=0;i<filled;i+=5) g.fill(LEFT+i,TOP,LEFT+i+1,TOP+DEPTH,0x88203C51);
            });
        }
        if (s.boss().equals("first_sage") && s.a()) {
            int gold=(int)(135+55*Math.sin(time*.3))<<24 | 0xFFD35D;
            g.fill(LEFT,TOP,LEFT+BAR,TOP+1,gold);
            g.fill(LEFT,TOP+DEPTH-1,LEFT+BAR,TOP+DEPTH,gold);
        }
        RenderSystem.enableBlend();
        g.blit(tex,0,0,0,0,WIDTH,34,WIDTH,HEIGHT);
        if (s.enraged()) {
            g.setColor(1,0.22F,0.15F,0.34F+0.23F*(float)Math.sin(time*0.25));
            g.blit(tex,0,0,0,0,WIDTH,34,WIDTH,HEIGHT);
            g.setColor(1,1,1,1);
        }
    }

    private static void heading(GuiGraphics g, Font font, Theme t, Component name) {
        int max=BAR-8;
        int size=Math.min(font.width(name),max);
        if (size+46<=max) {
            g.blit(t.texture(),CENTER-size/2-23,1,0,52,20,10,WIDTH,HEIGHT);
            g.blit(t.texture(),CENTER+(size+1)/2+3,1,20,52,20,10,WIDTH,HEIGHT);
        }
        text(g,font,name,CENTER,2,max,t.colour());
    }

    // Keep full translated labels on narrow displays and readable borders over bright skies.
    private static void text(GuiGraphics g, Font font, Component label, int cx, int y, int width, int rgb) {
        int measured=font.width(label);
        float fit=Math.min(1F,(float)width/Math.max(1,measured));
        var pose=g.pose();
        pose.pushPose();
        pose.translate(cx,y,0);
        pose.scale(fit,1,1);
        var display=label.copy().withStyle(style->style.withColor(rgb)).getVisualOrderText();
        font.drawInBatch8xOutline(display,-measured/2,0,0xFF000000|rgb,0xFF100F1C,pose.last().pose(),g.bufferSource(),LightTexture.FULL_BRIGHT);
        g.flush();
        pose.popPose();
        RenderSystem.enableBlend();
    }

    private static void emblem(GuiGraphics g, ResourceLocation tex, int cx, int cy, int w, int h) {
        RenderSystem.enableBlend();
        g.blit(tex,cx-w/2,cy-h/2,w,h,42,51,15,12,WIDTH,HEIGHT);
    }

    /** how fast each boss's fill slides along, in the sheet's pixels a tick: fire races, a shell barely moves */
    static float flow(String boss) {
        return switch(boss){case "zhuque"->1.1F;case "wrath_lord"->0.6F;case "primordial_lord"->0.7F;case "qinglong","pride_lord"->0.45F;
            case "baihu","gluttony_lord"->0.35F;case "lust_lord","first_sage","greed_lord","envy_lord"->0.3F;case "sloth_lord"->0.2F;default->0.15F;};
    }

    /** the words under the bar, or null for none */
    static Component row(State state) {
        String key="bossbar.primordial.";
        switch(state.boss()){
            case "baihu":return Component.translatable(key+(state.a()?"panting":"killing_intent"));
            case "wrath_lord":return Component.translatable(key+"rage");
            case "greed_lord":return Component.translatable(key+"hoard",state.count());
            case "primordial_lord":return Component.translatable(key+(state.accent()!=0?"phase_borrowing":"phase"),state.count());
            case "first_sage":return Component.translatable(key+(state.a()?"coagula":"stage_"+Mth.clamp(state.count(),1,4)));
            case "qinglong":return Component.translatable(key+(state.a()?"spent":"wind"));
            case "xuanwu":return Component.translatable(key+(state.b()?"broken":state.a()?"withdrawn":"cracks"));
            case "zhuque":return state.a()?Component.translatable(key+"rebirth"):null;
            case "envy_lord":return state.a()?Component.translatable(key+"vanished"):null;
            case "lust_lord":return state.a()?Component.translatable(key+"charming"):null;
            case "gluttony_lord":return state.a()?Component.translatable(key+"gorging"):null;
            case "sloth_lord":return state.a()?Component.translatable(key+"dozing"):null;
            default:return null;
        }
    }

    private static void status(GuiGraphics g, Font font, Theme theme, State s, Component label, double time) {
        final int y=27;
        ResourceLocation tex=theme.texture();
        int words=Math.min(108,font.width(label));
        switch(s.boss()){
            case "baihu","wrath_lord" -> {
                boolean tiger=s.boss().equals("baihu");
                int slots=tiger&&!s.enraged()?10:20;
                int step=slots==10?6:4;
                int left=CENTER-(words+6+slots*step)/2;
                text(g,font,label,left+words/2,y-4,words,0xFFE1C1);
                boolean flash=tiger&&s.a()&&((int)(time*.4)&1)==0;
                for (int i=0;i<slots;i++) {
                    int x=left+words+6+i*step;
                    boolean on=i<s.count();
                    int colour=on?(flash?0xFFFFFF:0xFF433B):0x433843;
                    if(tiger) diamond(g,x+step/2,y,colour,on,slots==10?2:1);
                    else {
                        g.fill(x,y-2,x+4,y+3,0xFF160D14);
                        g.fill(x,y-1,x+3,y+2,0xFF000000|colour);
                        if(on)g.fill(x,y-1,x+3,y,0xFFFFA763);
                    }
                }
            }
            case "qinglong","xuanwu","zhuque" -> {
                boolean shell=s.boss().equals("xuanwu"), wind=s.boss().equals("qinglong");
                int colour=shell?(s.b()?0xFF5949:0x76C7FF):wind&&!s.a()?0x6AF5E9:0xFFA239;
                int slot=shell?0:wind?13:10;
                int length=shell?48:40;
                int left=CENTER-(words+5+slot+length)/2;
                text(g,font,label,left+words/2,y-4,words,theme.colour());
                if(!shell)emblem(g,tex,left+words+3+slot/2,y,slot,9);
                int x=left+words+5+slot;
                g.fill(x-1,y-3,x+length+1,y+3,0xFF100F1D);
                g.fill(x,y-2,x+length,y+2,0xFF3C4154);
                int n=Math.round(length*Mth.clamp(s.meter(),0,1));
                if(n>0){
                    g.fill(x,y-2,x+n,y+2,0xFF000000|colour);
                    g.fill(x,y-2,x+n,y-1,0xAEFFFFFF);
                }
                if(shell)for(int i=6;i<length;i+=12)
                    for(int j=0;j<4;j++){
                        int xx=x+i+(j==1?1:j==3?-1:0);
                        g.fill(xx,y-2+j,xx+1,y-1+j,0xCB171831);
                    }
            }
            case "first_sage" -> {
                text(g,font,label,CENTER,y-4,words,0xFFFFEA);
                for(int i=0;i<4;i++){
                    int colour=switch(i){case 0->0x6C5B83; case 1->0xF4F6FF; case 2->0xFFC039; default->0xF93431;};
                    int x=CENTER+(i<2?-1:1)*(words/2+(i==0||i==3?17:8));
                    diamond(g,x,y,colour,i<s.count(),i+1==s.count()?3:2);
                }
            }
            case "primordial_lord" -> {
                text(g,font,label,CENTER,y-4,words,0xFFFFD5);
                int accent=s.accent()==0?0xFFDA65:s.accent();
                for(int side:new int[]{-1,1})diamond(g,CENTER+side*(words/2+7),y,accent,true,2);
            }
            case "greed_lord" -> {
                emblem(g,tex,CENTER-words/2-2,y,12,10);
                text(g,font,label,CENTER+6,y-4,words,0xFFE4A3);
            }
            default -> {
                text(g,font,label,CENTER,y-4,words,theme.colour());
                int h=s.boss().equals("envy_lord")?7:10;
                int offset=words/2+9;
                int bob=s.boss().equals("sloth_lord")?(int)Math.round(Math.sin(time*.25)):0;
                emblem(g,tex,CENTER-offset,y+bob,13,h);
                emblem(g,tex,CENTER+offset,y-bob,13,h);
            }
        }
    }

    private static void diamond(GuiGraphics g, int x, int y, int colour, boolean active, int radius) {
        for(int j=-radius;j<=radius;j++){
            int r=radius-Math.abs(j);
            g.fill(x-r-1,y+j,x+r+2,y+j+1,0xFF18121F);
            g.fill(x-r,y+j,x+r+1,y+j+1,0xFF000000|colour);
            if(!active && r>0)g.fill(x-r+1,y+j,x+r,y+j+1,0xFF27202D);
        }
        if(active)g.fill(x,y-1,x+1,y,0xCBFFFFFF);
    }
}
