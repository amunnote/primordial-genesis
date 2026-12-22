package local.primordial.baihu;

import java.util.Random;
import local.primordial.land.LandSkin;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkAccess;

/** Dresses the White Tiger's canyons: pale rock striped with dark on every cliff and blade, rubble on the canyons' floors, and the sword grave under the great blade. */
final class ClawCanyonsDecor {
    private ClawCanyonsDecor() {}
    private static final BlockState GRASS=Blocks.GRASS_BLOCK.defaultBlockState(),DIRT=Blocks.DIRT.defaultBlockState(),COARSE=Blocks.COARSE_DIRT.defaultBlockState(),GRAVEL=Blocks.GRAVEL.defaultBlockState(),TUFF=Blocks.TUFF.defaultBlockState();

    static BlockState rock(ClawCanyons land,int x,int y,int z) {
        return switch(land.bed(x,y,z)){
            case 1->BaihuContent.BLADESTONE.get().defaultBlockState();
            case 2->Blocks.DEEPSLATE.defaultBlockState();
            case 3->TUFF;
            default->Blocks.CALCITE.defaultBlockState();
        };
    }
    static void dress(WorldGenLevel level,ChunkAccess chunk,ClawCanyons land) {
        int minX=chunk.getPos().getMinBlockX(),minZ=chunk.getPos().getMinBlockZ();
        LandSkin.lay(chunk,land,land.court?land.floor()-24:ClawCanyons.FLOOR-6,(x,y,z,deep,c,was)->{
            if(land.court)return y>land.floor()+8||deep>3||was.is(Blocks.STONE)?rock(land,x,y,z):null;
            if(c.rock()&&y>c.ground()){
                // the bridges carry the plateau's own turf
                if(deep<=2&&land.spanned(x,y,z))return deep==1?land.patch(x/5.0,z/5.0)>0.3?COARSE:GRASS:DIRT;
                return rock(land,x,y,z);
            }
            double under=land.plateau(x,z)-y;
            if(under>16&&deep<=2&&c.sheer()<=5){   // the floor of a canyon
                double drift=land.patch(x/11.0+200,z/11.0);
                return drift>0.35?COARSE:drift>-0.1?GRAVEL:drift>-0.45?TUFF:rock(land,x,y,z);
            }
            if(deep<=3&&(was.is(net.minecraft.tags.BlockTags.DIRT)||was.is(Blocks.GRAVEL))&&(deep==1&&c.turf(4)&&under<16||c.sheer()<=4))return null;
            if(c.sheer()<=4&&under<16&&!was.is(BaihuContent.BLADESTONE.get()))return null;
            return rock(land,x,y,z);
        });
        rubble(level,land,minX,minZ);
        grave(level,land,minX,minZ);
    }
    /** boulders fallen to the canyons' floors */
    private static void rubble(WorldGenLevel level,ClawCanyons land,int minX,int minZ) {
        if(land.court)return;
        var r=new Random(land.mix(minX*3L,minZ*7L));
        for(int n=0;n<3;n++){
            int x=minX+2+r.nextInt(12),z=minZ+2+r.nextInt(12);double size=0.8+1.7*r.nextDouble()*r.nextDouble();
            if(!land.torn(x,z,20))continue;
            var at=LandSkin.standing(level,x,(int)land.ground(x,z)+4,z,10);if(at==null)continue;
            for(int dx=-2;dx<=2;dx++)for(int dy=-1;dy<=2;dy++)for(int dz=-2;dz<=2;dz++){
                var p=at.offset(dx,dy,dz);
                if(LandSkin.within(p.getX(),p.getZ(),minX,minZ)&&dx*dx+dy*dy*1.4+dz*dz<=size*size&&level.isEmptyBlock(p))level.setBlock(p,rock(land,p.getX(),p.getY()*3,p.getZ()),2);
            }
        }
    }
    /** in the room at the middle of the cleft: blades driven in round a cairn, and what they left */
    private static void grave(WorldGenLevel level,ClawCanyons land,int minX,int minZ) {
        var peak=land.peak;if(peak==null)return;
        int y=land.foot();
        for(int dx=-6;dx<=6;dx++)for(int dz=-6;dz<=6;dz++){
            int x=peak.x+dx,z=peak.z+dz,far=dx*dx+dz*dz;if(far>37||!LandSkin.within(x,z,minX,minZ))continue;
            var at=new BlockPos(x,y,z);long roll=land.mix(dx*7L,dz*13L)%100;
            level.setBlock(at,roll<40?GRAVEL:roll<70?COARSE:Blocks.POLISHED_DEEPSLATE.defaultBlockState(),2);
            if(!level.getBlockState(at.below()).isSolidRender(level,at.below()))level.setBlock(at.below(),Blocks.STONE.defaultBlockState(),2);
            for(int k=1;k<=5;k++)if(far<30)level.setBlock(at.above(k),Blocks.AIR.defaultBlockState(),2);
            if(Math.abs(dx)<=1&&Math.abs(dz)<=1){
                level.setBlock(at.above(),Blocks.COBBLED_DEEPSLATE.defaultBlockState(),2);
                if(far==0){
                    level.setBlock(at.above(),Blocks.CHEST.defaultBlockState(),2);
                    RandomizableContainerBlockEntity.setLootTable(level,RandomSource.create(land.seed()),at.above(),new ResourceLocation(local.primordial.Primordial.ID,"chests/guardian_sword_grave"));
                }else if(far==2)level.setBlock(at.above(2),Blocks.COBBLED_DEEPSLATE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE,SlabType.BOTTOM),2);
                else level.setBlock(at.above(),Blocks.COBBLED_DEEPSLATE_SLAB.defaultBlockState(),2);   // a step up on each side
            }else if(far>=12&&far<=26&&roll%4==0&&Math.abs(dx)>1&&Math.abs(dz)>1){
                int h=2+(int)(roll%3);var iron=BaihuContent.OLD_BLADE_IRON.get().defaultBlockState();
                for(int k=1;k<=h;k++)level.setBlock(at.above(k),k<h?Blocks.IRON_BARS.defaultBlockState():Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState(),2);
                if(roll%8==0){level.setBlock(at.above(1),iron,2);level.setBlock(at.above(h+1),Blocks.CHAIN.defaultBlockState(),2);}
            }else if(far>=12&&roll%11==1)level.setBlock(at.above(),Blocks.SOUL_LANTERN.defaultBlockState(),2);
        }
    }
}
