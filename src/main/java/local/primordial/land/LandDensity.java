package local.primordial.land;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.DensityFunction;

/**
 * The overworld's ground with the guardians' lands laid into it. It stands round the noise router's final density (whose
 * sign says stone or air) and round its first rough density (from which the game reckons the surface and the ground
 * water), so caves, water, structures and anything that asks for a height all follow. Away from the lands both answer
 * exactly as before.
 *
 * The game maps the router afresh for each chunk it makes; each copy keeps that chunk's columns, and one thread uses it.
 * The copy in the router itself is shared, and keeps nothing.
 */
public final class LandDensity implements DensityFunction {
    /** finds the land that reaches into a chunk, or null */
    @FunctionalInterface public interface Lands {LandShape at(int chunkX,int chunkZ);}
    /** density for each block above or below the surface; the game's own is about as steep */
    private static final double STEEP=0.07;
    /** the height at which the game's own rough density counts as ground */
    private static final double ROUGH=0.390625;

    private final DensityFunction whole,rough;
    private final boolean surface,shared;
    private final Lands lands;
    private long chunk=Long.MIN_VALUE;
    private LandShape land;
    private List<LandShape.Rock> rocks=List.of();
    private Column[] columns;
    private Node[] nodes;

    private LandDensity(DensityFunction whole,DensityFunction rough,boolean surface,boolean shared,Lands lands) {
        this.whole=whole;this.rough=rough;this.surface=surface;this.shared=shared;this.lands=lands;
    }
    /** round the final density; rough is the router's untouched initial density */
    public static DensityFunction ground(DensityFunction whole,DensityFunction rough,Lands lands) {return new LandDensity(whole,rough,false,true,lands);}
    /** round the initial density */
    public static DensityFunction surface(DensityFunction rough,Lands lands) {return new LandDensity(rough,rough,true,true,lands);}

    /** a corner of the four-block grid: how far the ground has changed, and how high the overworld would have laid it */
    private record Node(double change,double before) {}
    /** where the new ground ends: nothing stands above cut, and below fill all is filled (down to the old surface) */
    private record Column(double cut,double fill,double before,double level,LandShape.Rock[] rocks) {}
    private static final Column PLAIN=new Column(0,0,0,0,null);
    private static final double NEVER=10000;

    @Override public double compute(FunctionContext at) {
        if(surface&&!shared){
            // the game steps down a column asking only whether this passes ROUGH: where the ground has changed its own answer is not needed
            var column=columnAt(at.blockX(),at.blockZ());
            return column==PLAIN?whole.compute(at):at.blockY()<=column.level?ROUGH+0.05:ROUGH-0.05;
        }
        return change(at,whole.compute(at));
    }
    @Override public void fillArray(double[] values,ContextProvider places) {
        whole.fillArray(values,places);
        if(values.length==0)return;
        // most cells lie in chunks with no land in them: known by their first and last block
        if(!shared){
            var at=places.forIndex(values.length-1);int lastX=at.blockX()>>4,lastZ=at.blockZ()>>4;
            at=places.forIndex(0);
            if(at.blockX()>>4==lastX&&at.blockZ()>>4==lastZ){enter(lastX,lastZ);if(land==null)return;}
        }
        for(int i=0;i<values.length;i++)values[i]=change(places.forIndex(i),values[i]);
    }
    private void enter(int chunkX,int chunkZ) {
        long key=net.minecraft.world.level.ChunkPos.asLong(chunkX,chunkZ);
        if(key==chunk)return;
        chunk=key;land=lands.at(chunkX,chunkZ);columns=null;nodes=null;
        if(land!=null&&surface&&land.onlyRaised())land=null;   // an island: the water round it is reckoned from the sea floor as it was
        if(land!=null){rocks=surface?List.of():land.rocks(chunkX<<4,chunkZ<<4,16);columns=new Column[256];nodes=new Node[25];}
    }
    private double change(FunctionContext at,double was) {
        int x=at.blockX(),y=at.blockY(),z=at.blockZ();
        if(shared){   // asked straight from the router (the debug screen): nothing kept
            var once=new LandDensity(whole,rough,surface,false,lands);
            return once.change(at,was);
        }
        var column=columnAt(x,z);
        if(column==PLAIN)return was;
        if(surface)return y<=column.level?ROUGH+0.05:ROUGH-0.05;
        double d=was;
        if(column.fill>column.before&&y>=column.before)d=Math.max(d,density(column.fill-y));
        if(y>column.cut-10)d=Math.min(d,density(column.cut-y));
        if(column.rocks!=null)for(var r:column.rocks){
            if(y<r.low()||y>r.high())continue;
            if(r.hollow())d=Math.min(d,density(-r.depth(x,y,z)));
            else if(y>column.level-6)d=Math.max(d,density(r.depth(x,y,z)));
        }
        return d;
    }
    private Column columnAt(int x,int z) {
        enter(x>>4,z>>4);
        if(land==null)return PLAIN;
        int k=(x&15)<<4|z&15;var column=columns[k];
        if(column==null)columns[k]=column=column(x,z);
        return column;
    }
    private static double density(double blocks) {return Mth.clamp(blocks*STEEP,-0.5,0.5);}

    private Column column(int x,int z) {
        // between the corners of the four-block grid the change runs evenly
        int bx=(x&15)>>2,bz=(z&15)>>2,ox=x&~15,oz=z&~15;double tx=(x&3)/4.0,tz=(z&3)/4.0;
        Node a=node(ox,oz,bx,bz),b=tx==0?a:node(ox,oz,bx+1,bz),c=tz==0?a:node(ox,oz,bx,bz+1),d=tx==0?c:tz==0?b:node(ox,oz,bx+1,bz+1);
        double change=Mth.lerp2(tx,tz,a.change,b.change,c.change,d.change);
        LandShape.Rock[] near=null;
        if(!rocks.isEmpty()){
            var list=new ArrayList<LandShape.Rock>(2);
            for(var r:rocks)if(r.over(x,z))list.add(r);
            if(!list.isEmpty())near=list.toArray(LandShape.Rock[]::new);
        }
        if(change<=0.001)return near==null?PLAIN:new Column(NEVER,-NEVER,-NEVER,-NEVER,near);   // only a rock, on ground left alone
        double before=Mth.lerp2(tx,tz,a.before,b.before,c.before,d.before),ground=surface?land.reckoned(x,z):land.ground(x,z),off=1-change;
        if(land.onlyRaised()&&ground<before-10)return near==null?PLAIN:new Column(NEVER,-NEVER,before-10,before-10,near);
        // the rough surface lies some blocks under the true one, more under peaks: near the edge the cut starts well above
        double cut=Mth.lerp(change,before+24+80*off*off*off*off,ground),fill=Mth.lerp(change,before-10,ground);
        double level=ground<before?Math.min(before,cut-8):Math.max(before,fill-8);
        return new Column(land.onlyRaised()?NEVER:cut,fill,before-10,level,near);
    }
    private Node node(int ox,int oz,int nx,int nz) {
        int k=nx*5+nz;var node=nodes[k];
        if(node==null){
            int x=ox+nx*4,z=oz+nz*4;double change=land.change(x,z);
            nodes[k]=node=new Node(change,land.court?0:before(x,z));
        }
        return node;
    }
    /** the overworld's own rough surface, to the eight blocks the game itself uses; the rough density only falls with height, so by halves */
    private double before(int x,int z) {
        int low=-5,high=41;   // in eights: ground at or below low, none at high
        while(high-low>1){int y=(low+high)>>1;if(rough.compute(new SinglePointContext(x,y*8,z))>ROUGH)low=y;else high=y;}
        return low*8;
    }

    @Override public DensityFunction mapAll(Visitor visitor) {
        var mapped=whole.mapAll(visitor);
        return visitor.apply(new LandDensity(mapped,surface?mapped:rough.mapAll(visitor),surface,false,lands));
    }
    @Override public double minValue() {return Math.min(whole.minValue(),-0.5);}
    @Override public double maxValue() {return Math.max(whole.maxValue(),0.5);}
    @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() {throw new UnsupportedOperationException("the guardians' lands are laid in as the level is made and never saved");}
}
