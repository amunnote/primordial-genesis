package local.primordial.qinglong;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.feature.*;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

public final class GroveFeature extends Feature<NoneFeatureConfiguration> {
    enum Kind{SPIRE,TREE,ROCK}private final Kind kind;
    GroveFeature(Kind k){super(NoneFeatureConfiguration.CODEC);kind=k;}
    /** how far down a trunk reaches for the ground under a slope */
    private static final int ROOT=5;
    private static boolean crown(int x,int fromTop,int z){return (x-0.5)*(x-0.5)+(z-0.5)*(z-0.5)+(fromTop+2)*(fromTop+2)<26;}
    /** a lens of leaves, flat below and ragged at the rim */
    private static void clump(net.minecraft.world.level.WorldGenLevel l,BlockPos middle,double wide,double tall,net.minecraft.util.RandomSource r) {
        int n=(int)Math.ceil(wide);var leaf=Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true);
        for(int x=-n;x<=n+1;x++)for(int z=-n;z<=n+1;z++)for(int y=-1;y<=(int)Math.ceil(tall);y++){
            double d=((x-0.5)*(x-0.5)+(z-0.5)*(z-0.5))/(wide*wide)+(y<0?0.45:y*y/(tall*tall));
            if(d>1||(d>0.8&&r.nextInt(3)==0))continue;
            var at=middle.offset(x,y,z);if(l.getBlockState(at).canBeReplaced())l.setBlock(at,leaf,2);
        }
    }
    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> c){
        if(local.primordial.qinglong.GuardianAnchors.nearSeat(c.origin(),64))return false;
        var l=c.level();var p=c.origin();var r=c.random();
        if(p.getY()<64||!l.getBlockState(p.below()).isSolidRender(l,p.below()))return false;
        // among the cloud peaks the giant oaks keep to the forest floor and the rods to the crowns
        var land=local.primordial.land.LandGrounds.here(CloudPeaks.class,p);
        if(land!=null&&kind!=Kind.ROCK){
            boolean crown=land.crown(p.getX(),p.getY(),p.getZ());
            if(kind==Kind.TREE?crown:!land.court&&land.change(p.getX(),p.getZ())>0.5&&!crown)return false;
        }
        if(kind==Kind.SPIRE){
            int h=16+r.nextInt(9);if(p.getY()+h+2>=l.getMaxBuildHeight())return false;
            for(int y=1;y<=h+2;y++)if(!l.isEmptyBlock(p.above(y)))return false;
            for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)l.setBlock(p.offset(x,0,z),Blocks.CALCITE.defaultBlockState(),2);
            for(int y=1;y<=h;y++)l.setBlock(p.above(y),((y-1)/4%2==0?Blocks.OXIDIZED_COPPER:Blocks.OXIDIZED_CUT_COPPER).defaultBlockState(),2);
            l.setBlock(p.above(h+1),Blocks.SEA_LANTERN.defaultBlockState(),2);l.setBlock(p.above(h+2),Blocks.LIGHTNING_ROD.defaultBlockState().setValue(LightningRodBlock.FACING,Direction.UP),2);return true;
        }
        if(kind==Kind.ROCK){for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++)for(int y=-2;y<=0;y++)if(x*x+z*z<=5&&l.getBlockState(p.offset(x,y,z)).isSolidRender(l,p.offset(x,y,z)))l.setBlock(p.offset(x,y,z),QinglongContent.CLOUDROCK.get().defaultBlockState(),2);return true;}
        // A giant oak roots in soil and grows on a slope as on the flat: only its trunk and its crown need room.
        int h=20+r.nextInt(13);if(p.getY()+h+4>=l.getMaxBuildHeight()||!l.getBlockState(p.below()).is(net.minecraft.tags.BlockTags.DIRT))return false;
        for(int x=0;x<=1;x++)for(int z=0;z<=1;z++){
            for(int y=0;y<h-5;y++){var s=l.getBlockState(p.offset(x,y,z));if(!s.canBeReplaced()&&!(y<=2&&s.is(net.minecraft.tags.BlockTags.DIRT)))return false;}
            int down=1;while(down<=ROOT&&l.getBlockState(p.offset(x,-down,z)).canBeReplaced())down++;
            if(down>ROOT)return false;
        }
        for(int y=h-5;y<=h+2;y++)for(int x=-4;x<=5;x++)for(int z=-4;z<=5;z++)if(crown(x,y-h,z)&&!l.getBlockState(p.offset(x,y,z)).canBeReplaced())return false;
        for(int x=0;x<=1;x++)for(int z=0;z<=1;z++)for(int y=-1;y>=-ROOT&&l.getBlockState(p.offset(x,y,z)).canBeReplaced();y--)l.setBlock(p.offset(x,y,z),Blocks.OAK_LOG.defaultBlockState(),2);
        for(int y=0;y<h;y++)for(int x=0;x<=1;x++)for(int z=0;z<=1;z++)l.setBlock(p.offset(x,y,z),Blocks.OAK_LOG.defaultBlockState(),2);
        // a broad flat crown, and boughs below it that each carry a smaller one
        clump(l,p.offset(0,h,0),5.2+r.nextDouble()*1.6,2.4,r);
        int boughs=3+r.nextInt(3);double from=r.nextDouble()*6.28;
        for(int k=0;k<boughs;k++){
            double a=from+k*2.4,reach=4+r.nextDouble()*3.5;int y=h-3-(int)((h*0.42)*(k+r.nextDouble()*0.5)/boughs);BlockPos end=p;
            for(int n=1;n<=(int)reach;n++){end=p.offset((int)Math.round(0.5+Math.cos(a)*(n+0.6)),y+n/3,(int)Math.round(0.5+Math.sin(a)*(n+0.6)));
                if(l.getBlockState(end).canBeReplaced())l.setBlock(end,Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS,Math.abs(Math.cos(a))>0.7?Direction.Axis.X:Direction.Axis.Z),2);}
            clump(l,end.above(),2.8+r.nextDouble()*1.4,1.5,r);
        }
        for(int y=3;y<h-3;y++)if(l.isEmptyBlock(p.offset(-1,y,0)))l.setBlock(p.offset(-1,y,0),Blocks.VINE.defaultBlockState().setValue(VineBlock.EAST,true),2);
        // Short root arms over shallow gullies.
        for(var dir:Direction.Plane.HORIZONTAL)for(int n=1;n<=4;n++){var root=p.relative(dir,n).below(n/3);if(l.getBlockState(root).canBeReplaced())l.setBlock(root,Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS,dir.getAxis()),2);}
        return true;
    }
}
