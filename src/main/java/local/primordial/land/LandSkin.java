package local.primordial.land;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Lays a land's own stone over one chunk of its ground, wherever the rock shows: the top of each column, as much of its
 * side as stands over the ground beside it, and all of the rocks that stand free. What lies deeper stays as the overworld
 * makes it, with its ores.
 */
public final class LandSkin {
    /** what is asked for a block: its place, how many blocks of rock lie over it, whether the sky or a cave lies over the first */
    public interface Look {
        /** the block to lay, or null to leave what is there; deep is 1 for the uppermost */
        BlockState at(int x,int y,int z,int deep,Column column,BlockState was);
    }
    /** one column: the height of its ground, how far that stands over the lowest ground within four blocks and lies under the highest, and whether free rock stands here */
    public record Column(int ground,int sheer,int under,boolean rock,double change) {
        /** flat enough for turf, or the brink of something that is */
        public boolean turf(int steep) {return sheer<=steep||under<=1;}
    }
    private LandSkin() {}

    /** the overworld's own stone and soil, and nothing anyone has built */
    public static boolean stone(BlockState s) {return s.is(BlockTags.BASE_STONE_OVERWORLD)||s.is(BlockTags.DIRT)||s.is(BlockTags.SAND)||s.is(BlockTags.TERRACOTTA)||s.is(Blocks.CALCITE)||s.is(Blocks.GRAVEL)||s.is(Blocks.SANDSTONE)||s.is(Blocks.RED_SANDSTONE)
        ||s.is(local.primordial.baihu.BaihuContent.BLADESTONE.get())||s.is(local.primordial.xuanwu.XuanwuContent.ROCK.get());}

    /** @param floor below this nothing is laid */
    public static void lay(ChunkAccess chunk,LandShape land,int floor,Look look) {
        int minX=chunk.getPos().getMinBlockX(),minZ=chunk.getPos().getMinBlockZ(),highest=chunk.getMaxBuildHeight()-1;
        var rocks=land.rocks(minX,minZ,16);
        // the ground here and four blocks round it, every second block
        var heights=new int[13*13];
        for(int i=0;i<13;i++)for(int j=0;j<13;j++)heights[i*13+j]=(int)Math.floor(land.court?0:land.ground(minX-4+i*2,minZ-4+j*2));
        // the ground as it came out, which toward a land's edge is something between the shape and the old hills
        var made=new int[256];
        for(int dx=0;dx<16;dx++)for(int dz=0;dz<16;dz++){
            int y=chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG,dx,dz);
            while(y>floor&&!stone(chunk.getSection(chunk.getSectionIndex(y)).getBlockState(dx,y&15,dz)))y--;
            made[dx<<4|dz]=y;
        }
        for(int dx=0;dx<16;dx++)for(int dz=0;dz<16;dz++){
            int x=minX+dx,z=minZ+dz;double change=land.court?0:land.change(x,z);
            int top=-1000,low=1000;
            for(var r:rocks)if(!r.hollow()&&r.over(x,z)){top=Math.max(top,r.high());low=Math.min(low,r.low());}
            boolean rock=top>-1000;
            if(!rock&&change<0.3)continue;
            int ground=(int)Math.floor(land.court?floor:land.ground(x,z)),beside=1000,over=-1000,surface=made[dx<<4|dz];
            for(int i=dx/2;i<=dx/2+4;i++)for(int j=dz/2;j<=dz/2+4;j++){beside=Math.min(beside,heights[i*13+j]);over=Math.max(over,heights[i*13+j]);}
            int sheer=land.court?0:Math.max(0,ground-beside),under=land.court?0:Math.max(0,over-ground);
            if(!rock&&change<0.999){
                sheer=under=0;
                for(int i=Math.max(0,dx-3);i<=Math.min(15,dx+3);i++)for(int j=Math.max(0,dz-3);j<=Math.min(15,dz+3);j++){sheer=Math.max(sheer,surface-made[i<<4|j]);under=Math.max(under,made[i<<4|j]-surface);}
            }
            var column=new Column(land.court?floor:Math.min(ground,surface),sheer,under,rock,change);
            int from=Math.min(highest,rock?Math.max(top,surface):surface),to=Math.max(floor,rock?Math.min(land.court?floor:ground-sheer-4,surface):surface-sheer-4),deep=0;
            for(int y=from;y>=to;y--){
                var section=chunk.getSection(chunk.getSectionIndex(y));var was=section.getBlockState(dx,y&15,dz);
                if(!stone(was)){deep=0;continue;}
                deep++;
                var now=look.at(x,y,z,deep,column,was);
                if(now!=null&&now!=was)section.setBlockState(dx,y&15,dz,now,false);
            }
        }
    }
    /** the free rocks of a chunk, without its hollows */
    public static List<LandShape.Rock> free(LandShape land,int minX,int minZ,int size) {
        var list=new ArrayList<LandShape.Rock>();for(var r:land.rocks(minX,minZ,size))if(!r.hollow())list.add(r);return list;
    }
    public static boolean within(int x,int z,int minX,int minZ) {return x>>4==minX>>4&&z>>4==minZ>>4;}
    /** the first free place over solid ground, going down from here; null if none within this many blocks */
    public static BlockPos standing(WorldGenLevel level,int x,int from,int z,int within) {
        var at=new BlockPos.MutableBlockPos(x,from,z);
        for(int k=0;k<within;k++){
            at.move(Direction.DOWN);
            if(level.getBlockState(at).isSolidRender(level,at))return k==0?null:at.immutable().above();
        }
        return null;
    }
}
