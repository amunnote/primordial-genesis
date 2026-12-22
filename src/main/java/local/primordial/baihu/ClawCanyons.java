package local.primordial.baihu;

import java.util.ArrayList;
import java.util.List;
import local.primordial.land.LandShape;
import local.primordial.land.Scatter;
import net.minecraft.util.Mth;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;

/**
 * The ground of one White Tiger land: a high pale plateau torn by claw marks. Each mark is a canyon that opens gently at
 * both ends, so one can walk in; four side by side cross the heart of the land, with a great blade of rock standing on the
 * ridge between the middle two, and lesser sets lie about it. Bridges of rock are left across the canyons, and thin stone
 * blades stand on the plateau, all along the way the claws went.
 *
 * Round the living tiger's court there is only a ring of blades, on the ground as it was.
 */
public final class ClawCanyons extends LandShape {
    /** the height of the canyons' floors, and of the plateau */
    public static final int FLOOR=68,PLATEAU=128;
    private static final double FADE=120;

    /** one claw mark: a bowed line, pointed at both ends */
    public record Gash(double x,double z,double hx,double hz,double length,double wide,double bow,double deep) {
        /** along the mark from its middle, -1 to 1 */
        double along(double px,double pz) {return ((px-x)*hx+(pz-z)*hz)*2/length;}
        /** from the middle line, to one side or the other */
        double across(double px,double pz,double t) {return (pz-z)*hx-(px-x)*hz-bow*(1-t*t);}
        double half(double t) {return Math.abs(t)>=1?0:wide*Math.pow(1-t*t,0.55);}
        /** a place on its middle line */
        double[] at(double t) {double u=t*length/2,v=bow*(1-t*t);return new double[]{x+hx*u-hz*v,z+hz*u+hx*v};}
    }
    /** marks torn by one blow */
    public record Set(int x,int z,double reach,List<Gash> gashes) implements Scatter.Placed {}

    private final int floor;
    /** the way the claws went over the whole land */
    public final double heading;
    private final double hx,hz;
    private final int[] heart;
    private final int base;
    public final List<Gash> great;
    public final Peak peak;
    private final Scatter<Set> sets;
    private final Scatter<Fin> fins;
    private final Scatter<Span> spans;
    private final List<Span> greatSpans;

    /** @param floor the height of the ground at the court (not used elsewhere) */
    public ClawCanyons(int x,int z,double radius,double phase,int floor,boolean court,long seed,Fit fit) {
        super(x,z,radius,phase,court,seed,fit);this.floor=floor;
        heading=phase*2.3;hx=Math.cos(heading);hz=Math.sin(heading);
        heart=court?null:heart(Math.min(250,radius*0.45),90);
        base=PLATEAU+2;
        great=heart==null?List.of():marks();
        peak=heart==null?null:new Peak(this,heart[0],heart[1],base,300);
        sets=new Scatter<>(360,210,this::tear);
        spans=new Scatter<>(120,30,this::leave);
        fins=new Scatter<>(court?44:34,40,this::raise);
        greatSpans=greatSpans();
    }

    // ------------------------------------------------------------------ the claw marks
    private List<Gash> marks() {
        double size=Mth.clamp(radius/620,0.85,1.15);var made=new ArrayList<Gash>();
        double[] aside={-152,-62,62,146},length={450,600,570,420},shift={-30,16,36,-8},wide={21,25,24,19};
        for(int k=0;k<4;k++){
            double cx=heart[0]+hx*shift[k]-hz*(aside[k]-34),cz=heart[1]+hz*shift[k]+hx*(aside[k]-34);
            made.add(new Gash(cx,cz,hx,hz,length[k]*size,wide[k],34,PLATEAU-FLOOR));
        }
        return List.copyOf(made);
    }
    private Set tear(int cellX,int cellZ) {
        if(court)return null;
        var r=random(cellX,cellZ,0xC1A3L);
        int px=cellX*360+90+r.nextInt(180),pz=cellZ*360+90+r.nextInt(180);
        double roll=r.nextDouble(),turn=heading+(r.nextDouble()-0.5)*1.5,length=170+90*r.nextDouble(),wide=7+3*r.nextDouble(),gap=wide*2+11+5*r.nextDouble();
        int count=3+r.nextInt(2);double reach=length/2+gap*2+12;
        if(roll>0.85||inside(px,pz)<reach*0.7+70||fit.at(px,pz)<0.9)return null;
        if(heart!=null){
            // the great marks keep their own ground
            double dx=px-heart[0],dz=pz-heart[1],u=Math.abs(dx*hx+dz*hz),v=Math.abs(dz*hx-dx*hz);
            if(u<330+reach*0.5&&v<200+reach*0.75)return null;
        }
        double tx=Math.cos(turn),tz=Math.sin(turn),bow=(r.nextBoolean()?1:-1)*(8+14*r.nextDouble());var made=new ArrayList<Gash>();
        for(int k=0;k<count;k++){
            double aside=(k-(count-1)/2.0)*gap,shift=(r.nextDouble()-0.5)*30,own=length*(k==0||k==count-1?0.78:1);
            made.add(new Gash(px+tx*shift-tz*aside,pz+tz*shift+tx*aside,tx,tz,own,wide*(0.85+0.3*r.nextDouble()),bow,own*0.13));
        }
        return new Set(px,pz,reach,List.copyOf(made));
    }

    // ------------------------------------------------------------------ the ground
    @Override public double change(int px,int pz) {
        if(court)return 0;
        double in=inside(px,pz);
        return in<=0?0:smooth(in/FADE)*fit.at(px,pz);
    }
    /** the plateau, as if nothing had torn it */
    public double plateau(double px,double pz) {
        double h=PLATEAU+7*rolling.getValue(px/150,pz/150)+2.5*rolling.getValue(px/38+40,pz/38-40);
        if(heart==null)return h;
        double dx=px-heart[0],dz=pz-heart[1],far=dx*dx+dz*dz;
        return far>110*110?h:Mth.lerp(smooth((Math.sqrt(far)-56)/50),base,h);
    }
    @Override public double ground(double px,double pz) {
        double top=plateau(px,pz),low=top;
        for(var g:great)low=Math.min(low,torn(g,px,pz,top));
        if(!court)for(var s:sets.touching((int)Math.floor(px),(int)Math.floor(pz),0))for(var g:s.gashes)low=Math.min(low,torn(g,px,pz,top));
        return low;
    }
    /** the ground in one mark: a cliff, a ledge, a second cliff and a slope of rubble down to the floor */
    private double torn(Gash g,double px,double pz,double top) {
        double t=g.along(px,pz);if(t<=-1||t>=1)return top;
        double off=Math.abs(g.across(px,pz,t));if(off>g.wide*1.5)return top;
        double half=g.half(t),worn=half/g.wide;
        half+=worn*(0.16*g.wide*rolling.getValue(px/24,pz/24)+1.1*rolling.getValue(px/7+9,pz/7));
        double in=half-off;if(in<=0)return top;
        double foot=Math.min(12,0.8*g.wide),q=in/foot*11,shelf=0.42+0.2*rolling.getValue(px/70-20,pz/70+20);
        double fall=q<1.6?q/1.6*shelf:q<4?shelf+0.05*(q-1.6)/2.4:q<5.6?shelf+0.05+(0.87-shelf)*(q-4)/1.6:q<11?0.92+0.08*(q-5.6)/5.4:1;
        double deep=(g.deep>=PLATEAU-FLOOR?top-FLOOR-2*rolling.getValue(px/33,pz/33):g.deep)*smooth((1-Math.abs(t))/0.55);
        return top-deep*fall;
    }
    @Override public double reckoned(double px,double pz) {return FLOOR;}
    /** whether a place lies in a canyon, this far under the plateau */
    public boolean torn(int px,int pz,double under) {return plateau(px,pz)-ground(px,pz)>under;}

    // ------------------------------------------------------------------ the rock that stands on it
    @Override public List<Rock> rocks(int minX,int minZ,int size) {
        var found=new ArrayList<Rock>(fins.touching(minX,minZ,size));
        if(court)return found;
        found.addAll(spans.touching(minX,minZ,size));
        for(var s:greatSpans)if(Scatter.near(s,minX,minZ,size))found.add(s);
        if(peak!=null&&Scatter.near(peak,minX,minZ,size)){found.add(peak);found.add(peak.cleft);}
        return found;
    }

    /** a thin blade of stone, curved like a claw: its back sweeps up and over, its edge leans out under the point */
    public record Fin(ClawCanyons land,int x,int z,double hx,double hz,double length,double thick,double bow,int foot,int height) implements Rock,Scatter.Placed {
        @Override public double reach() {return length+thick+3;}
        @Override public boolean over(int px,int pz) {double dx=px-x,dz=pz-z;return Math.abs(dx*hx+dz*hz)<=length&&Math.abs(dz*hx-dx*hz)<thick+Math.abs(bow)+2;}
        @Override public int low() {return foot-(land.court?44:24);}   // round a court one may stand in the shallows
        @Override public int high() {return foot+height+1;}
        @Override public double depth(int px,int py,int pz) {
            double dx=px-x,dz=pz-z,s=(dx*hx+dz*hz)/length;if(s<=-1||s>=1)return -8;
            double up=Mth.clamp((double)(py-foot)/height,0,1);if(up>=1)return -8;
            double half=0.72*(1-Math.pow(up,1.6)),q=Math.abs(s+0.25-Math.pow(up,1.8))/half,v=(dz*hx-dx*hz)-bow*s*s;if(q>1.6)return -8;
            double wide=thick*(1.1-0.6*up)*Math.min(1,2.4*(1-q)+0.15)+(py<foot+5?(foot+5-py)*0.15:0)+0.5*land.grain(px/6.0,py/16.0,pz/6.0)-Math.abs(v);
            return Mth.clamp(Math.min(wide,(1-q)*half*length),-8,8);
        }
    }
    private Fin raise(int cellX,int cellZ) {
        var r=random(cellX,cellZ,0xF1A7L);int cell=court?44:34;
        int px=cellX*cell+6+r.nextInt(cell-12),pz=cellZ*cell+6+r.nextInt(cell-12);
        double roll=r.nextDouble(),size=r.nextDouble(),turn=heading+(r.nextDouble()-0.5)*0.4,bow=(r.nextDouble()-0.5)*7;
        double in=inside(px,pz);
        if(court){
            double dx=px-x,dz=pz-z,far=Math.sqrt(dx*dx+dz*dz),length=11+9*size;
            if(in<14||far-length<COURT_CLEAR||roll>0.7)return null;
            turn=Math.atan2(dz,dx)+1.2;   // set round the court like the blades of a wheel
            return new Fin(this,px,pz,Math.cos(turn),Math.sin(turn),length,2.6+1.8*size,bow*0.6,floor,(int)(34+34*size));
        }
        double crowd=rolling.getValue(px/190.0+7,pz/190.0-7);   // whole ranks of them, and open ground between
        if(in<60||roll>0.26+0.75*crowd||fit.at(px,pz)<0.9)return null;
        double length=9+17*size*size+4*r.nextDouble(),thick=1.5+1.5*size;int height=(int)(14+44*size*size+10*r.nextDouble());
        if(heart!=null){double dx=px-heart[0],dz=pz-heart[1];if(dx*dx+dz*dz<105*105)return null;}
        var c=Math.cos(turn);var s=Math.sin(turn);
        for(double t=-1.1;t<=1.1;t+=0.55)for(int side=-1;side<=1;side++){
            double fx=px+c*length*t-s*side*(thick+3),fz=pz+s*length*t+c*side*(thick+3);
            if(torn((int)fx,(int)fz,1))return null;
        }
        return new Fin(this,px,pz,c,s,length,thick,bow,(int)Math.round(plateau(px,pz)),height);
    }

    /** rock left across a canyon, as high as the plateau and flat to walk on, arched beneath */
    public record Span(ClawCanyons land,int x,int z,double hx,double hz,double span,double wide,double thick) implements Rock,Scatter.Placed {
        @Override public double reach() {return span+wide+4;}
        @Override public boolean over(int px,int pz) {double dx=px-x,dz=pz-z;return Math.abs(dx*hx+dz*hz)<span+2&&Math.abs(dz*hx-dx*hz)<wide+3;}
        @Override public int low() {return FLOOR;}
        @Override public int high() {return PLATEAU+12;}
        @Override public double depth(int px,int py,int pz) {
            double dx=px-x,dz=pz-z,u=Math.abs(dx*hx+dz*hz)/span,v=Math.abs(dz*hx-dx*hz),top=land.plateau(px,pz)-py;
            double hang=py-(land.plateau(px,pz)-thick-26*Math.pow(Math.min(1.1,u),2.6))+1.6*land.grain(px/8.0,py/8.0,pz/8.0);
            double side=wide*(1+0.45*u*u)-v+1.2*land.grain(px/9.0+5,py/12.0,pz/9.0);
            return Mth.clamp(Math.min(top,Math.min(hang,side)),-8,8);
        }
    }
    private Span span(Gash g,double t,double wide,double thick) {
        var at=g.at(t);double half=g.half(t)*1.2+3;
        // square across the mark where it bows
        double slope=-4*g.bow*t/g.length,fx=g.hx-g.hz*slope,fz=g.hz+g.hx*slope,l=Math.hypot(fx,fz);
        return new Span(this,(int)Math.round(at[0]),(int)Math.round(at[1]),-fz/l,fx/l,half,wide,thick);
    }
    private List<Span> greatSpans() {
        var made=new ArrayList<Span>();if(great.isEmpty())return made;
        var r=random(3,5,0x5BA2L);
        for(int k=0;k<4;k++)for(int side=-1;side<=1;side+=2)
            if(k==1||k==2||(side>0)==(k==0))made.add(span(great.get(k),side*(0.2+0.26*r.nextDouble()),4+2*r.nextDouble(),5+2*r.nextDouble()));
        return List.copyOf(made);
    }
    /** one across a lesser mark, in some of the cells it passes */
    private Span leave(int cellX,int cellZ) {
        if(court)return null;
        var r=random(cellX,cellZ,0x5BA3L);if(r.nextInt(3)!=0)return null;
        int mx=cellX*120+60,mz=cellZ*120+60;double t=(r.nextDouble()-0.5)*0.6;int pick=r.nextInt(4);
        for(var s:sets.touching(mx,mz,0)){
            var g=s.gashes.get(pick%s.gashes.size());var made=span(g,t,2.6+1.4*r.nextDouble(),3.4);
            if(Math.floorDiv(made.x,120)==cellX&&Math.floorDiv(made.z,120)==cellZ)return made;
        }
        return null;
    }

    /**
     * the great blade: two broad faces meeting in an edge on either side, curving to a point; three claw marks run down
     * across each face, and a cleft goes through its foot
     */
    public static final class Peak implements Rock,Scatter.Placed {
        static final double LENGTH=64,THICK=18;
        private final ClawCanyons land;public final int x,z,foot,top;public final Rock cleft=new Cleft();
        Peak(ClawCanyons land,int x,int z,int foot,int top) {this.land=land;this.x=x;this.z=z;this.foot=foot;this.top=top;}
        @Override public int x() {return x;}
        @Override public int z() {return z;}
        @Override public double reach() {return LENGTH+26;}
        @Override public int low() {return foot-20;}
        @Override public int high() {return top+1;}
        private double u(double px,double pz) {return (px-x)*land.hx+(pz-z)*land.hz;}
        private double v(double px,double pz) {return (pz-z)*land.hx-(px-x)*land.hz;}
        @Override public boolean over(int px,int pz) {return Math.abs(u(px,pz))<LENGTH+24&&Math.abs(v(px,pz))<THICK+16;}
        @Override public double depth(int px,int py,int pz) {
            double h=Mth.clamp((double)(py-foot)/(top-foot),0,1);if(py>=top)return top-py-0.5;
            double long_=LENGTH*Math.pow(1-h,0.62)+(py<foot+14?(foot+14-py)*0.7:0),thick=THICK*Math.pow(1-h,0.72)+(py<foot+16?(foot+16-py)*0.45:0);
            double s=(u(px,pz)-30*h*h)/long_,v=v(px,pz)-4*Math.sin(h*3);
            if(Math.abs(s)>=1)return Math.max(-8,(1-Math.abs(s))*long_-0.2);
            // hollow-ground: the faces curve in toward the edges
            double face=thick*Math.pow(1-Math.abs(s),0.82);
            double d=face-Math.abs(v);
            if(d>-4&&d<7){
                double worn=Math.min(1,face/6);
                d+=worn*(1.7*land.grain(px/13.0,py/30.0,pz/13.0)+0.8*land.grain(px/5.0,py/11.0,pz/5.0));
                // the claws: slanting down across the face
                double slant=(py-foot)*0.42+u(px,pz)+(v>0?0:9);
                for(int k=0;k<3;k++){double w=Math.abs(slant-(34+k*15)-3*Math.sin(py/17.0));if(w<3.4&&h>0.12&&h<0.72)d-=worn*3.2*(1-w/3.4)*smooth(Math.min(h-0.12,0.72-h)*9);}
            }
            return Mth.clamp(d,-8,8);
        }
        /** the way through, and the room at its middle */
        private final class Cleft implements Rock {
            @Override public boolean hollow() {return true;}
            @Override public boolean over(int px,int pz) {double u=Math.abs(u(px,pz)),v=Math.abs(v(px,pz));return u<12&&v<THICK+16;}
            @Override public int low() {return foot+1;}
            @Override public int high() {return foot+44;}
            @Override public double depth(int px,int py,int pz) {
                double up=py-foot,u=u(px,pz)-1.6*Math.sin(v(px,pz)/7.0),v=v(px,pz);
                double slit=2.9*(1-Math.pow(up/44,1.6))+0.5*land.grain(px/6.0,py/9.0,pz/6.0)-Math.abs(u);
                double room=9.5-Math.sqrt(u*u+v*v*0.9+Math.max(0,up-4)*Math.max(0,up-4)*1.3);
                return Mth.clamp(Math.max(slit,room),-8,8);
            }
        }
    }
    @Override public int[] landmark() {return heart==null?null:new int[]{heart[0],heart[1]};}
    int floor() {return floor;}
    /** whether a place is part of a bridge of rock across a canyon */
    boolean spanned(int px,int py,int pz) {
        for(var s:greatSpans)if(s.over(px,pz)&&s.depth(px,py,pz)>0)return true;
        for(var s:spans.touching(px,pz,0))if(s.over(px,pz)&&s.depth(px,py,pz)>0)return true;
        return false;
    }
    /** the height of the ground under the great blade */
    public int foot() {return base;}

    // ------------------------------------------------------------------ the look of the rock
    /** 0 pale rock, 1 its greyer beds, 2 a dark stripe, 3 the edge of one: a tiger's coat, running down the cliffs */
    public int bed(int px,int py,int pz) {
        double sway=5*Math.sin(py/11.0+rolling.getValue(px/40.0,pz/40.0)*4);
        double f=rough.getValue((px+sway)/9.0,py/75.0,(pz-sway)/9.0)+0.28*rolling.getValue(px/60.0+80,pz/60.0);
        if(f>0.52)return 2;
        if(f>0.42)return 3;
        return (mix(Math.floorDiv(py+(int)(2.5*rolling.getValue(px/50.0,pz/50.0)),4)*31L,11)%100)<24?1:0;
    }
    @Override public void dress(WorldGenLevel level,ChunkAccess chunk) {ClawCanyonsDecor.dress(level,chunk,this);}
}
