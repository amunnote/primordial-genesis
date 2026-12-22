package local.primordial.land;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.level.ChunkPos;

/** Things strewn over a land, at most one to each square cell; each cell's is worked out once, whichever chunk asks first. */
public final class Scatter<T extends Scatter.Placed> {
    public interface Placed {
        int x();
        int z();
        /** the farthest it reaches from there */
        double reach();
    }
    @FunctionalInterface public interface Maker<T> {T make(int cellX,int cellZ);}

    public final int cell;
    private final int margin;
    private final Maker<T> maker;
    private final ConcurrentHashMap<Long,Optional<T>> made=new ConcurrentHashMap<>();
    /** @param margin no thing reaches farther than this beyond its own cell */
    public Scatter(int cell,int margin,Maker<T> maker) {this.cell=cell;this.margin=margin;this.maker=maker;}

    public T at(int cellX,int cellZ) {return made.computeIfAbsent(ChunkPos.asLong(cellX,cellZ),k->Optional.ofNullable(maker.make(cellX,cellZ))).orElse(null);}
    /** all that can reach into the square */
    public List<T> touching(int minX,int minZ,int size) {
        List<T> found=null;
        for(int cx=Math.floorDiv(minX-margin,cell);cx<=Math.floorDiv(minX+size+margin,cell);cx++)
            for(int cz=Math.floorDiv(minZ-margin,cell);cz<=Math.floorDiv(minZ+size+margin,cell);cz++){
                var t=at(cx,cz);
                if(t!=null&&near(t,minX,minZ,size)){if(found==null)found=new ArrayList<>();found.add(t);}
            }
        return found==null?List.of():found;
    }
    /** whether a thing can reach into the square */
    public static boolean near(Placed t,int minX,int minZ,int size) {
        double dx=Math.max(0,Math.max(minX-t.x(),t.x()-minX-size)),dz=Math.max(0,Math.max(minZ-t.z(),t.z()-minZ-size));
        return dx*dx+dz*dz<t.reach()*t.reach();
    }
}
