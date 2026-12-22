package local.primordial.zhuque;

import java.util.ArrayList;
import java.util.List;
import local.primordial.land.LandShape;
import local.primordial.land.Scatter;
import net.minecraft.util.Mth;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;

/**
 * The ground of one Vermilion Bird land: red rock country rising in steps to a mesa at its heart, where one giant wutong
 * stands. Between the steps the rock breaks off in cliffs, or here and there runs down in bare slopes striped with its
 * beds, which are the ways up. Walls and towers of the same rock stand on the low ground, some worn through.
 *
 * Round the living bird's court there is only a ring of towers, on the ground as it was.
 */
public final class SunsetMesas extends LandShape {
    /** the height of the low ground, of one step, and how many steps the highest mesa has */
    public static final int FLOOR=72,STEP=18,HIGHEST=5;
    private static final double FADE=120;

    private final int floor;
    private final int[] heart;
    private final Scatter<Tower> towers;
    public final GreatWutong tree;

    /** @param floor the height of the ground at the court (not used elsewhere) */
    public SunsetMesas(int x,int z,double radius,double phase,int floor,boolean court,long seed,Fit fit) {
        super(x,z,radius,phase,court,seed,fit);this.floor=floor;
        heart=court?null:heart(Math.min(270,radius*0.5),80);
        towers=new Scatter<>(court?50:66,56,this::raise);
        tree=heart==null?null:new GreatWutong(heart[0],heart[1],FLOOR+STEP*HIGHEST,seed);
    }

    // ------------------------------------------------------------------ the ground
    @Override public double change(int px,int pz) {
        if(court)return 0;
        double in=inside(px,pz);
        return in<=0?0:smooth(in/FADE)*fit.at(px,pz);
    }
    /** how many steps up the ground is, before it is cut into steps */
    private double rise(double px,double pz) {
        double k=1.2+1.75*rolling.getValue(px/230,pz/230)+0.85*rolling.getValue(px/84+30,pz/84)+0.22*rolling.getValue(px/27,pz/27-30);
        if(heart!=null){double far=Math.hypot(px-heart[0],pz-heart[1]);if(far<250)k=Mth.lerp(smooth((250-far)/196),k,HIGHEST+0.45);}
        return Mth.clamp(k,0,HIGHEST+0.45);
    }
    /** 0 where the steps are cliffs, 1 where they run together in a bare slope */
    public double slope(double px,double pz) {
        double open=smooth((rolling.getValue(px/125+50,pz/125)-0.16)/0.2);
        if(heart!=null){
            // two ways up the highest mesa, whatever the noise says
            double dx=px-heart[0],dz=pz-heart[1],far=Math.sqrt(dx*dx+dz*dz);
            if(far<290&&far>30){
                double a=Math.atan2(dz,dx)-phase-far/260,off=Math.abs(Math.IEEEremainder(a,Math.PI))*far;
                open=Math.max(open,smooth((34-off)/16)*smooth((290-far)/40));
            }
        }
        return open;
    }
    @Override public double ground(double px,double pz) {
        double k=rise(px,pz),n=Math.floor(k),f=k-n;
        double cliff=n+(n>=HIGHEST?0:smooth((f-0.87)/0.10)),open=k>=HIGHEST+0.4?0:slope(px,pz);
        // the slope must meet the flat of the highest mesa
        double even=Math.min(k,HIGHEST);
        return FLOOR+STEP*(open<=0?cliff:Mth.lerp(open,cliff,even))+(k>=HIGHEST+0.4?0:0.9*rolling.getValue(px/21,pz/21));
    }
    @Override public double reckoned(double px,double pz) {return FLOOR;}

    // ------------------------------------------------------------------ the towers
    @Override public List<Rock> rocks(int minX,int minZ,int size) {return new ArrayList<Rock>(towers.touching(minX,minZ,size));}

    /** a wall or a tower of rock with a rounded head, drawn in between its harder beds; some have a window worn through */
    public record Tower(SunsetMesas land,int x,int z,double hx,double hz,double length,double thick,int foot,int top,double window,double at) implements Rock,Scatter.Placed {
        @Override public double reach() {return length*1.16+4;}
        @Override public boolean over(int px,int pz) {double dx=px-x,dz=pz-z;return Math.abs(dx*hx+dz*hz)<length*1.16+3&&Math.abs(dz*hx-dx*hz)<thick*1.3+4;}
        @Override public int low() {return foot-(land.court?44:24);}   // round a court one may stand in the shallows
        @Override public int high() {return top+1;}
        @Override public double depth(int px,int py,int pz) {
            double dx=px-x,dz=pz-z,u=(dx*hx+dz*hz)/length,v=(dz*hx-dx*hz)/thick,up=(double)(py-foot)/(top-foot);
            double r=Math.sqrt(Math.sqrt(u*u*u*u+v*v*v*v));   // a rounded box
            // a round head, a slightly narrower waist, and a skirt of fallen rock
            double head=up>0.72?Math.sqrt(Math.max(0,1-(up-0.72)*(up-0.72)/0.0784)):1;
            double wide=(0.92+0.12*Math.abs(up-0.35)+0.16*Math.exp(-Math.max(0,py-foot)/5.0))*Math.max(0.02,head)+land.course(py,x)*0.10;
            double d=(wide-r)*thick;
            if(d>-3&&d<4)d+=1.3*land.grain(px/9.0,py/40.0,pz/9.0)+0.5*land.grain(px/4.0,py/6.0,pz/4.0);
            d=Math.min(d,top-py+0.5);
            if(window>0&&d>0){
                double w=(dx*hx+dz*hz-at*length)/window,h=(py-foot-window*0.8)/(window*(py-foot>window*0.8?1.35:1.1));
                d=Math.min(d,(Math.sqrt(w*w+h*h)-1)*window*0.7+0.8*land.grain(px/6.0,py/6.0,pz/6.0));
            }
            return Mth.clamp(d,-8,8);
        }
    }
    /** the harder beds stand out: -1 to 1, the same at one height all over a tower */
    private double course(int py,int salt) {return ((mix(Math.floorDiv(py,5)*13L,salt)&1023)/1023.0-0.5)*2;}
    private Tower raise(int cellX,int cellZ) {
        var r=random(cellX,cellZ,0x70E8L);int cell=court?50:66;
        int px=cellX*cell+12+r.nextInt(cell-24),pz=cellZ*cell+12+r.nextInt(cell-24);
        double roll=r.nextDouble(),size=r.nextDouble(),turn=r.nextDouble()*Math.PI,long_=r.nextDouble(),tall=r.nextDouble();
        double in=inside(px,pz);
        if(court){
            double dx=px-x,dz=pz-z,far=Math.sqrt(dx*dx+dz*dz);
            if(in<14||far-14<COURT_CLEAR||roll>0.75)return null;
            return new Tower(this,px,pz,Math.cos(turn),Math.sin(turn),8+7*size,6+3*size,floor,floor+(int)(34+30*tall),0,0);
        }
        double thick=7+6*size,length=thick*(1+2.3*long_*long_);
        if(in<70||roll>0.85+0.5*rolling.getValue(px/200.0-9,pz/200.0+9)||fit.at(px,pz)<0.9)return null;
        if(heart!=null&&Math.hypot(px-heart[0],pz-heart[1])<235)return null;
        double c=Math.cos(turn),s=Math.sin(turn),low=300,high=0;
        // all on one step of the ground
        for(int k=-1;k<=1;k++)for(int side=-1;side<=1;side++){double h=ground(px+c*length*k-s*thick*side,pz+s*length*k+c*thick*side);low=Math.min(low,h);high=Math.max(high,h);}
        if(high-low>9||high>FLOOR+STEP*2+4)return null;
        int height=(int)(30+38*tall+12*size);
        double window=length>thick*1.9&&r.nextInt(3)>0?Math.min(length*0.42,height*0.30):0;
        return new Tower(this,px,pz,c,s,length,thick,(int)Math.round(low),(int)Math.round(low)+height,window,(r.nextDouble()-0.5)*0.4);
    }
    int floor() {return floor;}
    @Override public int[] landmark() {return heart==null?null:new int[]{heart[0],heart[1]};}

    // ------------------------------------------------------------------ the look of the rock
    /** the beds of the rock, gently tilted: red, burnt orange, pale and dark by turns. 0-6 are its colours */
    public int bed(int px,int py,int pz) {
        double t=py+(px*Math.cos(phase)+pz*Math.sin(phase))*0.085+5*rolling.getValue(px/75.0,pz/75.0)+1.3*rolling.getValue(px/16.0,pz/16.0);
        int n=(int)Math.floor(t/2);
        if((mix(n*7L,5)&3)==0)n--;   // some beds twice as thick
        long h=mix(n*31L,3)%100;
        return h<27?0:h<52?1:h<68?2:h<78?3:h<85?4:h<91?5:6;
    }
    @Override public void dress(WorldGenLevel level,ChunkAccess chunk) {SunsetMesasDecor.dress(level,chunk,this);}
}
