package local.primordial.land;

import com.mojang.logging.LogUtils;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.RandomState;
import org.slf4j.Logger;
import local.primordial.baihu.ClawCanyons;
import local.primordial.qinglong.CloudPeaks;
import local.primordial.qinglong.GuardianAnchors;
import local.primordial.qinglong.GuardianAnchors.Seat;
import local.primordial.qinglong.WorldConfig;
import local.primordial.xuanwu.TideIsles;
import local.primordial.zhuque.SunsetMesas;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;

/**
 * Which of a world's guardian lands have ground of their own (see LandShape), and the shape of each. The ground of a land
 * is one piece, so a land with any of its ground already made when a world first runs this version keeps the
 * overworld's hills for good; what had been made by then is written down once, with the seats. Ground made while a
 * kind of land is switched off counts the same once it is switched on again.
 */
public final class LandGrounds {
    private static final Logger LOGGER=LogUtils.getLogger();
    /** what was already made, for each kind that is switched on: for each region file, a bit for each four by four chunks */
    private static volatile Map<Seat,Map<Long,Long>> before=Map.of();
    private static volatile Climate.Sampler sampler;
    private static volatile List<LandShape> courts=List.of();
    private static volatile long seed;
    private static final ConcurrentHashMap<Long,Optional<LandShape>> LANDS=new ConcurrentHashMap<>();
    private LandGrounds() {}

    public static void clear() {before=Map.of();sampler=null;courts=List.of();LANDS.clear();}

    // ------------------------------------------------------------------ what had been made before
    /** read back, or found and written into the tag; true if the tag has to be saved */
    public static boolean remember(CompoundTag tag,Path regions) {
        var kinds=new EnumMap<Seat,Map<Long,Long>>(Seat.class);
        boolean changed=reckon(tag,regions,WorldConfig::shaped,kinds);
        before=Map.copyOf(kinds);
        return changed;
    }
    /** @param on which kinds are switched on; each of them gets its list, the others none */
    public static boolean reckon(CompoundTag tag,Path regions,Predicate<Seat> on,Map<Seat,Map<Long,Long>> lists) {
        Map<Long,Long> now=null;boolean changed=false;
        for(var kind:Seat.values()){
            // the second is what had been made when the kind was switched off: its own ground, or known already
            var key="GroundBefore"+switch(kind){case QINGLONG->"CloudPeaks";case BAIHU->"ClawCanyons";case ZHUQUE->"SunsetMesas";case XUANWU->"TideIsles";};var off=key+"WhenOff";
            boolean known=tag.contains(key),paused=tag.contains(off);
            if(on.test(kind)?!known||paused:known&&!paused){
                if(now==null)now=scan(regions);
                changed=true;
                if(!on.test(kind))tag.putLongArray(off,list(now));
                else if(!known)tag.putLongArray(key,list(now));
                else {
                    var all=new HashMap<>(read(tag.getLongArray(key)));var then=read(tag.getLongArray(off));
                    now.forEach((at,bits)->{long more=bits&~then.getOrDefault(at,0L);if(more!=0)all.merge(at,more,(a,b)->a|b);});
                    tag.putLongArray(key,list(all));tag.remove(off);
                }
            }
            if(on.test(kind))lists.put(kind,read(tag.getLongArray(key)));
        }
        return changed;
    }
    private static long[] list(Map<Long,Long> found) {
        var list=new long[found.size()*2];int n=0;
        for(var e:found.entrySet()){list[n++]=e.getKey();list[n++]=e.getValue();}
        return list;
    }
    /** whether a land of this kind keeps the overworld's hills: switched off as the world was opened, or partly made before */
    private static boolean plain(Seat kind,double x,double z,double within) {var list=before.get(kind);return list==null||made(list,x,z,within);}
    static Map<Long,Long> read(long[] list) {var map=new HashMap<Long,Long>();for(int i=0;i+1<list.length;i+=2)map.put(list[i],list[i+1]);return Map.copyOf(map);}
    /** a region file opens with the place of each of its 1024 chunks, 0 for one never made */
    public static Map<Long,Long> scan(Path regions) {
        var found=new HashMap<Long,Long>();
        if(!Files.isDirectory(regions))return found;
        try(var files=Files.list(regions)){
            for(var file:(Iterable<Path>)files::iterator){
                var name=file.getFileName().toString().split("\\.");
                if(name.length!=4||!name[0].equals("r")||!name[3].equals("mca"))continue;
                long bits=0;
                try(var in=new RandomAccessFile(file.toFile(),"r")){
                    if(in.length()<4096)continue;
                    var head=new byte[4096];in.readFully(head);
                    for(int k=0;k<1024;k++)if((head[k*4]|head[k*4+1]|head[k*4+2]|head[k*4+3])!=0)bits|=1L<<((k>>5>>2)*8+((k&31)>>2));
                }catch(java.io.IOException e){bits=-1;}   // unreadable: taken as made
                if(bits!=0)try{found.put(ChunkPos.asLong(Integer.parseInt(name[1]),Integer.parseInt(name[2])),bits);}catch(NumberFormatException ignored){}
            }
        }catch(java.io.IOException e){LOGGER.warn("Could not look through the regions already made",e);}
        return found;
    }
    /** whether any ground within this distance of the place had been made */
    public static boolean made(Map<Long,Long> made,double x,double z,double within) {
        for(var e:made.entrySet()){
            int rx=ChunkPos.getX(e.getKey())*512,rz=ChunkPos.getZ(e.getKey())*512;
            if(gap(x,rx,512)>within||gap(z,rz,512)>within)continue;
            for(int k=0;k<64;k++)if((e.getValue()>>>k&1)!=0){
                double dx=gap(x,rx+(k&7)*64,64),dz=gap(z,rz+(k>>3)*64,64);
                if(dx*dx+dz*dz<within*within)return true;
            }
        }
        return false;
    }
    private static double gap(double at,double from,double size) {return Math.max(0,Math.max(from-at,at-from-size));}

    // ------------------------------------------------------------------ the lands
    /** as the overworld is made: the router of its random state with the lands laid in */
    public static NoiseRouter lay(ChunkGenerator generator,RandomState state,LevelHeightAccessor heights) {
        var router=state.router();
        LANDS.clear();courts=List.of();sampler=state.sampler();seed=GuardianAnchors.seed();
        var rings=new ArrayList<LandShape>();boolean any=false;
        for(var kind:Seat.values()){
            if(!before.containsKey(kind))continue;
            any=true;
            var seat=GuardianAnchors.seat(kind);if(seat==null)continue;
            int x=seat.getMiddleBlockX(),z=seat.getMiddleBlockZ();
            if(plain(kind,x,z,GuardianAnchors.RADIUS*1.28))continue;
            int floor=generator.getBaseHeight(x,z,Heightmap.Types.OCEAN_FLOOR_WG,heights,state);
            rings.add(shape(kind,x,z,GuardianAnchors.RADIUS,GuardianAnchors.seatPhase(kind),floor,true,seed^0xC0427L,(px,pz)->climate(kind,px,pz)));
        }
        if(!any)return router;
        courts=List.copyOf(rings);
        DensityFunction rough=router.initialDensityWithoutJaggedness();
        return new NoiseRouter(router.barrierNoise(),router.fluidLevelFloodednessNoise(),router.fluidLevelSpreadNoise(),router.lavaNoise(),router.temperature(),router.vegetation(),
            router.continents(),router.erosion(),router.depth(),router.ridges(),LandDensity.surface(rough,LandGrounds::reaching),
            LandDensity.ground(router.finalDensity(),rough,LandGrounds::reaching),router.veinToggle(),router.veinRidged(),router.veinGap());
    }
    private static LandShape shape(Seat kind,int x,int z,double radius,double phase,int floor,boolean court,long seed,LandShape.Fit fit) {
        return switch(kind){
            case QINGLONG->new CloudPeaks(x,z,radius,phase,court?floor:80,court,seed,fit);
            case BAIHU->new ClawCanyons(x,z,radius,phase,floor,court,seed,fit);
            case ZHUQUE->new SunsetMesas(x,z,radius,phase,floor,court,seed,fit);
            case XUANWU->new TideIsles(x,z,radius,phase,floor,court,seed,fit);
        };
    }
    /** rivers and shores run through a land as they were (see GuardianAnchors.forced); its ground changes beside them */
    private static double climate(Seat kind,int x,int z) {
        var s=sampler;if(s==null)return 0;
        var at=new DensityFunction.SinglePointContext(x&~3,64,z&~3);
        double continent=s.continentalness().compute(at);
        if(kind==Seat.XUANWU)return LandShape.smooth((-0.2-continent)/0.06);
        double weird=Math.abs(s.weirdness().compute(at));
        return LandShape.smooth((continent+0.11)/0.07)*LandShape.smooth((weird-0.055)/0.09);
    }
    /** the courts keep their own ground, with a margin */
    private static double clearOfCourts(int x,int z) {
        double fit=1;
        for(var kind:Seat.values()){
            var seat=GuardianAnchors.seat(kind);if(seat==null)continue;
            double far=Math.hypot(x-seat.getMiddleBlockX(),z-seat.getMiddleBlockZ());
            fit*=LandShape.smooth((far-GuardianAnchors.RADIUS*1.27)/60);
        }
        return fit;
    }
    /** the shaped land of this 2560-block cell, or null */
    private static LandShape cell(int cellX,int cellZ) {
        return LANDS.computeIfAbsent(ChunkPos.asLong(cellX,cellZ),key->{
            var s=sampler;if(s==null)return Optional.empty();
            var land=GuardianAnchors.territory(cellX,cellZ,s);
            if(land==null||plain(land.seat(),land.x(),land.z(),land.radius()*1.28))return Optional.empty();
            var shape=shape(land.seat(),land.x(),land.z(),land.radius(),land.phase(),0,false,seed^key*0x9E3779B97F4A7C15L,(x,z)->climate(land.seat(),x,z)*clearOfCourts(x,z));
            var mark=shape.landmark();
            LOGGER.info("{} land shaped at {} {}, radius {}, {}",land.seat(),land.x(),land.z(),land.radius(),mark==null?"no landmark":"its landmark at "+mark[0]+" "+mark[1]);
            LOGGER.debug("{} land: phase {}, seed {}",land.seat(),land.phase(),shape.seed());
            return Optional.of(shape);
        }).orElse(null);
    }
    /** the land that reaches into this chunk, or null: a territory lies wholly inside its cell */
    public static LandShape reaching(int chunkX,int chunkZ) {
        int x=chunkX<<4,z=chunkZ<<4;
        for(var ring:courts)if(ring.near(x,z,16))return ring;
        if(sampler==null)return null;
        var land=cell(Math.floorDiv(x,GuardianAnchors.CELL),Math.floorDiv(z,GuardianAnchors.CELL));
        return land!=null&&land.near(x,z,16)?land:null;
    }
    /** the shape of the land here if it is of this kind, or null */
    public static <T extends LandShape> T here(Class<T> kind,net.minecraft.core.BlockPos p) {
        var land=reaching(p.getX()>>4,p.getZ()>>4);
        return kind.isInstance(land)?kind.cast(land):null;
    }
    /** whether a small landmark would stand on a land's free rock or crowd its great one; the cloud peaks see to their own */
    public static boolean taken(net.minecraft.core.BlockPos p) {
        var land=reaching(p.getX()>>4,p.getZ()>>4);if(land==null||land instanceof CloudPeaks)return false;
        if(land instanceof TideIsles isles)return isles.fairway(p.getX(),p.getZ());
        var mark=land.landmark();
        if(mark!=null){double dx=p.getX()-mark[0],dz=p.getZ()-mark[1];if(dx*dx+dz*dz<44*44)return true;}
        double ground=land.court?-1000:land.ground(p.getX(),p.getZ())+1;
        if(p.getY()-1>ground)for(var r:land.rocks(p.getX(),p.getZ(),0))
            if(!r.hollow()&&r.over(p.getX(),p.getZ())&&p.getY()-1>=r.low()&&r.depth(p.getX(),p.getY()-1,p.getZ())>0)return true;
        return false;
    }
    /** before a chunk's own features: its ground is dressed */
    public static void dress(WorldGenLevel level,ChunkAccess chunk) {
        var at=chunk.getPos();var land=reaching(at.x,at.z);
        if(land!=null)land.dress(level,chunk);
    }
    /** every land of clouds within this distance of a place, for what a player should see */
    public static List<CloudPeaks> clouds(double x,double z,double within) {
        var found=new ArrayList<CloudPeaks>();
        if(sampler==null)return found;
        for(var ring:courts)if(ring instanceof CloudPeaks peaks&&peaks.inside(x,z)>-within)found.add(peaks);
        for(int cx=(int)Math.floor((x-within)/GuardianAnchors.CELL);cx<=(int)Math.floor((x+within)/GuardianAnchors.CELL);cx++)
            for(int cz=(int)Math.floor((z-within)/GuardianAnchors.CELL);cz<=(int)Math.floor((z+within)/GuardianAnchors.CELL);cz++){
                if(cell(cx,cz) instanceof CloudPeaks peaks&&peaks.inside(x,z)>-within)found.add(peaks);
            }
        return found;
    }
}
