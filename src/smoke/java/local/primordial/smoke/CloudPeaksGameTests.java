package local.primordial.smoke;

import io.netty.buffer.Unpooled;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import local.primordial.qinglong.CloudCover;
import local.primordial.land.LandDensity;
import local.primordial.land.LandGrounds;
import local.primordial.qinglong.CloudPeaks;
import local.primordial.qinglong.CloudPeaksDecor;
import local.primordial.qinglong.CloudWatch;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** The Azure Dragon's cloud peaks. The test world is flat and holds no land, so the shape is asked about lands made up here. */
@GameTestHolder("primordial")
@PrefixGameTestTemplate(false)
public final class CloudPeaksGameTests {
    private static CloudPeaks land(long seed,int radius) {return new CloudPeaks(1000,1000,radius,seed%7,80,false,seed,(x,z)->1);}
    private static List<CloudPeaks.Pillar> pillars(CloudPeaks land) {
        int far=(int)(land.radius*1.3);return land.pillars(land.x-far,land.z-far,far*2);
    }
    private static long key(int x,int y,int z) {return BlockPos.asLong(x,y,z);}

    /** each chunk works the land out for itself: two copies must agree to the block */
    @GameTest(template="empty") public static void cloudPeaksComeOutTheSame(GameTestHelper helper) {
        var a=land(12345,620);var b=land(12345,620);
        helper.assertTrue(a.great()!=null&&a.great().equals(b.great()),"no great pillar, or another one");
        var from=pillars(a);var to=pillars(b);
        helper.assertTrue(from.size()>150&&new HashSet<>(from).equals(new HashSet<>(to)),"pillars differ: "+from.size()+" and "+to.size());
        helper.assertTrue(!pillars(land(54321,620)).equals(from),"another seed gives the same pillars");
        long high=from.stream().filter(p->p.top()>a.clouds()).count();
        helper.assertTrue(high>from.size()/2,"only "+high+" of "+from.size()+" pillars pass the clouds");
        helper.succeed();
    }

    /** weathering must not cut a pillar through or leave pieces of it in the air */
    @GameTest(template="empty",timeoutTicks=400) public static void cloudPillarsStandInOnePiece(GameTestHelper helper) {
        var land=land(777,620);var all=new ArrayList<>(pillars(land));all.remove(land.great());
        all.sort(java.util.Comparator.comparingDouble(CloudPeaks.Pillar::radius));   // the slender ones come apart first
        for(var p:all.subList(0,30)){
            int r=(int)Math.ceil(p.reach());var stone=new HashSet<Long>();
            for(int x=p.x()-r;x<=p.x()+r;x++)for(int z=p.z()-r;z<=p.z()+r;z++)for(int y=p.foot();y<=p.top();y++)if(land.stone(p,x,y,z)>0)stone.add(key(x,y,z));
            var held=new HashSet<Long>();var next=new ArrayDeque<Long>();
            for(long s:stone)if(BlockPos.getY(s)<=p.foot()+1){held.add(s);next.add(s);}
            while(!next.isEmpty()){long s=next.poll();for(var d:net.minecraft.core.Direction.values()){long n=BlockPos.offset(s,d);if(stone.contains(n)&&held.add(n))next.add(n);}}
            int top=held.stream().mapToInt(BlockPos::getY).max().orElse(0),loose=stone.size()-held.size();
            helper.assertTrue(top>=p.top()-12,"a pillar "+p.radius()+" thick is cut at "+top+", its crown is at "+p.top());
            helper.assertTrue(loose<=stone.size()/100+6,loose+" of "+stone.size()+" blocks of a pillar "+p.radius()+" thick hang loose");
        }
        helper.succeed();
    }

    /** on foot from the forest floor to the great pillar's crown and along its bridges, by steps and single jumps */
    @GameTest(template="empty",timeoutTicks=400) public static void theGreatPillarCanBeClimbed(GameTestHelper helper) {
        int bridged=0;
        for(long seed:new long[]{12345,777,31,99}){
            var land=land(seed,seed==31?525:680);var great=land.great();var solid=new HashMap<Long,Boolean>();int out=(int)great.reach()+4;
            var seen=new HashSet<Long>();var next=new ArrayDeque<Long>();
            for(int k=0;k<64;k++){   // from anywhere on the ground round its foot
                int x=great.x()+(int)(Math.cos(k*Math.PI/32)*(out-1)),z=great.z()+(int)(Math.sin(k*Math.PI/32)*(out-1)),y=(int)Math.floor(land.ground(x,z))+1;
                if(!solid(land,solid,x,y,z)&&!solid(land,solid,x,y+1,z)&&seen.add(key(x,y,z)))next.add(key(x,y,z));
            }
            boolean there=false;int highest=0;
            while(!next.isEmpty()){
                long s=next.poll();int x=BlockPos.getX(s),y=BlockPos.getY(s),z=BlockPos.getZ(s);highest=Math.max(highest,y);
                if(y>great.top()-3&&Math.hypot(x-great.x(),z-great.z())<great.radius()*0.6)there=true;
                for(var d:net.minecraft.core.Direction.Plane.HORIZONTAL){
                    int nx=x+d.getStepX(),nz=z+d.getStepZ();if(Math.hypot(nx-great.x(),nz-great.z())>out)continue;
                    for(int up=1;up>=-3;up--){
                        int ny=y+up;if(!solid(land,solid,nx,ny-1,nz)||solid(land,solid,nx,ny,nz)||solid(land,solid,nx,ny+1,nz))continue;
                        if(up==1&&solid(land,solid,x,y+2,z)||up<0&&solid(land,solid,nx,y+1,nz))continue;
                        if(seen.add(key(nx,ny,nz)))next.add(key(nx,ny,nz));break;
                    }
                }
            }
            helper.assertTrue(there,"seed "+seed+": the way up ends at "+highest+", the crown is at "+great.top());
            // each bridge from the ledge begins where one can walk
            for(int cx=-2;cx<50;cx++)for(int cz=-2;cz<50;cz++)for(var b:land.bridges(cx,cz))if(b.from()==great){
                bridged++;boolean on=false;
                for(int dx=-2;dx<=2;dx++)for(int dy=-1;dy<=3;dy++)for(int dz=-2;dz<=2;dz++)on|=seen.contains(key((int)Math.floor(b.startX())+dx,(int)Math.floor(b.startY())+dy,(int)Math.floor(b.startZ())+dz));
                helper.assertTrue(on,"seed "+seed+": no way onto the bridge at "+b.startX()+" "+b.startY()+" "+b.startZ());
            }
        }
        helper.assertTrue(bridged>=4,"only "+bridged+" bridges leave four great pillars");
        helper.succeed();
    }
    private static boolean solid(CloudPeaks land,Map<Long,Boolean> known,int x,int y,int z) {
        return known.computeIfAbsent(key(x,y,z),k->{
            if(y<=land.ground(x,z))return true;
            for(var p:land.pillars(x,z,0))if(land.stone(p,x,y,z)>0)return true;
            return false;
        });
    }

    @GameTest(template="empty") public static void cloudBridgesReachBothPillars(GameTestHelper helper) {
        var land=land(12345,620);int found=0;
        for(int cx=-2;cx<50;cx++)for(int cz=-2;cz<50;cz++)for(var b:land.bridges(cx,cz)){
            found++;
            helper.assertTrue(b.startY()>land.clouds()&&b.endY()>land.clouds(),"a bridge hangs in the clouds");
            for(int end=0;end<2;end++){
                var p=end==0?b.from():b.to();double x=end==0?b.startX():b.endX(),y=end==0?b.startY():b.endY(),z=end==0?b.startZ():b.endZ();
                boolean held=false;for(int down=0;down<7&&!held;down++)held=land.stone(p,(int)Math.floor(x),(int)Math.floor(y)-down,(int)Math.floor(z))>0;
                helper.assertTrue(held,"a bridge ends in the air at "+x+" "+y+" "+z+", beside "+p);
            }
        }
        helper.assertTrue(found>15,"only "+found+" bridges");
        helper.succeed();
    }

    /** outside the lands the overworld's ground stays exactly as it was; inside, stone where the pillars are and air above the floor */
    @GameTest(template="empty") public static void cloudPeaksChangeOnlyTheirOwnGround(GameTestHelper helper) {
        var land=land(12345,620);
        DensityFunction hills=DensityFunctions.yClampedGradient(-64,320,2,-1);   // even ground at about y=192
        var same=new DensityFunction.Visitor(){@Override public DensityFunction apply(DensityFunction f){return f;}};
        var made=LandDensity.ground(hills,hills,(cx,cz)->land.near(cx<<4,cz<<4,16)?land:null).mapAll(same);
        for(int y=-60;y<320;y+=7){
            var far=new DensityFunction.SinglePointContext(5000,y,5000);
            helper.assertTrue(made.compute(far)==hills.compute(far),"the ground changed far from any land, at y="+y);
        }
        var great=land.great();int tried=0;
        for(int y=land.floor+20;y<great.top()-6;y+=5)helper.assertTrue(made.compute(new DensityFunction.SinglePointContext(great.x(),y,great.z()))>0,"no stone in the great pillar at y="+y);
        for(int dx=-300;dx<=300;dx+=23)for(int dz=-300;dz<=300;dz+=23){
            int x=great.x()+dx,z=great.z()+dz;if(land.change(x,z)<1||!land.pillars(x,z,0).isEmpty())continue;
            tried++;int ground=(int)land.ground(x,z);
            helper.assertTrue(made.compute(new DensityFunction.SinglePointContext(x,ground-5,z))>0,"no ground under "+x+" "+z);
            helper.assertTrue(made.compute(new DensityFunction.SinglePointContext(x,ground+4,z))<0,"the old hill still stands at "+x+" "+z);
        }
        helper.assertTrue(tried>40,"only "+tried+" open places");
        helper.succeed();
    }

    /** a land with ground from an older version keeps it: what was made is read from the heads of the region files */
    @GameTest(template="empty") public static void groundMadeBeforeIsKept(GameTestHelper helper) throws IOException {
        var folder=Files.createTempDirectory("primordial-regions");
        try{
            var head=new byte[8192];int chunkX=5,chunkZ=17;head[(chunkX+chunkZ*32)*4+2]=2;head[(chunkX+chunkZ*32)*4+3]=1;   // one chunk of r.-1.2: blocks -432 1296
            Files.write(folder.resolve("r.-1.2.mca"),head);Files.write(folder.resolve("r.3.3.mca"),new byte[8192]);Files.write(folder.resolve("r.4.4.mca"),new byte[0]);Files.write(folder.resolve("notes.txt"),new byte[9]);
            var made=LandGrounds.scan(folder);
            helper.assertTrue(made.size()==1,"region files with ground: "+made.size());
            helper.assertTrue(LandGrounds.made(made,-432,1296,1),"the made chunk is not known");
            helper.assertTrue(LandGrounds.made(made,-1100,1296,680),"ground within reach is not seen");
            helper.assertTrue(!LandGrounds.made(made,-1300,1296,680)&&!LandGrounds.made(made,1700,1700,300),"ground is seen where none was made");
            helper.assertTrue(LandGrounds.scan(folder.resolve("none")).isEmpty(),"a new world has ground already");
            // opened with a kind on, off, on again after more ground was made, and once more: only what was made while it was off is added
            var tag=new net.minecraft.nbt.CompoundTag();var kind=local.primordial.qinglong.GuardianAnchors.Seat.BAIHU;var other=local.primordial.qinglong.GuardianAnchors.Seat.XUANWU;
            var lists=new java.util.EnumMap<local.primordial.qinglong.GuardianAnchors.Seat,java.util.Map<Long,Long>>(local.primordial.qinglong.GuardianAnchors.Seat.class);
            helper.assertTrue(LandGrounds.reckon(tag,folder,s->s==kind,lists)&&LandGrounds.made(lists.get(kind),-432,1296,1)&&lists.size()==1,"the first look was not kept: "+lists);
            head[(20+20*32)*4+3]=1;Files.write(folder.resolve("r.-1.2.mca"),head);   // its own ground, made while on: blocks -192 1344
            helper.assertTrue(!LandGrounds.reckon(tag,folder,s->s==kind,lists)&&!LandGrounds.made(lists.get(kind),-192,1344,1),"its own ground counts as old");
            lists.clear();helper.assertTrue(LandGrounds.reckon(tag,folder,s->false,lists)&&lists.isEmpty()&&!LandGrounds.reckon(tag,folder,s->false,lists),"switched off, it is not noted once");
            head[(30+2*32)*4+3]=1;Files.write(folder.resolve("r.-1.2.mca"),head);   // made while off: blocks -32 1056
            helper.assertTrue(LandGrounds.reckon(tag,folder,s->true,lists)&&LandGrounds.made(lists.get(kind),-32,1056,1)&&LandGrounds.made(lists.get(kind),-432,1296,1),"ground made while off is not seen");
            helper.assertTrue(!LandGrounds.made(lists.get(kind),-192,1344,1),"its own ground from before counts as old");
            helper.assertTrue(LandGrounds.made(lists.get(other),-192,1344,1),"a kind never on before must find all ground there is");
            helper.assertTrue(!LandGrounds.reckon(tag,folder,s->true,lists),"nothing changed, yet it is saved again");
        }finally{try(var files=Files.list(folder)){for(var f:files.toList())Files.delete(f);}Files.delete(folder);}
        helper.succeed();
    }

    @GameTest(template="empty") public static void cloudsCatchWhoFallsIn(GameTestHelper helper) {
        var land=land(12345,620);int x=land.x,z=land.z,y=land.clouds();
        helper.assertTrue(CloudWatch.catches(land,x,y,z),"the clouds let a faller through");
        for(double from=0;from<3.9;from+=0.3){   // at the fastest fall no tick may step over them
            boolean caught=false;for(double at=y+30+from;at>y-30;at-=3.9)caught|=CloudWatch.catches(land,x,at,z);
            helper.assertTrue(caught,"a fast faller steps over the clouds");
        }
        helper.assertTrue(!CloudWatch.catches(land,x,y+20,z)&&!CloudWatch.catches(land,x,y-20,z),"they catch above or below themselves");
        helper.assertTrue(!CloudWatch.catches(land,x+2000,y,z),"they catch outside the land");
        var court=new CloudPeaks(0,0,280,1,70,true,5,(px,pz)->1);
        helper.assertTrue(!CloudWatch.catches(court,0,court.clouds(),0),"clouds lie over the court itself");
        var cover=CloudCover.of(land);var buffer=new FriendlyByteBuf(Unpooled.buffer());cover.write(buffer);
        helper.assertTrue(CloudCover.read(buffer).equals(cover)&&buffer.readableBytes()==0,"a client is told of other clouds");
        helper.succeed();
    }

    /** a court keeps its ground and its middle clear */
    @GameTest(template="empty") public static void theCourtHasOnlyARing(GameTestHelper helper) {
        var court=new CloudPeaks(0,0,280,1,70,true,5,(x,z)->1);
        helper.assertTrue(court.great()==null&&court.change(150,0)==0,"the court's ground changed");
        var ring=court.pillars(-400,-400,800);
        helper.assertTrue(ring.size()>=8,"only "+ring.size()+" pillars");
        for(var p:ring)for(int k=0;k<32;k++){
            int x=(int)(Math.cos(k*Math.PI/16)*92),z=(int)(Math.sin(k*Math.PI/16)*92);
            helper.assertTrue(court.stone(p,x,p.foot()+30,z)<=0,"a pillar stands in the court: "+p);
        }
        helper.succeed();
    }

    /** the crown of the great pillar, laid on empty ground far off: its chest, and open sky over it */
    @GameTest(template="empty",timeoutTicks=200) public static void theGreatPillarsCrownIsDressed(GameTestHelper helper) {
        var level=helper.getLevel();var land=new CloudPeaks(60008,60008,620,2,80,false,99,(x,z)->1);var great=land.great();
        for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)level.getChunk((great.x()>>4)+dx,(great.z()>>4)+dz);
        for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)CloudPeaksDecor.decorate(level,level.getChunk((great.x()>>4)+dx,(great.z()>>4)+dz),land);
        var chest=level.getBlockEntity(new BlockPos(great.x(),great.top()+1,great.z()));
        helper.assertTrue(chest instanceof ChestBlockEntity,"no chest on the crown: "+chest);
        var tag=chest.saveWithoutMetadata();var table=new net.minecraft.resources.ResourceLocation(tag.getString("LootTable"));
        helper.assertTrue(level.getServer().getLootData().getLootTable(table)!=net.minecraft.world.level.storage.loot.LootTable.EMPTY,"nothing is known of "+table);
        helper.assertTrue(level.isEmptyBlock(new BlockPos(great.x(),great.top()+2,great.z())),"the chest cannot be opened");
        for(int y=great.top()+2;y<level.getMaxBuildHeight();y++)helper.assertTrue(level.isEmptyBlock(new BlockPos(great.x(),y,great.z())),"something hangs over the crown at y="+y);
        helper.succeed();
    }
}
