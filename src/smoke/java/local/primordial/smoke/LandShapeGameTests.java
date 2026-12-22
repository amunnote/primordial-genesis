package local.primordial.smoke;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import local.primordial.baihu.ClawCanyons;
import local.primordial.land.LandDensity;
import local.primordial.land.LandShape;
import local.primordial.xuanwu.TideIsles;
import local.primordial.zhuque.GreatWutong;
import local.primordial.zhuque.SunsetMesas;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** The ground of the White Tiger's, the Vermilion Bird's and the Black Tortoise's lands. The test world holds none, so lands are made up here. */
@GameTestHolder("primordial")
@PrefixGameTestTemplate(false)
public final class LandShapeGameTests {
    private static ClawCanyons canyons(long seed) {return new ClawCanyons(1000,1000,640,seed%7,70,false,seed,(x,z)->1);}
    private static SunsetMesas mesas(long seed) {return new SunsetMesas(1000,1000,640,seed%7,70,false,seed,(x,z)->1);}
    private static TideIsles isles(long seed) {return new TideIsles(1000,1000,640,seed%7,38,false,seed,(x,z)->1);}
    private static List<LandShape> all(long seed) {return List.of(canyons(seed),mesas(seed),isles(seed));}

    /** a land's stone, each column of it worked out once */
    private static final class Ground {
        private final LandShape land;private final Map<Long,Object[]> columns=new HashMap<>();
        Ground(LandShape land) {this.land=land;}
        boolean solid(int x,int y,int z) {
            var column=columns.computeIfAbsent(BlockPos.asLong(x,0,z),k->new Object[]{land.ground(x,z),land.rocks(x,z,0).stream().filter(r->r.over(x,z)).toArray(LandShape.Rock[]::new)});
            boolean stone=y<=(double)column[0];
            for(var r:(LandShape.Rock[])column[1])if(y>=r.low()&&y<=r.high()&&r.depth(x,y,z)>0)stone=!r.hollow();
            return stone;
        }
    }
    @FunctionalInterface private interface Solid {boolean at(int x,int y,int z);}
    /** every place one can walk to from here: a block up at a time, three down, with room to stand; water at this height bears a swimmer */
    private static HashSet<Long> walk(Solid solid,BlockPos from,int within,int water) {
        var seen=new HashSet<Long>();var next=new ArrayDeque<Long>();next.add(from.asLong());seen.add(from.asLong());
        while(!next.isEmpty()){
            var at=BlockPos.of(next.poll());
            for(int d=0;d<4;d++){
                int x=at.getX()+(d==0?1:d==1?-1:0),z=at.getZ()+(d==2?1:d==3?-1:0);
                if(Math.abs(x-from.getX())>within||Math.abs(z-from.getZ())>within)continue;
                for(int y=at.getY()+1;y>=at.getY()-3;y--){
                    if(!solid.at(x,y-1,z)&&y!=water)continue;
                    if(solid.at(x,y,z)||solid.at(x,y+1,z)||y>at.getY()&&solid.at(at.getX(),at.getY()+2,at.getZ()))break;
                    if(seen.add(BlockPos.asLong(x,y,z)))next.add(BlockPos.asLong(x,y,z));
                    break;
                }
            }
        }
        return seen;
    }
    private static BlockPos standing(Solid solid,int x,int from,int z) {int y=from;while(!solid.at(x,y-1,z)&&y>0)y--;return new BlockPos(x,y,z);}
    private static boolean near(HashSet<Long> seen,int x,int y,int z,int within) {
        for(int dx=-within;dx<=within;dx++)for(int dz=-within;dz<=within;dz++)for(int dy=-2;dy<=2;dy++)if(seen.contains(BlockPos.asLong(x+dx,y+dy,z+dz)))return true;
        return false;
    }

    /** each chunk works the land out for itself: two copies must agree to the block */
    @GameTest(template="empty") public static void landsComeOutTheSame(GameTestHelper helper) {
        var a=all(4242);var b=all(4242);var c=all(777);
        for(int k=0;k<3;k++){
            helper.assertTrue(a.get(k).landmark()!=null&&java.util.Arrays.equals(a.get(k).landmark(),b.get(k).landmark()),"no landmark, or another one: "+a.get(k));
            int other=0,rocks=0;
            for(int x=500;x<1500;x+=13)for(int z=500;z<1500;z+=13){
                helper.assertTrue(a.get(k).ground(x,z)==b.get(k).ground(x,z),"the ground differs at "+x+" "+z);
                if(Math.abs(a.get(k).ground(x,z)-c.get(k).ground(x,z))>1)other++;
                for(var r:a.get(k).rocks(x,z,0))if(r.over(x,z)){
                    rocks++;int y=(r.low()+r.high())/2;
                    helper.assertTrue(a.get(k).solid(x,y,z)==b.get(k).solid(x,y,z),"the rock differs at "+x+" "+y+" "+z);
                }
            }
            helper.assertTrue(other>300&&rocks>20,"another seed gives the same land, or no rock stands on it: "+other+", "+rocks);
        }
        helper.succeed();
    }

    /** outside the lands the overworld's ground stays exactly as it was; inside it follows the shape, and an isle takes nothing away */
    @GameTest(template="empty",timeoutTicks=200) public static void landsChangeOnlyTheirOwnGround(GameTestHelper helper) {
        for(var land:all(4242)){
            boolean sea=land instanceof TideIsles;int hill=sea?38:192;
            DensityFunction hills=DensityFunctions.yClampedGradient(hill-128,hill+128,1,-1);
            var same=new DensityFunction.Visitor(){@Override public DensityFunction apply(DensityFunction f){return f;}};
            var made=LandDensity.ground(hills,hills,(cx,cz)->land.near(cx<<4,cz<<4,16)?land:null).mapAll(same);
            for(int y=-60;y<320;y+=7){
                var far=new DensityFunction.SinglePointContext(5000,y,5000);
                helper.assertTrue(made.compute(far)==hills.compute(far),"the ground changed far from any land, at y="+y);
            }
            int tried=0,raised=0;
            for(int x=560;x<1440;x+=29)for(int z=560;z<1440;z+=29){
                final int px=x,pz=z;
                if(land.change(x,z)<1||land.rocks(x,z,0).stream().anyMatch(r->r.over(px,pz)))continue;
                tried++;int ground=(int)Math.floor(land.ground(x,z));
                if(ground<hill-20&&sea){
                    for(int y=0;y<100;y+=9){var at=new DensityFunction.SinglePointContext(x,y,z);helper.assertTrue(made.compute(at)==hills.compute(at),"the sea floor changed where no isle is, at "+x+" "+y+" "+z);}
                    continue;
                }
                raised++;
                helper.assertTrue(made.compute(new DensityFunction.SinglePointContext(x,ground-4,z))>0,"no ground under "+x+" "+z);
                helper.assertTrue(made.compute(new DensityFunction.SinglePointContext(x,Math.max(ground,sea?hill:0)+4,z))<0,"the old ground still stands at "+x+" "+z);
            }
            helper.assertTrue(tried>200&&raised>20,"only "+tried+" places, "+raised+" raised");
        }
        helper.succeed();
    }

    // ------------------------------------------------------------------ the White Tiger
    /** one can walk down into the canyons and out at both ends, over the bridges of rock, and through the cleft under the blade */
    @GameTest(template="empty",timeoutTicks=600) public static void theCanyonsCanBeWalked(GameTestHelper helper) {
        for(long seed:new long[]{4242,31}){
            var land=canyons(seed);var ground=new Ground(land);
            helper.assertTrue(land.great.size()==4&&land.peak!=null,"no great marks");
            var gash=land.great.get(1);double[] middle=point(gash,0.05);
            var from=standing(ground::solid,(int)middle[0],ClawCanyons.FLOOR+14,(int)middle[1]);
            helper.assertTrue(from.getY()<ClawCanyons.FLOOR+8,"the canyon is not deep: "+from);
            var seen=walk(ground::solid,from,380,-1000);
            for(double t:new double[]{-1.08,1.08}){
                double[] end=point(gash,t);int x=(int)end[0],z=(int)end[1];
                helper.assertTrue(near(seen,x,(int)Math.floor(land.plateau(x,z))+1,z,8),"no way out at the end "+t+" of the canyon, seed "+seed);
            }
            var peak=land.peak;
            helper.assertTrue(near(seen,peak.x,land.foot()+1,peak.z,3),"no way into the cleft under the blade, seed "+seed);
            for(var r:land.rocks(1000-420,1000-420,840))if(r instanceof ClawCanyons.Span span&&land.change(span.x(),span.z())>=1){
                int deck=(int)Math.floor(land.plateau(span.x(),span.z()));
                helper.assertTrue(ground.solid(span.x(),deck-1,span.z()),"a bridge is broken at "+span.x()+" "+span.z());
                helper.assertTrue(!ground.solid(span.x(),deck-(int)span.thick()-6,span.z()),"nothing lies open under the bridge at "+span.x()+" "+span.z());
                for(double u=-span.span();u<=span.span();u++){
                    int x=(int)Math.round(span.x()+span.hx()*u),z=(int)Math.round(span.z()+span.hz()*u);
                    helper.assertTrue(standing(ground::solid,x,deck+12,z).getY()>land.plateau(x,z)-2,"the bridge at "+span.x()+" "+span.z()+" falls away "+u+" from its middle");
                }
            }
        }
        helper.succeed();
    }
    private static double[] point(ClawCanyons.Gash g,double t) {double u=t*g.length()/2,v=g.bow()*(1-t*t);return new double[]{g.x()+g.hx()*u-g.hz()*v,g.z()+g.hz()*u+g.hx()*v};}

    // ------------------------------------------------------------------ the Vermilion Bird
    /** one can walk from the low ground up to the highest mesa, and up the winding root to the nest */
    @GameTest(template="empty",timeoutTicks=600) public static void theMesasAndTheGreatTreeCanBeClimbed(GameTestHelper helper) {
        for(long seed:new long[]{4242,31}){
            var land=mesas(seed);var ground=new Ground(land);var tree=land.tree;
            Solid all=(x,y,z)->{
                if(Math.abs(x-tree.x)<28&&Math.abs(z-tree.z)<28&&y>tree.foot-6){
                    int nest=tree.nest(x,y,z);if(nest!=0)return nest==1;
                    int bole=tree.bole(x,y,z);if(bole!=0)return bole!=3;
                    for(var l:tree.limbs)if(l.depth(x+0.5,y+0.5,z+0.5)>0)return true;
                }
                return ground.solid(x,y,z);
            };
            var from=standing(all,tree.x+27,tree.foot+20,tree.z);
            var seen=walk(all,from,430,-1000);
            int low=0;for(long at:seen)if(BlockPos.getY(at)<=SunsetMesas.FLOOR+8)low++;
            helper.assertTrue(low>2000,"the highest mesa cannot be reached from the low ground: "+low+", seed "+seed);
            helper.assertTrue(near(seen,tree.x,tree.foot+GreatWutong.FORK+1,tree.z,2),"the nest cannot be reached, seed "+seed);
            int over=0;for(var c:tree.crowns)over=Math.max(over,(int)(c.y()+c.tall()));
            helper.assertTrue(over<319,"the tree passes the top of the world: "+over);
            for(var c:tree.crowns)helper.assertTrue(Math.hypot(c.x()-tree.x,c.z()-tree.z)+c.wide()<GreatWutong.REACH,"leaves lie out of reach: "+c);
        }
        helper.succeed();
    }

    // ------------------------------------------------------------------ the Black Tortoise
    /** one can walk up out of the sea to the top of the shell, and swim in through the cave to the shrine, where the sky shows */
    @GameTest(template="empty",timeoutTicks=600) public static void theShellIsleCanBeClimbedAndEntered(GameTestHelper helper) {
        for(long seed:new long[]{4242,31}){
            var land=isles(seed);var ground=new Ground(land);var heart=land.landmark();
            int out=(int)(250*Math.cos(land.heading)),aside=(int)(250*Math.sin(land.heading));
            var from=new BlockPos(heart[0]+out,TideIsles.SEA,heart[1]+aside);
            var seen=walk(ground::solid,from,480,TideIsles.SEA);   // a boat, or a swimmer at the top of the water
            helper.assertTrue(near(seen,heart[0],standing(ground::solid,heart[0],200,heart[1]).getY(),heart[1],2),"the top of the shell cannot be reached, seed "+seed);
            var shrine=land.shrine();
            helper.assertTrue(near(seen,shrine[0],shrine[1],shrine[2],2),"the shrine in the cave cannot be reached, seed "+seed);
            for(double u=40;u<220;u+=12){
                var at=land.passage(u);
                helper.assertTrue(!ground.solid(at[0],TideIsles.SEA-6,at[1])&&!ground.solid(at[0],TideIsles.SEA+4,at[1]),"the cave is closed "+u+" from its hall, seed "+seed);
            }
            for(int x=-340;x<=340;x+=4)for(int z=-340;z<=340;z+=4)   // no berg or reef may grow anywhere in the hollow
                if(land.cave().over(heart[0]+x,heart[1]+z)&&land.cave().depth(heart[0]+x,TideIsles.SEA,heart[1]+z)>0)
                    helper.assertTrue(land.fairway(heart[0]+x,heart[1]+z),"the cave is not kept clear at "+x+" "+z+" from its hall, seed "+seed);
            int light=0;
            for(int dx=-30;dx<=30;dx++)for(int dz=-30;dz<=30;dz++){
                boolean open=true;for(int y=TideIsles.SEA+5;y<200&&open;y+=2)open=!ground.solid(heart[0]+dx,y,heart[1]+dz);
                if(open)light++;
            }
            helper.assertTrue(light>40&&light<400,"the shaft over the hall is "+light+" blocks wide, seed "+seed);
        }
        helper.succeed();
    }

    // ------------------------------------------------------------------ the courts, and what lies at each landmark
    /** a court keeps its ground and its middle clear */
    @GameTest(template="empty") public static void theCourtsHaveOnlyRings(GameTestHelper helper) {
        for(int k=0;k<3;k++){
            LandShape court=k==0?new ClawCanyons(0,0,176,1,70,true,5,(x,z)->0):k==1?new SunsetMesas(0,0,176,1,70,true,5,(x,z)->0):new TideIsles(0,0,176,1,38,true,5,(x,z)->1);
            helper.assertTrue(court.landmark()==null&&court.change(120,0)==0,"the court's ground changed: "+court);
            var ring=court.rocks(-300,-300,600);
            helper.assertTrue(ring.size()>=5,"only "+ring.size()+" rocks round "+court);
            for(var r:ring)for(int x=-92;x<=92;x+=3)for(int z=-92;z<=92;z+=3)
                if(x*x+z*z<92*92&&r.over(x,z))for(int y=72;y<120;y+=4)helper.assertTrue(y>r.high()||r.depth(x,y,z)<=0,"a rock stands in the court: "+r);
        }
        helper.succeed();
    }
    /** each landmark, laid on empty ground far off: its chest, with loot in it and room to open it */
    @GameTest(template="empty",timeoutTicks=400) public static void theLandmarksHoldTheirChests(GameTestHelper helper) {
        var level=helper.getLevel();
        var canyons=new ClawCanyons(70008,70008,640,2,70,false,99,(x,z)->1);var mesas=new SunsetMesas(74008,70008,640,2,70,false,99,(x,z)->1);var isles=new TideIsles(78008,70008,640,2,38,false,99,(x,z)->1);
        var places=new BlockPos[]{new BlockPos(canyons.peak.x,canyons.foot()+1,canyons.peak.z),new BlockPos(mesas.tree.x,mesas.tree.foot+GreatWutong.FORK+1,mesas.tree.z),
            new BlockPos(isles.shrine()[0],isles.shrine()[1]+1,isles.shrine()[2])};
        var lands=new LandShape[]{canyons,mesas,isles};
        for(int k=0;k<3;k++){
            int cx=places[k].getX()>>4,cz=places[k].getZ()>>4;
            for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)level.getChunk(cx+dx,cz+dz);
            for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)lands[k].dress(level,level.getChunk(cx+dx,cz+dz));
            var chest=level.getBlockEntity(places[k]);
            helper.assertTrue(chest instanceof ChestBlockEntity,"no chest at "+places[k]+": "+level.getBlockState(places[k]));
            var table=new net.minecraft.resources.ResourceLocation(chest.saveWithoutMetadata().getString("LootTable"));
            helper.assertTrue(level.getServer().getLootData().getLootTable(table)!=net.minecraft.world.level.storage.loot.LootTable.EMPTY,"nothing is known of "+table);
            helper.assertTrue(!level.getBlockState(places[k].above()).isRedstoneConductor(level,places[k].above()),"the chest cannot be opened: "+level.getBlockState(places[k].above()));
        }
        helper.succeed();
    }
}
