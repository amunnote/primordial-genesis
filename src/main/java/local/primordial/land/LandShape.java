package local.primordial.land;

import java.util.List;
import net.minecraft.util.Mth;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

/**
 * The ground of one guardian's land, worked out from the seed alone: how far it has changed from the overworld's own, how
 * high it lies, and the rock (or the hollows) that no height can tell of. LandDensity makes the world's ground of it;
 * dress() lays the land's own stone and growth on it, one chunk at a time.
 *
 * Round a guardian's court (court=true) the ground stays as it was, and only rocks stand in a ring.
 */
public abstract class LandShape {
    /** how well the ground at a place suits the land, 0 (a river, a shore, another guardian's court) to 1 */
    @FunctionalInterface public interface Fit {double at(int x,int z);}
    /** stone standing over the ground, or a hollow in it */
    public interface Rock {
        /** whether any of it can lie in this column */
        boolean over(int x,int z);
        int low();
        int high();
        /** how deep in it a place lies, in blocks; below 0 outside it */
        double depth(int x,int y,int z);
        default boolean hollow() {return false;}
    }

    /** nothing of a ring stands this near a court's heart */
    public static final int COURT_CLEAR=100;

    public final int x,z;
    public final double radius,phase;
    public final boolean court;
    protected final long seed;
    protected final Fit fit;
    protected final SimplexNoise rolling,rough;

    protected LandShape(int x,int z,double radius,double phase,boolean court,long seed,Fit fit) {
        this.x=x;this.z=z;this.radius=radius;this.phase=phase;this.court=court;this.seed=seed;this.fit=fit;
        rolling=new SimplexNoise(new LegacyRandomSource(seed^0x51AB7EL));rough=new SimplexNoise(new LegacyRandomSource(seed^0xC10D5L));
    }

    /** how far the ground has changed here from what the overworld makes: 0 not at all, 1 wholly */
    public abstract double change(int px,int pz);
    /** the height of the ground where it has wholly changed */
    public abstract double ground(double px,double pz);
    /** whether the ground is only ever raised: an island leaves the sea floor round it alone */
    public boolean onlyRaised() {return false;}
    /**
     * the surface the game should reckon with when it looks for ground water and caves. Where ground runs from cliff to
     * canyon within a few blocks this is the canyon's, or springs would hang in the open air beside the cliffs.
     */
    public double reckoned(double px,double pz) {return ground(px,pz);}
    /** all rock and hollows that can reach into the square; where they meet, the later one holds */
    public abstract List<Rock> rocks(int minX,int minZ,int size);
    /** lays the land's own stone and growth in one chunk, before its features */
    public abstract void dress(WorldGenLevel level,ChunkAccess chunk);
    /** where its great landmark stands, or null */
    public abstract int[] landmark();

    /** blocks from here in to the land's wavering edge; below 0 outside it */
    public double inside(double px,double pz) {
        double dx=px-x,dz=pz-z;
        return Math.sqrt(edge(dx,dz,phase,radius))-Math.sqrt(dx*dx+dz*dz);
    }
    /** the squared radius of a land's wavering edge in this direction */
    public static double edge(double dx,double dz,double phase,double radius) {
        double a=Math.atan2(dz,dx),r=radius*(1+0.14*Math.sin(3*a+phase)+0.08*Math.sin(7*a+phase*2)+0.035*Math.sin(17*a+phase*3)+0.02*Math.sin(31*a+phase*5));
        return r*r;
    }
    /** whether any of this land's ground or rock can reach into the square */
    public boolean near(int minX,int minZ,int size) {
        double dx=Math.max(0,Math.max(minX-x,x-minX-size)),dz=Math.max(0,Math.max(minZ-z,z-minZ-size)),far=radius*1.28+40;
        return dx*dx+dz*dz<far*far;
    }
    /** stone or air, where the ground has wholly changed */
    public boolean solid(int px,int py,int pz) {
        boolean stone=py<=ground(px,pz);
        for(var r:rocks(px,pz,0))if(r.over(px,pz)&&py>=r.low()&&py<=r.high()&&r.depth(px,py,pz)>0)stone=!r.hollow();
        return stone;
    }

    /** the spot nearest the middle, this far in from the edge, with good ground this far around */
    protected int[] heart(double edge,int clear) {
        for(int ring=0;ring<=12;ring++)for(int step=0;step<(ring==0?1:8+ring*2);step++){
            double a=phase+step*2*Math.PI/(ring==0?1:8+ring*2),far=ring*24;
            int px=x+(int)(Math.cos(a)*far),pz=z+(int)(Math.sin(a)*far);
            if(inside(px,pz)<edge)continue;
            boolean good=fit.at(px,pz)>0.9;
            for(int k=0;k<8&&good;k++)good=fit.at(px+(int)(Math.cos(k*Math.PI/4)*clear),pz+(int)(Math.sin(k*Math.PI/4)*clear))>0.9;
            if(good)return new int[]{px,pz};
        }
        return null;
    }
    public static double smooth(double t) {t=Mth.clamp(t,0,1);return t*t*(3-2*t);}
    /** a slow noise, -1 to 1 */
    public double patch(double px,double pz) {return rolling.getValue(px,pz);}
    public double grain(double px,double py,double pz) {return rough.getValue(px,py,pz);}
    public long seed() {return seed;}
    /** a number at or above 0 that belongs to these two */
    public long mix(long a,long b) {long h=seed^a*0x9E3779B97F4A7C15L^b*0xC2B2AE3D27D4EB4FL;h^=h>>>31;h*=0xBF58476D1CE4E5B9L;return (h^h>>>29)>>>1;}
    protected java.util.Random random(int cellX,int cellZ,long salt) {
        var r=new java.util.Random(seed^cellX*341873128712L^cellZ*132897987541L^salt);r.nextInt();return r;
    }
}
