package local.primordial.xuanwu;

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

/** Dresses the Black Tortoise's isles: basalt columns, the plates of the great shell, a little green on the lesser isles, and the shrine in the sea cave. */
final class TideIslesDecor {
    private TideIslesDecor() {}
    private static final BlockState GRASS=Blocks.GRASS_BLOCK.defaultBlockState(),DIRT=Blocks.DIRT.defaultBlockState(),MOSS=Blocks.MOSS_BLOCK.defaultBlockState(),WATER=Blocks.WATER.defaultBlockState(),AIR=Blocks.AIR.defaultBlockState();

    static BlockState rock(TideIsles land,int x,int y,int z) {
        return (switch(land.bed(x,y,z)){
            case 1->Blocks.POLISHED_BASALT;
            case 2->Blocks.SMOOTH_BASALT;
            case 3->Blocks.BLACKSTONE;
            case 4->Blocks.DEEPSLATE_TILES;
            case 5->land.mix(x*3L,z*5L)%5<3?Blocks.DARK_PRISMARINE:Blocks.PRISMARINE_BRICKS;
            case 6->XuanwuContent.ROCK.get();
            case 7->Blocks.DARK_PRISMARINE;
            default->Blocks.BASALT;
        }).defaultBlockState();
    }
    static void dress(WorldGenLevel level,ChunkAccess chunk,TideIsles land) {
        int minX=chunk.getPos().getMinBlockX(),minZ=chunk.getPos().getMinBlockZ();
        LandSkin.lay(chunk,land,TideIsles.SEA-40,(x,y,z,deep,c,was)->{
            if(land.court)return rock(land,x,y,z);
            // no snow can lie on a slab, so the plates stand apart in any weather
            if(deep==1&&land.shell(x,z)&&!c.rock()&&y>=c.ground()-1&&land.bed(x,y,z)==4)return Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState();
            // the sea floor stays as it was
            if(!c.rock()&&c.ground()<TideIsles.SEA-30)return null;
            if(deep<=2&&y>=TideIsles.SEA&&c.sheer()<=3&&!land.shell(x,z)&&land.isleAt(x,z)!=null){
                double green=land.patch(x/17.0+30,z/17.0);
                if(green>-0.1)return deep==1?green>0.45?MOSS:GRASS:DIRT;
            }
            return rock(land,x,y,z);
        });
        if(land.court)return;
        if(land.cave()!=null)cave(level,land,minX,minZ);
        pines(level,land,minX,minZ);
    }
    /** cold pines on the lesser isles */
    private static void pines(WorldGenLevel level,TideIsles land,int minX,int minZ) {
        var r=new Random(land.mix(minX*5L,minZ*9L));
        for(int n=0;n<3;n++){
            int x=minX+r.nextInt(16),z=minZ+r.nextInt(16);double lean=r.nextDouble()*6.28;long own=r.nextLong();
            var isle=land.isleAt(x,z);if(isle==null||land.shell(x,z))continue;
            var p=LandSkin.standing(level,x,(int)land.ground(x,z)+4,z,8);
            if(p!=null&&level.getBlockState(p.below()).is(net.minecraft.tags.BlockTags.DIRT))local.primordial.qinglong.CloudPeaksDecor.pine(level,p,lean,new Random(own));
        }
    }
    /** the cave under the shell: the sea stands in it to its own height and no higher, with light on its floor and roof */
    private static void cave(WorldGenLevel level,TideIsles land,int minX,int minZ) {
        var cave=land.cave();var islet=land.innerIslet();var at=new BlockPos.MutableBlockPos();
        // which of its columns are open where, with one more on each side
        int low=cave.low(),tall=cave.high()-low+2;var open=new boolean[18*18][];boolean any=false;
        for(int i=0;i<18;i++)for(int j=0;j<18;j++){
            int x=minX-1+i,z=minZ-1+j;if(!cave.over(x,z))continue;
            var column=open[i*18+j]=new boolean[tall];any=true;
            for(int y=low;y<=cave.high();y++)column[y-low]=cave.depth(x,y,z)>0;
        }
        if(!any)return;
        // its walls, roof and floor are basalt, wherever it shows
        for(int i=1;i<17;i++)for(int j=1;j<17;j++)for(int k=0;k<tall;k++){
            var own=open[i*18+j];if(own!=null&&own[k])continue;
            boolean shows=own!=null&&(k>0&&own[k-1]||k+1<tall&&own[k+1]);
            for(int n=0;n<4&&!shows;n++){var side=open[(i+(n==0?1:n==1?-1:0))*18+j+(n==2?1:n==3?-1:0)];shows=side!=null&&side[k];}
            if(!shows)continue;
            at.set(minX-1+i,low+k,minZ-1+j);
            if(LandSkin.stone(level.getBlockState(at)))level.setBlock(at,rock(land,at.getX(),at.getY(),at.getZ()),2);
        }
        for(int x=minX;x<minX+16;x++)for(int z=minZ;z<minZ+16;z++){
            if(!cave.over(x,z))continue;
            boolean shore=islet.over(x,z);BlockPos roof=null,floor=null;
            for(int y=cave.high();y>=cave.low();y--){
                if(cave.depth(x,y,z)<=0||shore&&y<=islet.high()&&islet.depth(x,y,z)>0){if(roof!=null&&floor==null)floor=new BlockPos(x,y,z);continue;}
                at.set(x,y,z);if(roof==null)roof=at.immutable();floor=null;
                var was=level.getBlockState(at);var now=y<TideIsles.SEA?WATER:AIR;
                if(was!=now)level.setBlock(at,now,2);
            }
            if(roof==null||floor==null)continue;
            long roll=land.mix(x*13L,z*29L)%1000;
            if(roll<9&&floor.getY()<TideIsles.SEA-4)level.setBlock(floor,Blocks.SEA_LANTERN.defaultBlockState(),2);
            else if(roll>=960&&roof.getY()>TideIsles.SEA+6&&level.getBlockState(roof.above()).isSolidRender(level,roof.above()))
                level.setBlock(roof,Blocks.GLOW_LICHEN.defaultBlockState().setValue(MultifaceBlock.getFaceProperty(Direction.UP),true),2);
        }
        shrine(level,land,minX,minZ);
    }
    private static void shrine(WorldGenLevel level,TideIsles land,int minX,int minZ) {
        var s=land.shrine();
        for(int dx=-3;dx<=3;dx++)for(int dz=-3;dz<=3;dz++){
            int x=s[0]+dx,z=s[2]+dz,far=dx*dx+dz*dz;if(far>13||!LandSkin.within(x,z,minX,minZ))continue;
            var p=new BlockPos(x,s[1]-1,z);
            level.setBlock(p,(far<=2?Blocks.DARK_PRISMARINE:Blocks.PRISMARINE_BRICKS).defaultBlockState(),2);
            for(int k=1;k<=3;k++)level.setBlock(p.below(k),Blocks.SMOOTH_BASALT.defaultBlockState(),2);
            for(int k=1;k<=4;k++)level.setBlock(p.above(k),AIR,2);
            if(Math.abs(dx)==2&&Math.abs(dz)==2){level.setBlock(p.above(),Blocks.PRISMARINE_WALL.defaultBlockState(),2);level.setBlock(p.above(2),Blocks.SEA_LANTERN.defaultBlockState(),2);}
            if(far==0){
                level.setBlock(p.above(),XuanwuContent.ROCK.get().defaultBlockState(),2);level.setBlock(p.above(2),Blocks.CHEST.defaultBlockState(),2);
                RandomizableContainerBlockEntity.setLootTable(level,RandomSource.create(land.seed()),p.above(2),new ResourceLocation(local.primordial.Primordial.ID,"chests/guardian_sunken_shrine"));
            }
        }
    }
}
