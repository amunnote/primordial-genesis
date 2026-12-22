package local.primordial.qinglong;

import net.minecraft.network.FriendlyByteBuf;

/** Where one land's sea of clouds lies: all a client needs to draw it. clear is the radius left open round a court. */
public record CloudCover(int x,int z,float radius,float phase,int height,int clear) {
    public static CloudCover of(CloudPeaks land) {return new CloudCover(land.x,land.z,(float)land.radius,(float)land.phase,land.clouds(),land.court?CloudPeaks.COURT_CLEAR:0);}
    /** blocks from a place out to the land's edge; below 0 outside it */
    public double within(double px,double pz) {
        double dx=px-x,dz=pz-z;
        return Math.sqrt(GuardianAnchors.edge(dx,dz,phase,radius))-Math.sqrt(dx*dx+dz*dz);
    }
    /** how full the clouds lie over a place: 0 outside the land, 1 well inside */
    public double cover(double px,double pz) {
        double cover=local.primordial.land.LandShape.smooth(within(px,pz)/(clear>0?45:100));
        return clear>0?cover*local.primordial.land.LandShape.smooth((Math.hypot(px-x,pz-z)-clear+8)/34):cover;
    }
    public void write(FriendlyByteBuf buffer) {buffer.writeVarInt(x);buffer.writeVarInt(z);buffer.writeFloat(radius);buffer.writeFloat(phase);buffer.writeVarInt(height);buffer.writeVarInt(clear);}
    public static CloudCover read(FriendlyByteBuf buffer) {return new CloudCover(buffer.readVarInt(),buffer.readVarInt(),buffer.readFloat(),buffer.readFloat(),buffer.readVarInt(),buffer.readVarInt());}
}
