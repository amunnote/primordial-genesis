package local.primordial.land;

/** A natural arch: half an ellipse of rock standing on two legs that go straight down. heading is the way it spans. */
public record Arch(LandShape land,int x,int z,double headingX,double headingZ,double span,double foot,double rise,double thick,int low) implements LandShape.Rock,Scatter.Placed {
    @Override public double reach() {return span+thick*1.6+4;}
    @Override public int high() {return (int)(foot+rise+thick+3);}
    @Override public boolean over(int px,int pz) {double dx=px-x,dz=pz-z;return Math.abs(dx*headingX+dz*headingZ)<span+thick*1.6+3&&Math.abs(dz*headingX-dx*headingZ)<thick*1.6+3;}
    @Override public double depth(int px,int py,int pz) {
        double dx=px-x,dz=pz-z,u=dx*headingX+dz*headingZ,v=(dz*headingX-dx*headingZ)*0.85,off,up=0;
        if(py<=foot)off=Math.abs(u)-span;
        else{
            double a=u/span,b=(py-foot)/rise,rho=Math.sqrt(a*a+b*b);up=Math.min(1,b);
            if(rho<0.3)return -8;
            off=(rho-1)*rho/Math.sqrt(a*a/(span*span)+b*b/(rise*rise));
        }
        double body=thick*(1.32-0.5*up)+(py<foot?Math.min(4,(foot-py)*0.12):0);
        double d=body-Math.sqrt(off*off+v*v);
        return d>-3&&d<3?d+1.3*land.grain(px/7.0,py/7.0,pz/7.0):d;
    }
}
