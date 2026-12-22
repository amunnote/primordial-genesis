package local.primordial.zhuque;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.util.Mth;

/**
 * The shape of the one giant wutong: a buttressed trunk, a root winding up round it like a stair to the fork, great limbs
 * spreading from there, and clouds of leaves at their ends. In the fork lies an old nest. It is worked out from the seed
 * alone, so that each chunk can lay its own slice.
 */
public final class GreatWutong {
    /** a limb from one place to another, thinner toward its end */
    public record Limb(double x,double y,double z,double toX,double toY,double toZ,double thick,double end) {
        double low() {return Math.min(y,toY)-Math.max(thick,end)-1;}
        double high() {return Math.max(y,toY)+Math.max(thick,end)+1;}
        public boolean touches(int minX,int minZ,int size) {
            double w=Math.max(thick,end)+1;
            return Math.max(x,toX)+w>=minX&&Math.min(x,toX)-w<=minX+size&&Math.max(z,toZ)+w>=minZ&&Math.min(z,toZ)-w<=minZ+size;
        }
        public double depth(double px,double py,double pz) {
            double ax=toX-x,ay=toY-y,az=toZ-z,t=Mth.clamp(((px-x)*ax+(py-y)*ay+(pz-z)*az)/(ax*ax+ay*ay+az*az),0,1);
            double dx=px-x-ax*t,dy=py-y-ay*t,dz=pz-z-az*t;
            return Mth.lerp(t,thick,end)-Math.sqrt(dx*dx+dy*dy+dz*dz);
        }
        /** 0 east and west, 1 up, 2 north and south */
        public int axis() {double ax=Math.abs(toX-x),ay=Math.abs(toY-y),az=Math.abs(toZ-z);return ay>Math.max(ax,az)*1.1?1:ax>az?0:2;}
    }
    /** a cloud of leaves, flatter beneath than above */
    public record Crown(double x,double y,double z,double wide,double tall) {
        public double share(double px,double py,double pz) {
            double dy=(py-y)/(py<y?tall*0.55:tall),dx=(px-x)/wide,dz=(pz-z)/wide;return dx*dx+dy*dy+dz*dz;
        }
    }
    /** how far the leaves can reach from the trunk */
    public static final int REACH=104;
    /** the height of the fork over the ground, and the stair's turns up to it */
    public static final int FORK=64;
    private static final double TURNS=1.9;
    public final int x,z,foot;
    private final double phase;
    public final List<Limb> limbs;
    public final List<Crown> crowns;

    /** @param foot the height of the ground it stands on */
    public GreatWutong(int x,int z,int foot,long seed) {
        this.x=x;this.z=z;this.foot=foot;
        var r=new Random(seed^0x3A7EEL);r.nextInt();phase=r.nextDouble()*6.28;
        var limbs=new ArrayList<Limb>();var crowns=new ArrayList<Crown>();double cx=x+0.5,cz=z+0.5,fork=foot+FORK;
        // the leader goes on up out of the fork, a little crooked
        double lx=cx+3*r.nextDouble()-1.5,lz=cz+3*r.nextDouble()-1.5,mid=fork+30,top=fork+53;
        double tx=lx+8*(r.nextDouble()-0.5),tz=lz+8*(r.nextDouble()-0.5);
        limbs.add(new Limb(cx,fork-8,cz,lx,mid,lz,6.4,4.1));limbs.add(new Limb(lx,mid,lz,tx,top,tz,4.1,1.7));
        crowns.add(new Crown(tx,top+3,tz,18,10));
        for(int k=0;k<3;k++)twig(limbs,crowns,r,lx,mid+4+k*5,lz,phase+k*2.2,0.55,19+6*r.nextDouble(),2.2,13);
        // two whorls of great limbs
        for(int whorl=0;whorl<2;whorl++){
            int count=whorl==0?6:5;double from=phase+whorl*0.6,h=whorl==0?fork-4:fork+16;
            for(int k=0;k<count;k++){
                double a=from+k*2*Math.PI/count+(r.nextDouble()-0.5)*0.35,rise=(whorl==0?0.30:0.52)+0.16*r.nextDouble(),reach=(whorl==0?47:34)+10*r.nextDouble(),thick=whorl==0?4.6:3.7;
                double c=Math.cos(a),s=Math.sin(a),half=reach*0.52,sx=cx+c*3.5,sz=cz+s*3.5,sy=h+k%3*2;
                // out, then bending up
                double ex=sx+c*half,ez=sz+s*half,ey=sy+half*(rise-0.08),fx=sx+c*reach,fz=sz+s*reach,fy=ey+(reach-half)*(rise+0.34);
                limbs.add(new Limb(sx,sy,sz,ex,ey,ez,thick,thick*0.72));limbs.add(new Limb(ex,ey,ez,fx,fy,fz,thick*0.72,1.3));
                crowns.add(new Crown(fx,fy+2,fz,14+3.5*r.nextDouble(),8.5));
                for(int side=-1;side<=1;side+=2)twig(limbs,crowns,r,ex,ey,ez,a+side*(0.6+0.3*r.nextDouble()),rise+0.12,17+7*r.nextDouble(),2.1,12);
                if(whorl==0)twig(limbs,crowns,r,(ex+fx)/2,(ey+fy)/2,(ez+fz)/2,a+(r.nextDouble()-0.5)*1.6,0.1,13+5*r.nextDouble(),1.6,10);
            }
        }
        this.limbs=List.copyOf(limbs);this.crowns=List.copyOf(crowns);
    }
    private static void twig(List<Limb> limbs,List<Crown> crowns,Random r,double x,double y,double z,double a,double rise,double reach,double thick,double wide) {
        double tx=x+Math.cos(a)*reach,ty=y+reach*rise,tz=z+Math.sin(a)*reach;
        limbs.add(new Limb(x,y,z,tx,ty,tz,thick,1));
        crowns.add(new Crown(tx,ty+1.5,tz,wide*(0.85+0.3*r.nextDouble()),wide*0.55));
    }

    // ------------------------------------------------------------------ the trunk
    /** the trunk's half-width toward (dx,dz) at this height over the ground: buttresses at the foot, a swelling at the fork */
    double trunk(double dx,double dz,double up) {
        double a=Math.atan2(dz,dx),flare=Math.exp(-Math.max(0,up)/7.5),bole=9.8-0.033*up+(up>FORK-12?(up-FORK+12)*0.13:0);
        return bole+flare*(3.8+6.5*Math.pow(Math.max(0,Math.cos(3.5*(a-phase))),2))+0.45*Math.sin(5*a+up*0.09);
    }
    /** the height of the stair on this side of the trunk, in the round nearest this height; both over the ground */
    public double stair(double dx,double dz,double up) {
        double rise=FORK/TURNS,turn=(Math.atan2(dz,dx)-phase)/(2*Math.PI);turn-=Math.floor(turn);
        return rise*(turn+Math.rint(up/rise-turn));
    }
    public static final double STAIR=3.6;
    /** 0 nothing, 1 the trunk's wood, 2 the winding root one can climb, 3 room kept open over it */
    public int bole(int px,int py,int pz) {
        double dx=px-x,dz=pz-z,up=py-foot,far=Math.sqrt(dx*dx+dz*dz);
        if(up<-6||up>FORK+5||far>26)return 0;
        double wide=up>FORK?-1:trunk(dx,dz,up)-far;
        double step=stair(dx,dz,up-1.5),over=up-step,wall=trunk(dx,dz,Mth.clamp(up,8,FORK))-far;
        if(step>FORK)return wide>0?1:0;   // the stair ends at the fork
        if(up>-1&&over>-2.6&&over<=0&&wall<0.5&&wall>-STAIR-(over>-1?0.6:0))return 2;
        if(up>0&&over>0&&over<4.5&&wall<=0.2&&wall>-STAIR-0.5)return 3;
        if(wide>0)return 1;
        return 0;
    }
    /** the nest in the fork: how far within its bowl a place lies, 0 none, 1 its rim and floor, 2 the hollow over it */
    public int nest(int px,int py,int pz) {
        double dx=px-x,dz=pz-z,far=Math.sqrt(dx*dx+dz*dz);int up=py-foot-FORK;
        if(far>9.6||up<-1||up>9)return 0;
        double rim=up<=2?6.4+up*0.75:99;
        if(up<=0)return far<8.3?1:0;
        // a gap in the rim where the stair comes up
        double gate=phase+(TURNS-Math.floor(TURNS))*2*Math.PI-0.12;
        if(far>=rim-0.3&&Math.abs(Math.IEEEremainder(Math.atan2(dz,dx)-gate,2*Math.PI))*far<2.6)return 2;
        if(far>=rim&&far<rim+2.1&&up<=2)return 1;
        return far<rim&&far<9?2:0;
    }
}
