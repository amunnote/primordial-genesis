package local.primordial.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import java.util.Map;
import local.primordial.Primordial;
import local.primordial.boss.SinBoss;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/**
 * Separate meshes in the owner's bind space. Capture each socket after GeckoLib poses the bone, then
 * draw its accessory and glow pass using the same transform. Resolve the current baked model after resource reloads.
 * Envy's copied item is rendered on right_item in place of the dagger.
 */
public class LordAttachments<T extends SinBoss> extends GeoRenderLayer<T> {
    private record Part(String bone,String model) {}
    private static final Map<String,List<Part>> PARTS=Map.of(
        "pride_lord",List.of(new Part("halo","pride_blades")),
        "wrath_lord",List.of(new Part("right_hand","wrath_claw_right"),new Part("left_hand","wrath_claw_left")),
        "envy_lord",List.of(new Part("weapon","envy_dagger")),
        "greed_lord",List.of(new Part("mount","greed_mount"),new Part("weapon","greed_lance")),
        "lust_lord",List.of(new Part("weapon","lust_sceptre")),
        "gluttony_lord",List.of(new Part("weapon","gluttony_lance")),
        "sloth_lord",List.of(new Part("weapon","sloth_greatsword")));

    // One or two slots per renderer. Reuse the matrix storage, never the pose of a previous entity.
    private static final class Slot {
        final Part part;
        final ResourceLocation geometry,texture,stone,glow;
        final Matrix4f position=new Matrix4f();
        final Matrix3f normal=new Matrix3f();
        boolean ready;
        Slot(Part part){
            this.part=part;
            String path="textures/entity/"+part.model();
            geometry=new ResourceLocation(Primordial.ID,"geo/entity/"+part.model()+".geo.json");
            texture=new ResourceLocation(Primordial.ID,path+".png");
            stone=new ResourceLocation(Primordial.ID,path+"_statue.png");
            glow=new ResourceLocation(Primordial.ID,path+"_glowmask.png");
        }
    }
    private final Slot[] slots;
    private MountRig mount;
    static boolean hasParts(String id){return PARTS.containsKey(id);}
    public LordAttachments(GeoRenderer<T> renderer,String id) {
        super(renderer);
        slots=PARTS.get(id).stream().map(Slot::new).toArray(Slot[]::new);
    }

    @Override public void renderForBone(PoseStack pose,T lord,GeoBone bone,RenderType type,MultiBufferSource buffers,VertexConsumer buffer,float partialTick,int light,int overlay) {
        for(var slot:slots)if(slot.part.bone().equals(bone.getName())){
            slot.position.set(pose.last().pose());
            slot.normal.set(pose.last().normal());
            slot.ready=true;
        }
    }

    @Override public void render(PoseStack pose,T lord,BakedGeoModel model,RenderType type,MultiBufferSource buffers,VertexConsumer buffer,float partialTick,int light,int overlay) {
        for(var slot:slots){
            if(!slot.ready)continue;
            slot.ready=false;
            if(slot.part.model().equals("envy_dagger")&&!lord.getMainHandItem().isEmpty())continue;
            var baked=GeckoLibCache.getBakedModels().get(slot.geometry);
            if(baked==null)continue;
            if(slot.part.model().equals("greed_mount")){
                if(mount==null||mount.model!=baked)mount=new MountRig(baked);
                mount.pose(lord,partialTick);
            }
            pose.pushPose();
            try{
                pose.last().pose().set(slot.position);
                pose.last().normal().set(slot.normal);
                draw(pose,lord,baked,RenderType.entityCutoutNoCull(lord.statue?slot.stone:slot.texture),buffers,partialTick,light,overlay);
                if(!lord.statue)draw(pose,lord,baked,RenderType.eyes(slot.glow),buffers,partialTick,0xF000F0,overlay);
            }finally{pose.popPose();}
        }
    }
    private void draw(PoseStack pose,T lord,BakedGeoModel baked,RenderType type,MultiBufferSource buffers,float partialTick,int light,int overlay) {
        var consumer=buffers.getBuffer(type);
        for(var bone:baked.topLevelBones())getRenderer().renderRecursively(pose,lord,bone,type,buffers,consumer,true,partialTick,light,overlay,1,1,1,1);
    }
    /** Resolve a leg once per baked model. The knee bends as the hoof leaves the ground. */
    private record Leg(GeoBone upper,GeoBone lower) {
        Leg(BakedGeoModel model,String name){
            this(model.getBone(name).orElse(null),model.getBone(name+"_low").orElse(null));
        }
        void stride(float angle,float speed){
            turn(upper,angle,0);
            turn(lower,Math.max(0,-angle)*0.8F+0.1F*speed,0);
        }
    }
    private static final class MountRig {
        final BakedGeoModel model;
        final Leg frontRight,frontLeft,backRight,backLeft;
        final GeoBone neck,head,jaw,tail;
        MountRig(BakedGeoModel model){
            this.model=model;
            frontRight=new Leg(model,"mount_front_right");
            frontLeft=new Leg(model,"mount_front_left");
            backRight=new Leg(model,"mount_back_right");
            backLeft=new Leg(model,"mount_back_left");
            neck=model.getBone("mount_neck").orElse(null);
            head=model.getBone("mount_head").orElse(null);
            jaw=model.getBone("mount_jaw").orElse(null);
            tail=model.getBone("mount_tail").orElse(null);
        }
        // The same baked model can serve a statue and a live rider in one frame. Set every channel each time.
        void pose(SinBoss lord,float partialTick){
            boolean rest=lord.statue||lord.dormant();
            float stride=rest?0:lord.walkAnimation.position(partialTick);
            float speed=rest?0:Math.min(1,lord.walkAnimation.speed(partialTick)*1.6F);
            float time=lord.statue?0:lord.tickCount+partialTick;
            float swing=Mth.sin(stride*0.7F)*0.9F*speed;
            frontRight.stride(swing,speed);
            backLeft.stride(swing,speed);
            frontLeft.stride(-swing,speed);
            backRight.stride(-swing,speed);
            float breathe=rest?0:Mth.sin(time*0.08F)*0.04F;
            turn(neck,-5*Mth.DEG_TO_RAD+breathe+Mth.sin(stride*1.4F)*0.12F*speed,0);
            turn(head,rest?0.5F:Mth.sin(time*0.05F)*0.05F,rest?0:Mth.sin(time*0.03F)*0.12F);
            turn(jaw,rest?0:Math.max(0,Mth.sin(time*0.06F))*0.15F+speed*0.25F,0);
            turn(tail,30*Mth.DEG_TO_RAD+Mth.sin(time*0.1F)*0.1F,Mth.sin(time*0.13F)*0.35F+Mth.sin(stride)*0.3F*speed);
        }
    }
    private static void turn(GeoBone bone,float x,float y) {
        // GeckoLib uses the opposite signs to Bedrock on x and y.
        if(bone!=null){bone.setRotX(-x);bone.setRotY(-y);}
    }
}
