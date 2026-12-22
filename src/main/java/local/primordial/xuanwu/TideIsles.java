package local.primordial.xuanwu;

import java.util.ArrayList;
import java.util.List;
import local.primordial.land.Arch;
import local.primordial.land.LandShape;
import local.primordial.land.Scatter;
import net.minecraft.util.Mth;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;

/**
 * The ground of one Black Tortoise sea: islands of six-sided basalt columns, sea stacks and arches between them, and at its
 * heart a wide isle whose back is a dome of great shell plates, ringed with columns. A sea cave runs in under the shell to
 * a hall of hanging columns, where light falls through a shaft from the top. Each isle has a side where the rock runs
 * down into the water, and one can walk up. The sea floor round them all is left as it was.
 *
 * Round the living tortoise's court there is only a ring of stacks.
 */
public final class TideIsles extends LandShape {
    public static final int SEA=63;
    /** half the width of a basalt column, corner to corner */
    static final double COLUMN=3.1;
    /** the ground of a place with no isle: far under any sea floor */
    private static final double NONE=-64;
    private static final double FADE=70;

    /** one six-sided piece of a honeycomb: which it is, its middle, and how far in from its border the place lies */
    public record Hex(int q,int r,double x,double z,double border) {
        private static final double R3=Math.sqrt(3);
        public static Hex at(double px,double pz,double size) {
            double fq=(R3/3*px-pz/3)/size,fr=2.0/3*pz/size,fs=-fq-fr;
            long q=Math.round(fq),r=Math.round(fr),s=Math.round(fs);
            double dq=Math.abs(q-fq),dr=Math.abs(r-fr),ds=Math.abs(s-fs);
            if(dq>dr&&dq>ds)q=-r-s;else if(dr>ds)r=-q-s;
            double cx=size*R3*(q+r/2.0),cz=size*1.5*r,dx=px-cx,dz=pz-cz;
            double out=Math.max(Math.abs(dx),Math.max(Math.abs(dx*0.5+dz*R3/2),Math.abs(dx*0.5-dz*R3/2)));
            return new Hex((int)q,(int)r,cx,cz,size*R3/2-out);
        }
    }

    private final int floor;
    /** the way the sea cave opens */
    public final double heading;
    private final double hx,hz;
    private final int[] heart;
    /** how large the great isle is for the sea it has to stand in, 1 at most */
    private final double size;
    private final Scatter<Isle> isles;
    private final Scatter<Stack> stacks;
    private final Scatter<Arch> arches;
    private final Rock cave=new Cave(),islet=new Islet();

    /** @param floor the height of the sea floor at the court (not used elsewhere) */
    public TideIsles(int x,int z,double radius,double phase,int floor,boolean court,long seed,Fit fit) {
        super(x,z,radius,phase,court,seed,fit);this.floor=floor;
        heading=phase*1.7;hx=Math.cos(heading);hz=Math.sin(heading);
        int[] found=null;double large=1;
        if(!court)for(double s:new double[]{1,0.78,0.6}){found=heart(210*s,(int)(200*s));large=s;if(found!=null)break;}
        heart=found;size=large;
        isles=new Scatter<>(196,110,this::island);
        stacks=new Scatter<>(court?52:72,30,this::stack);
        arches=new Scatter<>(210,60,this::arch);
    }
    @Override public boolean onlyRaised() {return true;}
    @Override public double change(int px,int pz) {
        if(court)return 0;
        double in=inside(px,pz);
        return in<=0?0:smooth(in/FADE)*fit.at(px,pz);
    }
    /** a number from -1 to 1 that belongs to one column */
    private double own(Hex h,int salt) {return ((mix(h.q*31L+salt,h.r*17L)&1023)/1023.0-0.5)*2;}

    // ------------------------------------------------------------------ the isles
    /** an isle of columns, flat above, sheer all round but for one side */
    public record Isle(int x,int z,double radius,double stretch,double turn,double height,double phase,double landing) implements Scatter.Placed {
        @Override public double reach() {return radius*stretch*1.62;}
        /** 1 in the middle, 0 at the rim, less outside it */
        double in(double px,double pz) {
            double dx=px-x,dz=pz-z,c=Math.cos(turn),s=Math.sin(turn),u=(dx*c+dz*s)/stretch,v=dz*c-dx*s,a=Math.atan2(v,u);
            return 1-Math.sqrt(u*u+v*v)/(radius*(1+0.16*Math.sin(2*a+phase)+0.10*Math.sin(5*a+phase*2)));
        }
        /** how much this side of it is the one where the rock runs down to the water */
        double open(double px,double pz) {return smooth((0.62-Math.abs(Math.IEEEremainder(Math.atan2(pz-z,px-x)-landing,Math.PI*2)))/0.22);}
    }
    private Isle island(int cellX,int cellZ) {
        if(court)return null;
        var r=random(cellX,cellZ,0x15E5L);
        int px=cellX*196+48+r.nextInt(100),pz=cellZ*196+48+r.nextInt(100);
        double roll=r.nextDouble(),large=r.nextDouble(),radius=24+30*large,stretch=1+0.25*r.nextDouble();
        if(roll>0.8||inside(px,pz)<radius*1.5+50||fit.at(px,pz)<0.9)return null;
        if(heart!=null&&Math.hypot(px-heart[0],pz-heart[1])<285*size+radius)return null;
        return new Isle(px,pz,radius,stretch,r.nextDouble()*Math.PI,10+16*r.nextDouble()+10*large,r.nextDouble()*6.28,r.nextDouble()*6.28);
    }
    private double isle(Isle i,double px,double pz) {
        var h=Hex.at(px,pz,COLUMN);double in=i.in(h.x,h.z);if(in<-0.62)return NONE;
        // the sheer side: whole columns, those off the rim lower and broken
        double top=in>=0?i.height*(0.62+0.38*smooth(in/0.7))+0.9*own(h,1):i.height*0.62*(1+in/0.30)+own(h,1)*(2+i.height*0.16)-1;
        if(in>=0&&in<0.22&&own(h,2)>0.45)top+=2+4*own(h,3)*own(h,3);   // some stand higher at the brink
        double open=i.open(px,pz);
        if(open>0){
            double here=i.in(px,pz),slope=Mth.clamp((here+0.5)/1.05,0,1)*i.height*0.9-3+0.6*rolling.getValue(px/9,pz/9);
            top=Mth.lerp(open,top,slope);
        }
        return SEA+top;
    }

    /** a stack: a bundle of columns, the tallest in the middle */
    public record Stack(TideIsles land,int x,int z,double radius,double height) implements Rock,Scatter.Placed {
        @Override public double reach() {return radius+COLUMN*2;}
        @Override public boolean over(int px,int pz) {return top(px,pz)>NONE;}
        @Override public int low() {return land.floor-40;}
        @Override public int high() {return SEA+(int)height+8;}
        @Override public double depth(int px,int py,int pz) {return top(px,pz)-py;}
        double top(double px,double pz) {
            var h=Hex.at(px,pz,COLUMN);double far=Math.hypot(h.x-x,h.z-z)/radius;if(far>1)return NONE;
            return SEA+height*(1-0.78*Math.pow(far,1.5))+land.own(h,4)*height*0.09;
        }
    }
    private Stack stack(int cellX,int cellZ) {
        var r=random(cellX,cellZ,0x57ACL);int cell=court?52:72;
        int px=cellX*cell+10+r.nextInt(cell-20),pz=cellZ*cell+10+r.nextInt(cell-20);
        double roll=r.nextDouble(),large=r.nextDouble(),radius=5+8.5*large*large+2*r.nextDouble(),height=14+44*large*large+12*r.nextDouble();
        if(court){
            double far=Math.hypot(px-x,pz-z);
            return inside(px,pz)<16||far-radius<COURT_CLEAR||roll>0.7||fit.at(px,pz)<0.5?null:new Stack(this,px,pz,radius+1,height*0.8);
        }
        if(inside(px,pz)<40||roll>0.42+0.4*rolling.getValue(px/220.0,pz/220.0+5)||fit.at(px,pz)<0.9)return null;
        if(heart!=null&&(Math.hypot(px-heart[0],pz-heart[1])<215*size||u(px,pz)>0&&u(px,pz)<360&&Math.abs(v(px,pz))<48))return null;   // the mouth of the cave stays open to the sea
        return new Stack(this,px,pz,radius,height);
    }
    private Arch arch(int cellX,int cellZ) {
        if(court)return null;
        var r=random(cellX,cellZ,0xA2C4L);
        int px=cellX*210+30+r.nextInt(150),pz=cellZ*210+30+r.nextInt(150);
        double roll=r.nextDouble(),large=r.nextDouble(),turn=r.nextDouble()*Math.PI,span=15+13*large;
        if(roll>0.55||inside(px,pz)<80||fit.at(px,pz)<0.9||heart!=null&&Math.hypot(px-heart[0],pz-heart[1])<270*size)return null;
        return new Arch(this,px,pz,Math.cos(turn),Math.sin(turn),span,SEA+5,20+15*large,5+2.6*large,-64);
    }

    // ------------------------------------------------------------------ the great isle
    /** half the width of the shell and of the columns round it; it is a little longer than wide */
    static final double SHELL=128,RIM=170,LONG=1.18;
    /** in the great isle's own measure: along the way the cave opens, and across it */
    private double u(double px,double pz) {return ((px-heart[0])*hx+(pz-heart[1])*hz)/size;}
    private double v(double px,double pz) {return ((pz-heart[1])*hx-(px-heart[0])*hz)/size;}
    /** how near the edge of its plate a place on the shell lies, in blocks of its own measure; the outer ring has plates of its own */
    private double border(double u,double v) {
        double d=Math.hypot(u/LONG,v),a=Math.atan2(v,u/LONG);
        double ring=Math.abs(d-SHELL*0.80),inner=d<SHELL*0.80?Hex.at(u,v,27).border:99;
        double outer=d<SHELL*0.80?99:Math.abs(Math.IEEEremainder(a+0.14,Math.PI/11))*d;
        return Math.min(ring,Math.min(inner,outer));
    }
    /** the shell's height over the sea in its own measure, d being the share of its half-width */
    private double shell(double u,double v,double d) {
        double b=border(u,v);
        return 15+60*(1-d*d)-3.6*smooth((5-b)/5)+3.4*smooth((b-5)/15);
    }
    /** the sides of the great isle where the rock runs down to the water: 0 to 1 */
    private double landing(double u,double v) {
        double a=Math.atan2(v,u/LONG),open=0;
        for(double at:new double[]{2.05,-2.25})open=Math.max(open,smooth((0.30-Math.abs(Math.IEEEremainder(a-at,Math.PI*2)))/0.10));
        return open;
    }
    private double greatIsle(double px,double pz) {
        double u=u(px,pz),v=v(px,pz),d=Math.hypot(u/LONG,v);
        if(d>RIM+14)return NONE;
        if(d<SHELL)return SEA+size*shell(u,v,d/SHELL);
        // columns round the shell, some standing like a wall of pipes, highest beside the mouth of the cave
        var h=Hex.at(px,pz,COLUMN);double cu=u(h.x,h.z),cv=v(h.x,h.z),cd=Math.hypot(cu/LONG,cv),a=Math.atan2(cv,cu/LONG),out=(cd-SHELL)/(RIM-SHELL);
        double pipes=smooth((rolling.getValue(Math.cos(a)*2.2+9,Math.sin(a)*2.2)+0.05)/0.5);
        pipes=Math.max(pipes,smooth((0.42-Math.abs(a))/0.15));
        double top=Mth.lerp(smooth(out),15+15*pipes,13*pipes-3)+own(h,5)*(2.2+2.5*pipes);
        // a high front over the mouth itself
        double gate=smooth((0.34-Math.abs(a))/0.12);
        if(gate>0)top=Mth.lerp(gate,top,Mth.lerp(out,40,31)+3.5*own(h,5));
        if(out>0.85)top-=(out-0.85)*(70+150*gate);
        double open=landing(u,v);
        if(open>0)top=Mth.lerp(open,top,15-19*(d-SHELL)/(RIM-SHELL)+0.5*rolling.getValue(px/9,pz/9));
        return SEA+size*top;
    }
    @Override public double ground(double px,double pz) {
        if(court)return NONE;
        double top=NONE;int bx=(int)Math.floor(px),bz=(int)Math.floor(pz);
        for(var i:isles.touching(bx,bz,0))top=Math.max(top,isle(i,px,pz));
        for(var s:stacks.touching(bx,bz,0))top=Math.max(top,s.top(px,pz));
        if(heart!=null&&Math.abs(px-heart[0])<230&&Math.abs(pz-heart[1])<230)top=Math.max(top,greatIsle(px,pz));
        return top;
    }

    // ------------------------------------------------------------------ the sea cave
    /** the cave, its hall and the shaft of light; its walls and roof are the ends of columns */
    private final class Cave implements Rock {
        @Override public boolean hollow() {return true;}
        @Override public boolean over(int px,int pz) {double u=u(px,pz),v=Math.abs(v(px,pz));return u>-64&&u<RIM*LONG+24&&v<(u<62?50:32);}
        @Override public int low() {return SEA-(int)(17*size);}
        @Override public int high() {return SEA+90;}
        @Override public double depth(int px,int py,int pz) {
            var h=Hex.at(px,pz,COLUMN);double u=u(h.x,h.z),v=v(h.x,h.z),y=(py-SEA)/size,j=own(h,6);
            // each column of the roof hangs to a length of its own
            double hang=y+2.2+3.2*j,ry=hang>0?hang/44:y/20;
            double hall=(1-Math.sqrt(u*u/(56*56)+v*v/(43*43)+ry*ry))*36;
            double tunnel=-8;
            if(u>30){
                double wide=9+10*smooth((u-125)/60)+0.8*j,tall=15+8*smooth((u-125)/60),w=(v-7*Math.sin((u-30)/34))/wide,t=hang>0?hang/tall:y/18;
                tunnel=(1-Math.sqrt(w*w+t*t))*wide;
            }
            double shaft=y>20?6.4+0.5*j-Math.hypot(u+13,v):-8;
            return Mth.clamp(Math.max(hall,Math.max(tunnel,shaft))*size,-8,8);
        }
    }
    /** a low islet of slender columns at the far end of the hall */
    private final class Islet implements Rock {
        @Override public boolean over(int px,int pz) {return Math.hypot(u(px,pz)+34,v(px,pz))<30;}
        @Override public int low() {return SEA-24;}
        @Override public int high() {return SEA+4;}
        @Override public double depth(int px,int py,int pz) {return islet(px,pz)-py;}
    }
    private double islet(double px,double pz) {var h=Hex.at(px,pz,1.9);return SEA+3-0.27*Math.max(0,Math.hypot(u(h.x,h.z)+34,v(h.x,h.z))*size-4.5);}
    /** where the shrine in the hall stands: x, the ground's height, z */
    public int[] shrine() {
        if(heart==null)return null;
        double u=-34*size;return new int[]{(int)Math.round(heart[0]+hx*u),SEA+3,(int)Math.round(heart[1]+hz*u)};
    }
    /** a place on the middle line of the cave, this far from the hall's middle in the isle's own measure */
    public int[] passage(double u) {
        double v=u>30?7*Math.sin((u-30)/34):0;u*=size;v*=size;
        return new int[]{(int)Math.round(heart[0]+hx*u-hz*v),(int)Math.round(heart[1]+hz*u+hx*v)};
    }
    /** whether a place lies over the cave or on the way into it from the open sea */
    public boolean fairway(int px,int pz) {
        if(heart==null)return false;
        double u=u(px,pz),v=Math.abs(v(px,pz));return u>-66&&u<340&&v<(u<62?52:34);
    }
    /** the hollow under the shell, or null */
    public Rock cave() {return heart==null?null:cave;}
    public Rock innerIslet() {return islet;}

    @Override public List<Rock> rocks(int minX,int minZ,int size) {
        if(court)return new ArrayList<Rock>(stacks.touching(minX,minZ,size));
        var found=new ArrayList<Rock>(arches.touching(minX,minZ,size));
        if(heart!=null&&minX+size>heart[0]-240&&minX<heart[0]+240&&minZ+size>heart[1]-240&&minZ<heart[1]+240){found.add(cave);found.add(islet);}
        return found;
    }
    int floor() {return floor;}
    @Override public int[] landmark() {return heart==null?null:new int[]{heart[0],heart[1]};}
    /** whether a place lies on the shell of the great isle */
    public boolean shell(int px,int pz) {return heart!=null&&Math.hypot(u(px,pz)/LONG,v(px,pz))<SHELL;}
    /** the inhabited isle whose top this is, for what grows there; or null */
    public Isle isleAt(int px,int pz) {for(var i:isles.touching(px,pz,0))if(i.in(px,pz)>0.12)return i;return null;}

    // ------------------------------------------------------------------ the look of the rock
    /** 0-2 the columns' basalt, 3 the dark joint between two; on the shell 4 a groove, 5 the jade heart of a plate, 6 its rock, 7 a ring of growth */
    public int bed(int px,int py,int pz) {
        if(shell(px,pz)&&py>greatIsle(px,pz)-6){
            double b=border(u(px,pz),v(px,pz));
            return b<2.4?4:Math.abs(b-7.5)<0.75||Math.abs(b-12.5)<0.75?7:b>17.5?5:6;
        }
        var h=Hex.at(px,pz,COLUMN);
        if(h.border<0.42)return 3;
        long k=mix(h.q*7L,h.r*5L)%10;return k<5?0:k<8?1:2;
    }
    @Override public void dress(WorldGenLevel level,ChunkAccess chunk) {TideIslesDecor.dress(level,chunk,this);}
}
