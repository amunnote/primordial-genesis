package local.primordial.qinglong;

import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.Fluids;

/**
 * Dresses the cloud peaks, one chunk at a time, before that chunk's trees and ruins: courses of rock, moss and grass on
 * the pillars, pines on their crowns, vines and falls down their sides, and hanging bridges between them.
 * Everything is worked out from the land's shape, so each chunk lays its own slice and they meet without a seam.
 * Only a pine or a vine may reach into a neighbour.
 */
public final class CloudPeaksDecor {
    private CloudPeaksDecor() {}


    public static void decorate(WorldGenLevel level,ChunkAccess chunk,CloudPeaks land) {
        int minX=chunk.getPos().getMinBlockX(),minZ=chunk.getPos().getMinBlockZ();
        var pillars=land.pillars(minX,minZ,16);
        skin(chunk,land,pillars,minX,minZ);
        bridges(level,land,minX,minZ);
        for(var p:pillars){
            falls(level,land,p,minX,minZ);
            vines(level,land,p,minX,minZ);
            pines(level,land,p,minX,minZ);
        }
        summit(level,land,minX,minZ);
    }

    // ------------------------------------------------------------------ the rock
    private static final BlockState GRASS=Blocks.GRASS_BLOCK.defaultBlockState(),DIRT=Blocks.DIRT.defaultBlockState(),MOSS=Blocks.MOSS_BLOCK.defaultBlockState(),STONE=Blocks.STONE.defaultBlockState();
    /** the courses, the same height all over a land, as rock is laid down */
    private static BlockState course(CloudPeaks land,int y) {
        long h=land.mix(Math.floorDiv(y,3)*31L,7)%100;
        // broad beds of three to nine blocks: a bed goes on into the next slice half the time
        if((land.mix(Math.floorDiv(y,3)*17L,3)&1)==0)h=land.mix((Math.floorDiv(y,3)-1)*31L,7)%100;
        return h<44?STONE:h<58?Blocks.ANDESITE.defaultBlockState():h<72?Blocks.TUFF.defaultBlockState():h<88?Blocks.CALCITE.defaultBlockState()
            :h<94?QinglongContent.CLOUDROCK.get().defaultBlockState():Blocks.MOSSY_COBBLESTONE.defaultBlockState();
    }
    private static boolean rock(BlockState s) {return s.is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD)||s.is(net.minecraft.tags.BlockTags.DIRT)||s.is(Blocks.CALCITE);}
    private static void skin(ChunkAccess chunk,CloudPeaks land,java.util.List<CloudPeaks.Pillar> pillars,int minX,int minZ) {
        for(int dx=0;dx<16;dx++)for(int dz=0;dz<16;dz++){
            int x=minX+dx,z=minZ+dz,top=0;
            for(var p:pillars){double fx=x-p.x(),fz=z-p.z(),r=p.reach();if(fx*fx+fz*fz<r*r&&p.top()>top)top=p.top();}
            int ground=land.court?land.floor:(int)land.ground(x,z);
            if(top==0){if(!land.court)floor(chunk,land,x,z,ground);continue;}
            int wave=(int)Math.round(3.5*land.patch(x/70.0,z/70.0)),deep=0,open=2;double streak=land.patch(x/7.0+90,z/7.0);
            for(int y=top+1;y>ground-3;y--){
                var section=chunk.getSection(chunk.getSectionIndex(y));int sy=y&15;var was=section.getBlockState(dx,sy,dz);
                if(!rock(was)){if(deep>0)open=0;deep=0;open++;continue;}
                deep++;
                BlockState now;
                // turf on the crown and on the broader ledges; soil only where no cliff would show it
                if(deep==1&&y<=ground+2)now=land.court?was:GRASS;
                else if(deep==1&&open>=2&&(land.patch(x/9.0-60,z/9.0+y/6.0)>-0.15||crown(land,pillars,x,y,z,0)))now=GRASS;
                else if(deep<=3&&(y<=ground+2&&y>ground||crown(land,pillars,x,y,z,2.5)))now=DIRT;
                else if(y<=ground)break;
                else if(streak>0.2&&deep<5+streak*22&&land.grain(x/3.0,y/9.0,z/3.0)>-0.35)now=MOSS;
                else now=course(land,y+wave);
                if(now!=was)section.setBlockState(dx,sy,dz,now,false);
            }
        }
    }
    /** near the top of some pillar here, and this deep in its stone */
    private static boolean crown(CloudPeaks land,java.util.List<CloudPeaks.Pillar> pillars,int x,int y,int z,double deep) {
        for(var p:pillars)if(y>p.top()-9&&y<=p.top()&&land.stone(p,x,y,z)>deep)return true;
        return false;
    }
    /** under the clouds: moss and leaf mould in drifts */
    private static void floor(ChunkAccess chunk,CloudPeaks land,int x,int z,int ground) {
        double drift=land.patch(x/24.0+300,z/24.0);
        if(drift<0.38&&drift>-0.5)return;
        int y=chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG,x,z);
        if(Math.abs(y-ground)>3)return;
        var section=chunk.getSection(chunk.getSectionIndex(y));
        if(section.getBlockState(x&15,y&15,z&15).is(Blocks.GRASS_BLOCK))section.setBlockState(x&15,y&15,z&15,drift>0?MOSS:Blocks.PODZOL.defaultBlockState(),false);
    }

    // ------------------------------------------------------------------ the bridges
    private static void bridges(WorldGenLevel level,CloudPeaks land,int minX,int minZ) {
        for(int cx=Math.floorDiv(minX,CloudPeaks.CELL)-2;cx<=Math.floorDiv(minX+15,CloudPeaks.CELL)+1;cx++)
            for(int cz=Math.floorDiv(minZ,CloudPeaks.CELL)-2;cz<=Math.floorDiv(minZ+15,CloudPeaks.CELL)+2;cz++)
                for(var bridge:land.bridges(cx,cz))bridge(level,land,bridge,minX,minZ);
    }
    private static void bridge(WorldGenLevel level,CloudPeaks land,CloudPeaks.Bridge b,int minX,int minZ) {
        double length=b.length(),ux=(b.endX()-b.startX())/length,uz=(b.endZ()-b.startZ())/length;
        int x0=Math.max(minX,(int)Math.floor(Math.min(b.startX(),b.endX()))-4),x1=Math.min(minX+15,(int)Math.ceil(Math.max(b.startX(),b.endX()))+4);
        int z0=Math.max(minZ,(int)Math.floor(Math.min(b.startZ(),b.endZ()))-4),z1=Math.min(minZ+15,(int)Math.ceil(Math.max(b.startZ(),b.endZ()))+4);
        var at=new BlockPos.MutableBlockPos();
        for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++){
            double along=(x-b.startX())*ux+(z-b.startZ())*uz,side=Math.abs(-(x-b.startX())*uz+(z-b.startZ())*ux);
            if(along<0||along>length||side>2.6)continue;
            double height=b.height(along/length)+1;int y=(int)Math.floor(height);long roll=land.mix(x*7L,z*5L+y)%100;
            at.set(x,y,z);
            if(!level.isEmptyBlock(at))continue;   // the pillar's own crown is higher here
            if(side<1.6){
                if(roll<4)continue;   // a plank gone
                var plank=roll<70?Blocks.DARK_OAK_SLAB:Blocks.SPRUCE_SLAB;
                level.setBlock(at,plank.defaultBlockState().setValue(SlabBlock.TYPE,height-y>=0.5?SlabType.TOP:SlabType.BOTTOM),2);
                if(roll%5==0&&level.isEmptyBlock(at.below())&&height-y<0.5)level.setBlock(at.below(),Blocks.HANGING_ROOTS.defaultBlockState(),2);
                for(int k=1;k<=3;k++){var s=level.getBlockState(at.set(x,y+k,z));if(!s.isAir()&&rock(s))level.setBlock(at,Blocks.AIR.defaultBlockState(),2);}
            }else{
                // a rail of living vine
                var leaf=(roll<25?Blocks.FLOWERING_AZALEA_LEAVES:Blocks.AZALEA_LEAVES).defaultBlockState().setValue(LeavesBlock.PERSISTENT,true);
                level.setBlock(at,leaf,2);
                if(roll>=55&&level.isEmptyBlock(at.above()))level.setBlock(at.above(),leaf,2);
                if(roll%3==0)for(int k=1;k<=2+roll%4&&level.isEmptyBlock(at.set(x,y-k,z));k++)
                    level.setBlock(at,(k==2+roll%4?Blocks.CAVE_VINES:Blocks.CAVE_VINES_PLANT).defaultBlockState().setValue(CaveVines.BERRIES,(roll+k)%5==0),2);
            }
        }
    }

    // ------------------------------------------------------------------ what grows on the pillars
    /** from the open air toward the axis at this height: the last free block before the stone, or null */
    private static BlockPos face(WorldGenLevel level,CloudPeaks.Pillar p,double angle,int y,int minX,int minZ) {
        double c=Math.cos(angle),s=Math.sin(angle);BlockPos last=null;
        for(double far=p.reach();far>1;far-=0.7){
            int x=(int)Math.floor(p.x()+c*far),z=(int)Math.floor(p.z()+s*far);
            if(x>>4<(minX>>4)-1||x>>4>(minX>>4)+1||z>>4<(minZ>>4)-1||z>>4>(minZ>>4)+1)return null;   // out of this chunk's sight
            var at=new BlockPos(x,y,z);
            if(!level.isEmptyBlock(at))return last;
            last=at;
        }
        return null;
    }
    private static boolean mine(BlockPos p,int minX,int minZ) {return p!=null&&p.getX()>>4==minX>>4&&p.getZ()>>4==minZ>>4;}
    private static void vines(WorldGenLevel level,CloudPeaks land,CloudPeaks.Pillar p,int minX,int minZ) {
        var r=new Random(land.mix(p.x(),p.z()));int count=(int)(p.radius()*p.stretch()*2.2);
        for(int i=0;i<count;i++){
            double a=r.nextDouble()*Math.PI*2;int y=p.top()-2-(int)((p.top()-p.foot()-14)*r.nextDouble()*r.nextDouble()),length=4+r.nextInt(12);
            var at=face(level,p,a,y,minX,minZ);if(!mine(at,minX,minZ))continue;
            for(var dir:Direction.Plane.HORIZONTAL)if(level.getBlockState(at.relative(dir)).isFaceSturdy(level,at.relative(dir),dir.getOpposite())){
                var vine=Blocks.VINE.defaultBlockState().setValue(VineBlock.getPropertyForFace(dir),true);
                for(int k=0;k<length&&level.isEmptyBlock(at.below(k));k++)level.setBlock(at.below(k),vine,2);
                break;
            }
        }
    }
    private static void falls(WorldGenLevel level,CloudPeaks land,CloudPeaks.Pillar p,int minX,int minZ) {
        long h=land.mix(p.z()*3L,p.x());
        if(p.great()?false:h%7!=0||p.radius()<8||p.top()<land.clouds()+20)return;
        double a=(h>>>8&1023)/1023.0*Math.PI*2;int y=p.top()-7-(int)(h>>>20&7);
        var out=face(level,p,a,y,minX,minZ);if(!mine(out,minX,minZ))return;
        // a spring in the rock face, open on one side
        for(var dir:Direction.Plane.HORIZONTAL){
            var in=out.relative(dir);if(level.isEmptyBlock(in)||in.getX()>>4!=minX>>4||in.getZ()>>4!=minZ>>4)continue;
            int open=0;for(var d:Direction.values())if(d!=Direction.UP&&level.isEmptyBlock(in.relative(d)))open++;
            if(open!=1)continue;
            level.setBlock(in,Blocks.WATER.defaultBlockState(),2);level.scheduleTick(in,Fluids.WATER,0);return;
        }
    }
    private static void pines(WorldGenLevel level,CloudPeaks land,CloudPeaks.Pillar p,int minX,int minZ) {
        var r=new Random(land.mix(p.x()*5L,p.z()*3L));int count=p.great()?9:Math.max(1,(int)Math.round(p.radius()*p.radius()*p.stretch()/42));
        for(int i=0;i<count;i++){
            double a=r.nextDouble()*Math.PI*2,share=(p.great()?0.45:0.15)+0.55*Math.sqrt(r.nextDouble());long own=r.nextLong();
            double far=p.rim(Math.cos(a),Math.sin(a))*(p.great()?0.64:0.72)*share;
            int x=(int)Math.floor(p.x()+Math.cos(a)*far),z=(int)Math.floor(p.z()+Math.sin(a)*far);
            if(x>>4!=minX>>4||z>>4!=minZ>>4)continue;
            var at=new BlockPos.MutableBlockPos(x,p.top()+2,z);
            while(at.getY()>p.top()-14&&level.isEmptyBlock(at))at.move(Direction.DOWN);
            if(level.getBlockState(at).is(net.minecraft.tags.BlockTags.DIRT))pine(level,at.immutable().above(),a,new Random(own));
        }
    }
    /** a cliff pine: a trunk leaning out, and flat trays of needles */
    public static void pine(WorldGenLevel level,BlockPos foot,double lean,Random r) {
        int height=5+r.nextInt(6);double out=1.2+r.nextDouble()*2.6,c=Math.cos(lean),s=Math.sin(lean);
        for(int y=0;y<=height+1;y++)if(!free(level,foot.above(y)))return;
        var log=Blocks.SPRUCE_LOG.defaultBlockState();var at=foot;BlockPos before=null;
        for(int y=0;y<=height;y++){
            double t=(double)y/height;at=foot.offset((int)Math.round(c*out*t*t),y,(int)Math.round(s*out*t*t));
            if(free(level,at))level.setBlock(at,log,2);
            if(before!=null&&before.getX()!=at.getX()&&before.getZ()!=at.getZ()){var link=new BlockPos(at.getX(),before.getY(),before.getZ());if(free(level,link))level.setBlock(link,log,2);}
            before=at;
        }
        tray(level,at.above(),2+r.nextInt(2),r);tray(level,at.above(2),1,r);
        // one or two boughs lower down, to either side
        int boughs=1+r.nextInt(2);
        for(int k=0;k<boughs;k++){
            int y=height-2-k*2-r.nextInt(2);if(y<2)break;
            double t=(double)y/height,b=lean+(k%2==0?1:-1)*(0.8+r.nextDouble()*0.9);int reach=2+r.nextInt(2);
            var from=foot.offset((int)Math.round(c*out*t*t),y,(int)Math.round(s*out*t*t));
            for(int n=1;n<=reach;n++){var bough=from.offset((int)Math.round(Math.cos(b)*n),0,(int)Math.round(Math.sin(b)*n));
                if(free(level,bough))level.setBlock(bough,log.setValue(RotatedPillarBlock.AXIS,Math.abs(Math.cos(b))>0.7?Direction.Axis.X:Direction.Axis.Z),2);
                if(n==reach)tray(level,bough.above(),2,r);}
        }
    }
    private static boolean free(WorldGenLevel level,BlockPos p) {var s=level.getBlockState(p);return s.isAir()||s.canBeReplaced()&&s.getFluidState().isEmpty()||s.is(net.minecraft.tags.BlockTags.LEAVES);}
    private static void tray(WorldGenLevel level,BlockPos middle,int radius,Random r) {
        var leaf=Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true);
        for(int x=-radius;x<=radius;x++)for(int z=-radius;z<=radius;z++){
            if(x*x+z*z>radius*radius+1||(x*x+z*z>radius*radius-1&&r.nextInt(3)==0))continue;
            var p=middle.offset(x,0,z);if(level.isEmptyBlock(p))level.setBlock(p,leaf,2);
        }
    }

    // ------------------------------------------------------------------ the crown of the great pillar
    private static void summit(WorldGenLevel level,CloudPeaks land,int minX,int minZ) {
        var p=land.great();if(p==null)return;
        for(int x=Math.max(minX,p.x()-4);x<=Math.min(minX+15,p.x()+4);x++)for(int z=Math.max(minZ,p.z()-4);z<=Math.min(minZ+15,p.z()+4);z++){
            int dx=x-p.x(),dz=z-p.z(),far=dx*dx+dz*dz;if(far>18)continue;
            var at=new BlockPos(x,p.top(),z);
            for(int k=1;k<=4;k++)level.setBlock(at.above(k),Blocks.AIR.defaultBlockState(),2);
            for(int k=1;k<=3;k++)level.setBlock(at.below(k),Blocks.CALCITE.defaultBlockState(),2);
            level.setBlock(at,far>10?Blocks.CALCITE.defaultBlockState():QinglongContent.CLOUDROCK.get().defaultBlockState(),2);
            if(Math.abs(dx)==3&&Math.abs(dz)==3)continue;
            if(far==9){level.setBlock(at.above(),Blocks.OXIDIZED_CUT_COPPER.defaultBlockState(),2);level.setBlock(at.above(2),Blocks.OXIDIZED_CUT_COPPER.defaultBlockState(),2);level.setBlock(at.above(3),Blocks.LIGHTNING_ROD.defaultBlockState(),2);}
            if(far==0){
                level.setBlock(at,Blocks.SEA_LANTERN.defaultBlockState(),2);
                level.setBlock(at.above(),Blocks.CHEST.defaultBlockState(),2);
                RandomizableContainerBlockEntity.setLootTable(level,RandomSource.create(land.seed()),at.above(),new ResourceLocation(local.primordial.Primordial.ID,"chests/guardian_thunder_altar"));
            }
        }
    }
}
