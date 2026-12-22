package local.primordial.client;

import java.util.Arrays;
import local.primordial.affix.AffixClientConfig;
import local.primordial.affix.AffixClientConfig.Nameplate;
import local.primordial.affix.MobAffix;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * The mod's settings in game (Mods, Primordial Genesis, Config; reachable from the pause menu): how affixed mobs'
 * name tags are drawn and the sea of clouds (left), and damage feedback, boss bars and battle music (right). These are this player's own
 * (primordial-client.toml) and change nothing on the server or for anyone else. A sample name tag shows the choice
 * as it will look.
 */
public final class NameplateSettingsScreen extends Screen {
    private static final int SAMPLE_AFFIXES=10,MIN_WIDTH=40,MAX_WIDTH=400;
    private final Screen parent;
    private Nameplate mode;
    private int maxAffixes,maxWidth,musicVolume;
    private boolean particles,sounds,bossBars,cloudSea;

    public NameplateSettingsScreen(Screen parent) {
        super(Component.translatable("screen.primordial.settings"));
        this.parent=parent;
        mode=get(()->AffixClientConfig.NAMEPLATE.get(),Nameplate.FULL);
        maxAffixes=get(()->AffixClientConfig.MAX_AFFIXES.get(),3);
        maxWidth=Mth.clamp(get(()->AffixClientConfig.MAX_WIDTH.get(),160),MIN_WIDTH,MAX_WIDTH);
        particles=AffixClientConfig.damageParticles();sounds=AffixClientConfig.damageSounds();bossBars=AffixClientConfig.bossBars();cloudSea=AffixClientConfig.cloudSea();
        musicVolume=Math.round(AffixClientConfig.bossMusicVolume()*100);
    }
    /** puts this screen behind the Config button of the mod's entry in the Mods list (client only) */
    public static void register() {
        net.minecraftforge.fml.ModLoadingContext.get().registerExtensionPoint(net.minecraftforge.client.ConfigScreenHandler.ConfigScreenFactory.class,
            ()->new net.minecraftforge.client.ConfigScreenHandler.ConfigScreenFactory((minecraft,parent)->new NameplateSettingsScreen(parent)));
    }
    private static <T> T get(java.util.function.Supplier<T> value,T fallback) {
        try{return value.get();}catch(IllegalStateException notLoaded){return fallback;}
    }

    /** top of the controls; the preview sits under them, the Done button at the bottom of the screen */
    private static final int TOP=46;
    @Override protected void init() {
        int left=width/2-155,right=width/2+5,y=TOP;
        addRenderableWidget(CycleButton.<Nameplate>builder(m->Component.translatable("options.primordial.nameplate."+m.name().toLowerCase(java.util.Locale.ROOT)))
            .withValues(Nameplate.values()).withInitialValue(mode)
            .withTooltip(m->Tooltip.create(Component.translatable("options.primordial.nameplate."+m.name().toLowerCase(java.util.Locale.ROOT)+".tooltip")))
            .create(left,y,150,20,Component.translatable("options.primordial.nameplate"),(button,value)->mode=value));
        addRenderableWidget(new Slider(left,y+24,"options.primordial.nameplate.max_affixes",0,SAMPLE_AFFIXES,maxAffixes){
            @Override void set(int value){maxAffixes=value;}
        });
        addRenderableWidget(new Slider(left,y+48,"options.primordial.nameplate.max_width",MIN_WIDTH,MAX_WIDTH,maxWidth){
            @Override void set(int value){maxWidth=value;}
        });
        addRenderableWidget(toggle(left,y+72,"options.primordial.cloud_sea",cloudSea,value->cloudSea=value));
        addRenderableWidget(toggle(right,y,"options.primordial.damage_particles",particles,value->particles=value));
        addRenderableWidget(toggle(right,y+24,"options.primordial.damage_sounds",sounds,value->sounds=value));
        addRenderableWidget(toggle(right,y+48,"options.primordial.boss_bars",bossBars,value->bossBars=value));
        addRenderableWidget(new Slider(right,y+72,"options.primordial.battle_music",0,100,musicVolume){
            @Override void set(int value){musicVolume=value;}
            @Override protected void updateMessage(){
                setMessage(current()==0?Component.translatable("options.primordial.battle_music.off"):Component.translatable("options.primordial.battle_music",current()));
            }
        });
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE,button->onClose()).bounds(width/2-100,height-27,200,20).build());
    }
    private static CycleButton<Boolean> toggle(int x,int y,String key,boolean value,java.util.function.Consumer<Boolean> set) {
        return CycleButton.onOffBuilder(value).withTooltip(v->Tooltip.create(Component.translatable(key+".tooltip")))
            .create(x,y,150,20,Component.translatable(key),(button,v)->set.accept(v));
    }

    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float partialTick) {
        renderBackground(g);
        g.drawCenteredString(font,title,width/2,TOP-30,0xFFFFFF);
        g.drawCenteredString(font,Component.translatable("screen.primordial.settings.client_only"),width/2,TOP-17,0xA0A0A0);
        drawSample(g,width/2,TOP+100,height-31);
        super.render(g,mouseX,mouseY,partialTick);
    }
    /** a zombie with ten affixes, drawn as its name tag will be, between top and bottom (lines that do not fit are cut) */
    private void drawSample(GuiGraphics g,int centerX,int top,int bottom) {
        var sample=Component.empty().append(Component.translatable("entity.minecraft.zombie"));
        Arrays.stream(MobAffix.values()).limit(SAMPLE_AFFIXES).forEach(affix->sample.append(affix.tag()));
        var shown=AffixNameplateClient.shorten(sample,mode,maxAffixes);
        var lines=font.width(shown)>maxWidth?AffixNameplateClient.wrap(shown,font,maxWidth):java.util.List.<Component>of(shown);
        g.drawCenteredString(font,Component.translatable("screen.primordial.settings.preview"),centerX,top,0xA0A0A0);
        int room=Math.max(1,(bottom-(top+14))/10);
        if(lines.size()>room)lines=java.util.stream.Stream.concat(lines.stream().limit(room-1),java.util.stream.Stream.of(Component.literal("…"))).toList();
        for(int i=0;i<lines.size();i++){
            var line=lines.get(i);int w=font.width(line);int y=top+14+i*10;
            g.fill(centerX-w/2-1,y-1,centerX+w/2+1,y+9,0x40000000);
            g.drawString(font,line,centerX-w/2,y,0xFFFFFF,false);
        }
    }

    /** saves on any close (Done or Escape), as the game's own option screens do */
    @Override public void onClose() {
        try{
            AffixClientConfig.NAMEPLATE.set(mode);
            AffixClientConfig.MAX_AFFIXES.set(maxAffixes);
            AffixClientConfig.MAX_WIDTH.set(maxWidth);
            AffixClientConfig.DAMAGE_PARTICLES.set(particles);
            AffixClientConfig.DAMAGE_SOUNDS.set(sounds);
            AffixClientConfig.BOSS_BARS.set(bossBars);
            AffixClientConfig.CLOUD_SEA.set(cloudSea);
            AffixClientConfig.BOSS_MUSIC_VOLUME.set(musicVolume);
            AffixClientConfig.SPEC.save();
            ClientPrefs.send();
        }catch(IllegalStateException notLoaded){
            com.mojang.logging.LogUtils.getLogger().warn("Primordial client settings not saved: config not loaded yet");
        }
        minecraft.setScreen(parent);
    }

    /** a whole-number slider from min to max */
    private abstract static class Slider extends AbstractSliderButton {
        private final String key;private final int min,max;
        Slider(int x,int y,String key,int min,int max,int value) {
            super(x,y,150,20,Component.empty(),(double)(value-min)/(max-min));
            this.key=key;this.min=min;this.max=max;updateMessage();
        }
        int current() {return min+(int)Math.round(value*(max-min));}
        abstract void set(int value);
        @Override protected void updateMessage() {setMessage(Component.translatable(key,current()));}
        @Override protected void applyValue() {set(current());}
    }
}
