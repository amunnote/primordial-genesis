package local.primordial.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.List;
import local.primordial.Primordial;
import local.primordial.affix.AffixClientConfig;
import local.primordial.qinglong.CloudCover;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;
import net.minecraft.world.level.material.FogType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * The sea of clouds over the Azure Dragon's lands, and the haze under it. The server says where the lands lie
 * (CloudCover); the clouds are drawn here only, in blocks of eight like the game's own, and drift slowly east. There is
 * nothing of them in the world itself. The player can turn them off (primordial-client.toml, or the settings screen).
 */
@Mod.EventBusSubscriber(modid=Primordial.ID,value=Dist.CLIENT)
public final class CloudSeaClient {
    private static final int CELL=8;
    /** blocks a tick */
    private static final double DRIFT=0.02;
    private static final SimplexNoise SHAPE=new SimplexNoise(new LegacyRandomSource(20261222L));
    private static List<CloudCover> lands=List.of();
    private static VertexBuffer mesh;
    private static boolean stale=true,empty=true;
    private static int builtX,builtY,builtZ,builtCells;
    private static long builtDrift;
    /** how deep in a land's haze the eye is, 0 to 1, following it over a second or so */
    private static float haze,mist;
    private CloudSeaClient() {}

    public static void receive(List<CloudCover> covers) {lands=List.copyOf(covers);stale=true;}
    @SubscribeEvent public static void left(ClientPlayerNetworkEvent.LoggingOut event) {lands=List.of();stale=true;haze=mist=0;}

    private static boolean on() {
        var mc=Minecraft.getInstance();
        return !lands.isEmpty()&&mc.level!=null&&mc.level.dimension()==Level.OVERWORLD&&AffixClientConfig.cloudSea();
    }

    /** whether the sea of clouds takes the place of the game's own clouds for an eye here */
    public static boolean over(double x,double z) {
        if(on())for(var land:lands)if(land.within(x,z)>20)return true;
        return false;
    }

    // ------------------------------------------------------------------ the clouds
    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES||!on())return;
        var mc=Minecraft.getInstance();var eye=event.getCamera().getPosition();
        double drift=(mc.level.getGameTime()%24000000L+event.getPartialTick())*DRIFT;long cells=(long)Math.floor(drift/CELL);
        int cx=Mth.floor(eye.x/CELL),cz=Mth.floor(eye.z/CELL),reach=Math.min(48,Math.max(12,mc.options.getEffectiveRenderDistance()*2));
        if(stale||mesh==null||Math.abs(cx-builtX)>2||Math.abs(cz-builtZ)>2||cells!=builtDrift||reach!=builtCells)build(cx,cz,cells,reach);
        if(empty)return;
        var tint=mc.level.getCloudColor(event.getPartialTick());
        var pose=event.getPoseStack();pose.pushPose();
        // the mesh is laid out from its own corner, so that numbers stay small far from spawn
        pose.translate(builtX*(double)CELL+(drift-cells*CELL)-eye.x,-eye.y,builtZ*(double)CELL-eye.z);
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,GlStateManager.SourceFactor.ONE,GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        RenderSystem.enableDepthTest();RenderSystem.depthMask(true);RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.setShaderColor((float)tint.x,(float)tint.y,(float)tint.z,1);
        mesh.bind();
        // first how near the clouds are, then their colour: only the nearest face of them shows
        RenderSystem.colorMask(false,false,false,false);
        mesh.drawWithShader(pose.last().pose(),event.getProjectionMatrix(),GameRenderer.getPositionColorShader());
        RenderSystem.colorMask(true,true,true,true);RenderSystem.depthFunc(515);
        mesh.drawWithShader(pose.last().pose(),event.getProjectionMatrix(),GameRenderer.getPositionColorShader());
        VertexBuffer.unbind();
        RenderSystem.setShaderColor(1,1,1,1);RenderSystem.enableCull();RenderSystem.disableBlend();RenderSystem.defaultBlendFunc();
        pose.popPose();
    }

    /** the thickness of the clouds over a cell, in steps; 0 for a gap */
    private static int thick(CloudCover land,double x,double z,double cloudX,double cloudZ) {
        double cover=land.cover(x,z);if(cover<=0)return 0;
        double n=0.62*SHAPE.getValue(cloudX/170,cloudZ/170)+0.38*SHAPE.getValue(cloudX/58+50,cloudZ/58)+0.16*SHAPE.getValue(cloudX/22,cloudZ/22+50);
        return Mth.clamp((int)Math.floor((n+0.62-1.5*(1-cover))*3.4),0,4);
    }
    private static void build(int cx,int cz,long cells,int reach) {
        builtX=cx;builtZ=cz;builtDrift=cells;builtCells=reach;stale=false;
        int size=reach*2+3;var steps=new byte[size*size];var level=new int[size*size];empty=true;
        for(int i=0;i<size;i++)for(int j=0;j<size;j++){
            double x=(cx-reach-1+i+0.5)*CELL,z=(cz-reach-1+j+0.5)*CELL;
            for(var land:lands){
                int t=thick(land,x,z,x-cells*(double)CELL,z);
                if(t>0){steps[i*size+j]=(byte)t;level[i*size+j]=land.height();empty=false;break;}
            }
        }
        if(empty)return;
        var buffer=new BufferBuilder(1<<18);buffer.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
        double far=reach*CELL;
        for(int i=1;i<size-1;i++)for(int j=1;j<size-1;j++){
            int t=steps[i*size+j];if(t==0)continue;
            int base=level[i*size+j];float x=(i-reach-1)*CELL,z=(j-reach-1)*CELL,top=top(base,t),low=low(base,t);
            quad(buffer,far,1F,0.93F,x,top,z,x,top,z+CELL,x+CELL,top,z+CELL,x+CELL,top,z);
            quad(buffer,far,0.70F,0.90F,x,low,z,x+CELL,low,z,x+CELL,low,z+CELL,x,low,z+CELL);
            side(buffer,far,0.90F,x,z,x,z+CELL,top,low,steps[(i-1)*size+j],base);
            side(buffer,far,0.90F,x+CELL,z,x+CELL,z+CELL,top,low,steps[(i+1)*size+j],base);
            side(buffer,far,0.82F,x,z,x+CELL,z,top,low,steps[i*size+j-1],base);
            side(buffer,far,0.82F,x,z+CELL,x+CELL,z+CELL,top,low,steps[i*size+j+1],base);
        }
        if(mesh==null)mesh=new VertexBuffer(VertexBuffer.Usage.DYNAMIC);
        mesh.bind();mesh.upload(buffer.end());VertexBuffer.unbind();
    }
    private static float top(int base,int t) {return base+t*2.5F;}
    private static float low(int base,int t) {return base-1-t*1.5F;}
    /** the parts of a cell's side that its neighbour does not cover */
    private static void side(BufferBuilder buffer,double far,float shade,float ax,float az,float bx,float bz,float top,float low,int beside,int base) {
        if(beside==0){wall(buffer,far,shade,ax,az,bx,bz,top,low);return;}
        float t=top(base,beside),l=low(base,beside);
        if(t<top)wall(buffer,far,shade,ax,az,bx,bz,top,t);
        if(l>low)wall(buffer,far,0.73F,ax,az,bx,bz,l,low);
    }
    private static void wall(BufferBuilder b,double far,float shade,float ax,float az,float bx,float bz,float top,float low) {
        quad(b,far,shade,0.92F,ax,top,az,bx,top,bz,bx,low,bz,ax,low,az);
    }
    private static void quad(BufferBuilder b,double far,float shade,float alpha,float... p) {
        for(int k=0;k<12;k+=3){
            // thinning out toward the edge of what is drawn
            double d=Math.sqrt(p[k]*p[k]+p[k+2]*p[k+2]),a=alpha*Mth.clamp((far*0.97-d)/(far*0.3),0,1);
            b.vertex(p[k],p[k+1],p[k+2]).color(shade,shade,Math.min(1,shade*1.02F),(float)a).endVertex();
        }
    }

    // ------------------------------------------------------------------ the haze
    @SubscribeEvent public static void fog(ViewportEvent.RenderFog event) {
        float under=0,within=0;
        if(on()&&event.getType()==FogType.NONE){
            var eye=event.getCamera().getPosition();
            for(var land:lands){
                double cover=land.cover(eye.x,eye.z);if(cover<=0)continue;
                double up=eye.y-land.height();
                under=(float)(cover*Mth.clamp((-up-2)/14,0,1)*Mth.clamp((eye.y-land.height()+95)/20,0,1));   // not far underground
                within=(float)(cover*(1-Mth.clamp((Math.abs(up-1)-2)/4,0,1)));
                break;
            }
        }
        haze+=(under-haze)*0.06F;mist+=(within-mist)*0.15F;
        if(haze<0.01F&&mist<0.01F||event.getType()!=FogType.NONE)return;
        float far=event.getFarPlaneDistance(),near=event.getNearPlaneDistance();
        far=Mth.lerp(haze,far,Math.min(far,170));near=Mth.lerp(haze,near,Math.min(near,12));
        far=Mth.lerp(mist,far,Math.min(far,22));near=Mth.lerp(mist,near,0);
        event.setFarPlaneDistance(far);event.setNearPlaneDistance(near);event.setCanceled(true);
    }
    @SubscribeEvent public static void fogColour(ViewportEvent.ComputeFogColor event) {
        if(!on()||haze<0.01F&&mist<0.01F||event.getCamera().getFluidInCamera()!=FogType.NONE)return;
        float r=event.getRed(),g=event.getGreen(),b=event.getBlue(),light=Math.max(r,Math.max(g,b));
        r=Mth.lerp(haze*0.85F,r,light*0.62F);g=Mth.lerp(haze*0.85F,g,light*0.74F);b=Mth.lerp(haze*0.85F,b,light*0.71F);
        float white=light*0.96F;r=Mth.lerp(mist,r,white);g=Mth.lerp(mist,g,white);b=Mth.lerp(mist,b,white);
        event.setRed(r);event.setGreen(g);event.setBlue(b);
    }
}
