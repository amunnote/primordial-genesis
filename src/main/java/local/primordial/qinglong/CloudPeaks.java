package local.primordial.qinglong;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import local.primordial.land.LandShape;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;

/**
 * The shape of one Azure Dragon land: a low forest floor, stone pillars standing out of it through a sea of clouds, and
 * at its heart a great peak: one broad pillar, lesser ones grown together with it at every height, and a ledge that winds
 * up round it from the ground to the crown, through the lesser ones by tunnels. CloudPeaksDecor dresses it, and the client
 * draws the clouds.
 *
 * Round the living dragon's court there is only a ring of pillars, on the ground as it was.
 */
public final class CloudPeaks extends LandShape {
    /** each cell of this many blocks a side may hold one pillar */
    static final int CELL=46;
    /** how far in from the edge the ground has wholly changed */
    static final double FADE=110;
    /** the top of a pillar never passes this */
    static final int HIGHEST=264;
    /** the ledge up the great pillar: how often it goes round, how wide it is, and the open height over it */
    private static final double ROUNDS=2.6,LEDGE=4.2;
    private static final int HEADROOM=6;

    /** one stone pillar; its outline is an ellipse with a wavering edge */
    public record Pillar(int x,int z,double radius,double stretch,double turn,int foot,int top,double phase,boolean great) {
        /** the farthest any of its stone lies from its axis */
        public double reach() {return radius*stretch*1.3*1.27+5;}
        /** its half-width toward (dx,dz), halfway up */
        double rim(double dx,double dz) {
            double a=Math.atan2(dz,dx)-turn,c=Math.cos(a)*radius,s=Math.sin(a)*radius*stretch,wide=radius*stretch*radius/Math.sqrt(c*c+s*s);
            // a few blunt corners rather than a round
            return wide*(1+(great?0.45:1)*(0.13*Math.sin(3*a+phase*2)+0.09*Math.sin(5*a+phase)+0.05*Math.sin(8*a+phase*3)));
        }
        /** how much of its rim it keeps at this height, before the courses and the weather */
        double taper(double up) {up=Mth.clamp(up,0,1);return great?1.16-0.50*up:1.10-0.36*up;}
        /** the height of its crown at this distance from the axis, in units of the rim */
        double crown(double share) {return top-(great?3:4)*share*share;}
    }

    public final int floor;
    private final ConcurrentHashMap<Long,Pillar> pillars=new ConcurrentHashMap<>();
    private static final Pillar NONE=new Pillar(0,0,0,1,0,0,0,0,false);
    private final Pillar great;
    /** the lesser pillars grown together with the great one */
    private final List<Pillar> shoulders;

    /** @param floor the height of the forest floor, or of the ground at the court */
    public CloudPeaks(int x,int z,double radius,double phase,int floor,boolean court,long seed,Fit fit) {
        super(x,z,radius,phase,court,seed,fit);this.floor=floor;
        int[] heart=court?null:heart(160,50);
        great=heart==null?null:new Pillar(heart[0],heart[1],32,1.08,phase,floor,Math.min(HIGHEST,floor+184),phase*5,true);
        shoulders=great==null?List.of():shoulders();
    }
    private List<Pillar> shoulders() {
        var r=new java.util.Random(seed^0x5A0DL);var made=new ArrayList<Pillar>();double from=r.nextDouble()*6.28,tall=great.top-great.foot;
        for(int k=0;k<6;k++){
            double a=from+k*Math.PI/3+(r.nextDouble()-0.5)*0.5,wide=10+5*r.nextDouble(),far=great.radius*(0.98+0.16*r.nextDouble());
            made.add(new Pillar(great.x+(int)Math.round(Math.cos(a)*far),great.z+(int)Math.round(Math.sin(a)*far),wide,1+0.3*r.nextDouble(),a,floor,
                great.foot+(int)(tall*(0.42+0.09*(k*5%6)+0.06*r.nextDouble())),r.nextDouble()*6.28,false));
        }
        return List.copyOf(made);
    }

    /** where the clouds lie */
    public int clouds() {return floor+62;}
    /** the great pillar at the heart, or null (round a court, or where the land has no fit ground for one) */
    public Pillar great() {return great;}
    @Override public int[] landmark() {return great==null?null:new int[]{great.x,great.z};}
    @Override public void dress(WorldGenLevel level,ChunkAccess chunk) {CloudPeaksDecor.decorate(level,chunk,this);}
    /** the height of the ledge's floor on this side of the great pillar, in the round that lies nearest this height */
    double path(double dx,double dz,double py) {
        double rise=(great.top-great.foot)/ROUNDS,turn=(Math.atan2(dz,dx)-phase)/(2*Math.PI);turn-=Math.floor(turn);
        return great.foot+rise*(turn+Math.rint((py-great.foot)/rise-turn));
    }

    @Override public double change(int px,int pz) {
        if(court)return 0;
        double in=inside(px,pz);
        if(in<=0)return 0;
        return smooth(in/FADE)*fit.at(px,pz);
    }
    /** the height of the forest floor */
    @Override public double ground(double px,double pz) {return floor+7*rolling.getValue(px/95,pz/95)+2.5*rolling.getValue(px/31+40,pz/31-40);}

    /** a pillar's stone, for the ground */
    private record Standing(CloudPeaks land,Pillar p) implements Rock {
        @Override public boolean over(int px,int pz) {double dx=px-p.x,dz=pz-p.z,r=p.reach();return dx*dx+dz*dz<r*r;}
        @Override public int low() {return land.court?land.floor-24:-64;}
        @Override public int high() {return p.top+1;}
        @Override public double depth(int px,int py,int pz) {return land.stone(p,px,py,pz);}
    }
    @Override public List<Rock> rocks(int minX,int minZ,int size) {
        var found=new ArrayList<Rock>();
        for(var p:pillars(minX,minZ,size))found.add(new Standing(this,p));
        return found;
    }

    // ------------------------------------------------------------------ the pillars
    /** the pillar of this cell, or null */
    public Pillar pillar(int cellX,int cellZ) {
        var found=pillars.computeIfAbsent(ChunkPos.asLong(cellX,cellZ),key->raise(cellX,cellZ));
        return found==NONE?null:found;
    }
    private Pillar raise(int cellX,int cellZ) {
        var r=random(cellX,cellZ,0x9E37L);
        int px=cellX*CELL+CELL/2+r.nextInt(27)-13,pz=cellZ*CELL+CELL/2+r.nextInt(27)-13;
        double roll=r.nextDouble(),size=r.nextDouble(),height=r.nextDouble(),low=r.nextDouble(),stretch=1+1.1*r.nextDouble()*r.nextDouble(),turn=r.nextDouble()*Math.PI,ph=r.nextDouble()*6.28;
        double in=inside(px,pz);
        if(in<(court?12:34))return NONE;
        double crowd=rolling.getValue(px/210.0+7,pz/210.0-7);   // crowds of them, and glades between
        double wide=Math.min(5.5+11.5*size*size,27/stretch);
        if(court){
            double dx=px-x,dz=pz-z,far=Math.sqrt(dx*dx+dz*dz);
            if(far-wide*stretch*1.3<COURT_CLEAR||roll>0.85||fit.at(px,pz)<0.5)return NONE;
            return new Pillar(px,pz,Math.min(wide,12),stretch,turn,floor,floor+70+(int)(55*height),ph,false);
        }
        if(roll>0.74+0.4*crowd||fit.at(px,pz)<0.75)return NONE;
        if(great!=null){double dx=px-great.x,dz=pz-great.z;if(Math.sqrt(dx*dx+dz*dz)<great.radius+26+wide*stretch)return NONE;}
        // most stand clear of the clouds; one in six stays under them
        double tall=low<0.17?32+24*height:76+30*crowd+62*height*height+wide*1.5;
        tall*=0.55+0.45*smooth((in-34)/170);
        int top=(int)Math.min(HIGHEST-14,ground(px,pz)+tall);
        return top<floor+22?NONE:new Pillar(px,pz,wide,stretch,turn,floor,top,ph,false);
    }
    /** every pillar that can reach into the square */
    public List<Pillar> pillars(int minX,int minZ,int size) {
        var found=new ArrayList<Pillar>();
        for(int cx=Math.floorDiv(minX-CELL,CELL);cx<=Math.floorDiv(minX+size+CELL,CELL);cx++)
            for(int cz=Math.floorDiv(minZ-CELL,CELL);cz<=Math.floorDiv(minZ+size+CELL,CELL);cz++){
                var p=pillar(cx,cz);if(p!=null&&touches(p,minX,minZ,size))found.add(p);
            }
        if(great!=null&&touches(great,minX,minZ,size))found.add(great);
        for(var p:shoulders)if(touches(p,minX,minZ,size))found.add(p);
        return found;
    }
    private static boolean touches(Pillar p,int minX,int minZ,int size) {
        double dx=Math.max(0,Math.max(minX-p.x,p.x-minX-size)),dz=Math.max(0,Math.max(minZ-p.z,p.z-minZ-size)),reach=p.reach();
        return dx*dx+dz*dz<reach*reach;
    }
    /** whether a place stands on a pillar, not on the ground */
    public boolean crown(int px,int py,int pz) {
        for(var p:pillars(px,pz,0))if(py>p.foot+20&&stone(p,px,py-1,pz)>0)return true;
        return false;
    }
    /** how deep in this pillar's stone the place lies, in blocks; below 0 outside it */
    public double stone(Pillar p,int px,int py,int pz) {
        double dx=px-p.x,dz=pz-p.z,far=Math.sqrt(dx*dx+dz*dz);
        if(far>p.reach())return -8;
        double rim=far<0.5?p.radius:p.rim(dx,dz),up=(double)(py-p.foot)/(p.top-p.foot);
        double under=p.crown(far/rim)-py;
        // a broken crown, lower toward the rim
        if(!p.great&&under<9)under-=3.2*Math.max(0,far/rim-0.25)*(1+rough.getValue(px/6.0,p.phase,pz/6.0));
        if(under<=0)return Math.max(-8,under);
        // spread at the foot, narrowing to the crown, and stepped in ledges like laid rock
        double plain=rim*(p.taper(up)+0.2*Math.exp(-Math.max(0,py-p.foot)/9.0)),wide=plain+rim*ledge(p,py)-far;
        // slender ones are weathered less, or they would come apart
        double worn=Math.min(1,rim/13);
        if(wide>-4.6*worn&&wide<4.6*worn)wide+=worn*(2.2*rough.getValue(px/5.0,py/60.0,pz/5.0)+2.3*rough.getValue(px/12.0,py/21.0,pz/12.0));
        if(p.great){
            // the way up: a shelf standing out of the rock, and the rock kept back above it
            double over=py-path(dx,dz,py-HEADROOM/2.0+2);
            if(over<=0&&over>-6)wide=Math.max(wide,plain+LEDGE+Math.min(0,over+2)*0.9-far);
            else if(over>0&&over<=HEADROOM)wide=Math.min(wide,plain+0.4-far);
        }else if(great!=null){
            // a tunnel for it through a lesser pillar
            double gx=px-great.x,gz=pz-great.z,out=Math.sqrt(gx*gx+gz*gz);
            if(out<great.radius*1.6+LEDGE&&out>great.radius*0.6){
                double over=py-path(gx,gz,py-HEADROOM/2.0+2),share=(double)(py-great.foot)/(great.top-great.foot);
                double wall=great.rim(gx,gz)*(great.taper(share)+0.2*Math.exp(-Math.max(0,py-great.foot)/9.0))+LEDGE+0.8;
                if(over>0&&over<=HEADROOM)wide=Math.min(wide,out-wall+0.8*Math.max(0,over-HEADROOM+2));
            }
        }
        return Mth.clamp(Math.min(wide,under),-8,8);
    }
    /** the courses of rock stand out or lie back by up to a tenth */
    private double ledge(Pillar p,int py) {
        int course=Math.floorDiv(py+(int)(p.phase*3),9);
        long h=(course*0x9E3779B97F4A7C15L)^seed^(p.x*31L+p.z);h^=h>>>29;h*=0xBF58476D1CE4E5B9L;h^=h>>>32;
        return ((h&1023)/1023.0-0.5)*0.17;
    }

    // ------------------------------------------------------------------ the bridges
    /** a hanging bridge from one pillar's crown to another's */
    public record Bridge(Pillar from,Pillar to,double startX,double startY,double startZ,double endX,double endY,double endZ,double sag) {
        double length() {return Math.hypot(endX-startX,endZ-startZ);}
        double height(double t) {return Mth.lerp(t,startY,endY)-sag*4*t*(1-t);}
    }
    private static final int[][] NEXT={{1,0},{0,1},{1,1},{1,-1}};
    private final ConcurrentHashMap<Long,List<Bridge>> bridges=new ConcurrentHashMap<>();
    /** the bridges that start from this cell's pillar */
    public List<Bridge> bridges(int cellX,int cellZ) {
        return court?List.of():bridges.computeIfAbsent(ChunkPos.asLong(cellX,cellZ),key->{
            var from=pillar(cellX,cellZ);if(from==null||from.top<clouds()+8)return List.of();
            var made=new ArrayList<Bridge>();
            for(var step:NEXT){
                var to=pillar(cellX+step[0],cellZ+step[1]);if(to==null||to.top<clouds()+8)continue;
                double dx=to.x-from.x,dz=to.z-from.z,far=Math.hypot(dx,dz),a=from.rim(dx,dz)*0.42,b=to.rim(-dx,-dz)*0.42,gap=far-a-b;   // well in over the crowns, whose rims are broken
                if(gap<14||gap>43||Math.abs(from.top-to.top)>gap*0.45)continue;
                if((mix(from.x*7L+to.x,from.z*13L+to.z)&7)>5)continue;
                double sx=from.x+dx/far*a,sz=from.z+dz/far*a,ex=to.x-dx/far*b,ez=to.z-dz/far*b,sy=from.crown(0.7),ey=to.crown(0.7);
                made.add(new Bridge(from,to,sx,sy,sz,ex,ey,ez,gap*0.1));
            }
            if(great!=null){
                // from the ledge of the great pillar, where it passes near this one's height
                double dx=from.x-great.x,dz=from.z-great.z,far=Math.hypot(dx,dz),up=Mth.clamp((double)(from.top-great.foot)/(great.top-great.foot),0,1);
                double a=great.rim(dx,dz)*great.taper(up)+LEDGE*0.45,b=from.rim(-dx,-dz)*0.42,gap=far-a-b,sy=path(dx,dz,from.top-2)-1,ey=from.crown(0.7);
                if(gap>10&&gap<50&&sy>clouds()&&sy<great.top-6&&Math.abs(sy-ey)<gap*0.5)
                    made.add(new Bridge(great,from,great.x+dx/far*a,sy,great.z+dz/far*a,from.x-dx/far*b,ey,from.z-dz/far*b,gap*0.08));
            }
            return List.copyOf(made);
        });
    }
}
