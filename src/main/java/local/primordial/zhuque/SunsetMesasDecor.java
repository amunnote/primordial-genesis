package local.primordial.zhuque;

import java.util.Random;
import local.primordial.land.LandSkin;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;

/** Dresses the Vermilion Bird's mesas: the banded beds on every cliff, slope and tower, and the one giant wutong with the old nest in its fork. */
final class SunsetMesasDecor {
    private SunsetMesasDecor() {}
    private static final BlockState[] BEDS={Blocks.RED_TERRACOTTA.defaultBlockState(),Blocks.ORANGE_TERRACOTTA.defaultBlockState(),Blocks.SMOOTH_RED_SANDSTONE.defaultBlockState(),Blocks.YELLOW_TERRACOTTA.defaultBlockState(),
        Blocks.WHITE_TERRACOTTA.defaultBlockState(),Blocks.BROWN_TERRACOTTA.defaultBlockState(),Blocks.TERRACOTTA.defaultBlockState()};
    static BlockState rock(SunsetMesas land,int x,int y,int z) {return BEDS[land.bed(x,y,z)];}

    static void dress(WorldGenLevel level,ChunkAccess chunk,SunsetMesas land) {
        int minX=chunk.getPos().getMinBlockX(),minZ=chunk.getPos().getMinBlockZ();
        LandSkin.lay(chunk,land,land.court?land.floor()-24:SunsetMesas.FLOOR-6,(x,y,z,deep,c,was)->{
            if(land.court)return y>land.floor()+8||deep>3||was.is(Blocks.STONE)?rock(land,x,y,z):null;
            if(c.rock()&&y>c.ground())return rock(land,x,y,z);
            // the bare slopes show their stripes; elsewhere turf and sand lie on the flats, up to the brink
            boolean bare=c.sheer()>=2&&land.slope(x,z)>0.35&&land.patch(x/14.0+70,z/14.0)>-0.55;
            if(!bare&&deep==1&&c.turf(3)&&!was.is(Blocks.RED_SANDSTONE)&&!was.is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD))return null;
            if(!bare&&deep<=3&&c.sheer()<=3)return null;
            return rock(land,x,y,z);
        });
        if(land.tree!=null)tree(level,land,land.tree,minX,minZ);
    }

    // ------------------------------------------------------------------ the giant wutong
    private static void tree(WorldGenLevel level,SunsetMesas land,GreatWutong t,int minX,int minZ) {
        if(t.x+GreatWutong.REACH<minX||t.x-GreatWutong.REACH>minX+15||t.z+GreatWutong.REACH<minZ||t.z-GreatWutong.REACH>minZ+15)return;
        var log=ZhuqueContent.LOG.get().defaultBlockState();var leaf=ZhuqueContent.LEAVES.get().defaultBlockState().setValue(LeavesBlock.PERSISTENT,true).setValue(LeavesBlock.DISTANCE,1);
        var axes=new Direction.Axis[]{Direction.Axis.X,Direction.Axis.Y,Direction.Axis.Z};var at=new BlockPos.MutableBlockPos();
        // the limbs first: leaves only fill what is left
        for(var l:t.limbs){
            if(!l.touches(minX,minZ,15))continue;
            var wood=log.setValue(RotatedPillarBlock.AXIS,axes[l.axis()]);
            double w=Math.max(l.thick(),l.end())+1;
            int x0=Math.max(minX,(int)Math.floor(Math.min(l.x(),l.toX())-w)),x1=Math.min(minX+15,(int)Math.ceil(Math.max(l.x(),l.toX())+w));
            int z0=Math.max(minZ,(int)Math.floor(Math.min(l.z(),l.toZ())-w)),z1=Math.min(minZ+15,(int)Math.ceil(Math.max(l.z(),l.toZ())+w));
            for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++)for(int y=(int)Math.floor(l.low());y<=l.high();y++)
                if(l.depth(x+0.5,y+0.5,z+0.5)>0)level.setBlock(at.set(x,y,z),wood,2);
        }
        for(int x=Math.max(minX,t.x-26);x<=Math.min(minX+15,t.x+26);x++)for(int z=Math.max(minZ,t.z-26);z<=Math.min(minZ+15,t.z+26);z++)for(int y=t.foot-5;y<=t.foot+GreatWutong.FORK+10;y++){
            int nest=t.nest(x,y,z);
            if(nest!=0){nest(level,land,t,at.set(x,y,z),nest);continue;}
            int bole=t.bole(x,y,z);if(bole==0)continue;
            at.set(x,y,z);
            if(bole==3)level.setBlock(at,Blocks.AIR.defaultBlockState(),2);
            else if(y>t.foot||level.getBlockState(at).isAir()||y>t.foot-3)level.setBlock(at,bole==2&&y==t.foot+(int)Math.floor(t.stair(x-t.x,z-t.z,y-t.foot-1.5))?Blocks.STRIPPED_ACACIA_WOOD.defaultBlockState():log,2);
        }
        for(var c:t.crowns){
            int x0=Math.max(minX,(int)Math.floor(c.x()-c.wide())),x1=Math.min(minX+15,(int)Math.ceil(c.x()+c.wide())),z0=Math.max(minZ,(int)Math.floor(c.z()-c.wide())),z1=Math.min(minZ+15,(int)Math.ceil(c.z()+c.wide()));
            for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++){
                boolean under=true;
                for(int y=(int)Math.floor(c.y()-c.tall()*0.55);y<=c.y()+c.tall();y++){
                    double s=c.share(x+0.5,y+0.5,z+0.5)+0.16*land.grain(x/4.0,y/4.0,z/4.0);if(s>1)continue;
                    long roll=land.mix(x*31L+y,z*17L)%100;
                    // open inside, so that the limbs show and light comes through
                    if(s<0.34&&roll<72||s>0.8&&roll<18)continue;
                    if(!level.isEmptyBlock(at.set(x,y,z))||t.bole(x,y,z)==3||t.nest(x,y,z)!=0)continue;
                    level.setBlock(at,leaf,2);
                    if(under&&s>0.35){   // sprays hanging from the underside, here and there a glowing seed-head
                        under=false;
                        if(roll<9)for(int k=1;k<=1+roll%5&&level.isEmptyBlock(at.set(x,y-k,z));k++)level.setBlock(at,leaf,2);
                        else if(roll>=97)level.setBlock(at.set(x,y,z),Blocks.SHROOMLIGHT.defaultBlockState(),2);
                    }
                }
            }
        }
        ground(level,land,t,minX,minZ);
    }
    /** what the great bird left: a bowl of roots with embers, and a chest in the middle */
    private static void nest(WorldGenLevel level,SunsetMesas land,GreatWutong t,BlockPos at,int part) {
        long roll=land.mix(at.getX()*5L+at.getY(),at.getZ()*3L)%100;int dx=at.getX()-t.x,dz=at.getZ()-t.z,up=at.getY()-t.foot-GreatWutong.FORK;
        if(part==1){
            boolean floor=up<=0&&dx*dx+dz*dz<41;
            level.setBlock(at,(floor?roll<14?Blocks.MAGMA_BLOCK:roll<30?Blocks.GILDED_BLACKSTONE:roll<60?Blocks.PACKED_MUD:Blocks.MUDDY_MANGROVE_ROOTS:roll<22?Blocks.MUDDY_MANGROVE_ROOTS:roll<30?Blocks.SHROOMLIGHT:Blocks.MANGROVE_ROOTS).defaultBlockState(),2);
            return;
        }
        level.setBlock(at,Blocks.AIR.defaultBlockState(),2);
        if(up!=1)return;
        if(dx==0&&dz==0){
            level.setBlock(at.below(),Blocks.GILDED_BLACKSTONE.defaultBlockState(),2);level.setBlock(at,Blocks.CHEST.defaultBlockState(),2);
            RandomizableContainerBlockEntity.setLootTable(level,RandomSource.create(land.seed()),at,new ResourceLocation(local.primordial.Primordial.ID,"chests/guardian_fire_altar"));
        }else if(Math.abs(dx)==3&&Math.abs(dz)==3)level.setBlock(at,Blocks.CAMPFIRE.defaultBlockState(),2);
    }
    /** fallen leaves under the tree, thicker toward the trunk */
    private static void ground(WorldGenLevel level,SunsetMesas land,GreatWutong t,int minX,int minZ) {
        var r=new Random(land.mix(minX*11L,minZ*5L));
        for(int n=0;n<26;n++){
            int x=minX+r.nextInt(16),z=minZ+r.nextInt(16);double far=Math.hypot(x-t.x,z-t.z);boolean high=r.nextInt(5)==0;
            if(far<14||far>72||r.nextDouble()*72<far*0.8)continue;
            var p=LandSkin.standing(level,x,t.foot+6,z,12);if(p==null||!level.isEmptyBlock(p)||!level.getBlockState(p.below()).is(net.minecraft.tags.BlockTags.DIRT)&&!level.getBlockState(p.below()).is(net.minecraft.tags.BlockTags.TERRACOTTA))continue;
            if(high)level.setBlock(p,ZhuqueContent.LEAVES.get().defaultBlockState().setValue(LeavesBlock.PERSISTENT,true),2);
            else level.setBlock(p.below(),(r.nextBoolean()?Blocks.COARSE_DIRT:Blocks.RED_SAND).defaultBlockState(),2);
        }
    }
}
