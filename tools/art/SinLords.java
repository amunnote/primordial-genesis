import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.*;
import javax.imageio.ImageIO;

/**
 * The seven Sin Lords, the Primordial Lord, and the seven's weapons and Greed's mount as models of their own
 * (client/LordAttachments draws them at the weapon, hand, halo and mount bones). Box-UV textures with glow masks, molang
 * animations and stone statue textures. From the repository root, run
 * java "-Dfile.encoding=UTF-8" tools/art/SinLords.java src/main/resources/assets/primordial
 * and add model names (primordial_lord, pride_lord...) to make only those.
 *
 * Bedrock conventions as GeckoLib shows them: the model faces -z, its right side is -x. Rotation x: positive tilts an
 * upright part forward and swings a hanging limb back. Rotation z: positive raises a limb sticking out to the right (-x).
 * A weapon or mount is drawn in its lord's model space: its cubes sit where the hand (or the saddle) is at rest.
 */
public class SinLords {
    static final int GLOW=1<<24;

    // ------------------------------------------------------------------ the model
    static final class Cube {
        double[] origin; int[] size; int[] uv=new int[2]; String style; double[] pivot,rot; double inflate;
        Cube(double[] o,int[] s,String style){origin=o;size=s;this.style=style;}
        /** Separate overlapping armour, trim and blade faces without changing box UVs. */
        Cube inflate(double by){inflate=by;return this;}
        /** turn this cube alone about a pivot (degrees) */
        Cube turn(double px,double py,double pz,double rx,double ry,double rz){pivot=new double[]{px,py,pz};rot=new double[]{rx,ry,rz};return this;}
        int boxW(){return 2*(size[0]+size[2]);}
        int boxH(){return size[1]+size[2];}
        int[] face(String f){
            int u=uv[0],v=uv[1],w=size[0],h=size[1],d=size[2];
            return switch(f){
                case "up"->new int[]{u+d,v,w,d};case "down"->new int[]{u+d+w,v,w,d};
                case "east"->new int[]{u,v+d,d,h};case "north"->new int[]{u+d,v+d,w,h};
                case "west"->new int[]{u+d+w,v+d,d,h};case "south"->new int[]{u+2*d+w,v+d,w,h};
                default->throw new IllegalArgumentException(f);
            };
        }
    }
    static final class Bone {
        String name,parent; double[] pivot,rotation; List<Cube> cubes=new ArrayList<>();
        Cube c(double ox,double oy,double oz,int w,int h,int d,String style){Cube c=new Cube(new double[]{ox,oy,oz},new int[]{w,h,d},style);cubes.add(c);return c;}
        Bone rot(double x,double y,double z){rotation=new double[]{x,y,z};return this;}
    }
    record Deco(Cube cube,String face,int x,int y,int w,int h,int color,boolean glow){}
    static final class Model {
        final String id; final int tw; int th; final List<Bone> bones=new ArrayList<>(); final List<Deco> decos=new ArrayList<>();
        final Map<String,Anim> anims=new LinkedHashMap<>();
        Model(String id,int tw){this.id=id;this.tw=tw;}
        Bone bone(String name,String parent,double x,double y,double z){Bone b=new Bone();b.name=name;b.parent=parent;b.pivot=new double[]{x,y,z};bones.add(b);return b;}
        void deco(Cube c,String face,int x,int y,int w,int h,int color,boolean glow){decos.add(new Deco(c,face,x,y,w,h,color,glow));}
        void band(Cube c,int y,int h,int color,boolean glow){for(String f:new String[]{"north","south","east","west"}){int[] r=c.face(f);if(y<r[3])deco(c,f,0,y,r[2],Math.min(h,r[3]-y),color,glow);}}
        Anim anim(String name,boolean loop,double length){Anim a=new Anim(loop,length);anims.put("animation."+id+"."+name,a);return a;}
        int cubes(){int n=0;for(Bone b:bones)n+=b.cubes.size();return n;}
    }
    static final class Anim {
        final boolean loop; final double length; final Map<String,Map<String,Object>> bones=new LinkedHashMap<>();
        Anim(boolean loop,double length){this.loop=loop;this.length=length;}
        private Map<String,Object> ch(String bone){return bones.computeIfAbsent(bone,k->new LinkedHashMap<>());}
        Anim r(String bone,Object x,Object y,Object z){ch(bone).put("rotation",new Object[]{x,y,z});return this;}
        Anim p(String bone,Object x,Object y,Object z){ch(bone).put("position",new Object[]{x,y,z});return this;}
        Anim s(String bone,Object x,Object y,Object z){ch(bone).put("scale",new Object[]{x,y,z});return this;}
        @SuppressWarnings("unchecked")
        Anim rk(String bone,double t,double x,double y,double z){
            var map=ch(bone);Object cur=map.get("rotation");
            TreeMap<Double,Object[]> keys=cur instanceof TreeMap<?,?> k?(TreeMap<Double,Object[]>)k:new TreeMap<>();
            keys.put(t,new Object[]{x,y,z});map.put("rotation",keys);return this;
        }
        @SuppressWarnings("unchecked")
        Anim pk(String bone,double t,double x,double y,double z){
            var map=ch(bone);Object cur=map.get("position");
            TreeMap<Double,Object[]> keys=cur instanceof TreeMap<?,?> k?(TreeMap<Double,Object[]>)k:new TreeMap<>();
            keys.put(t,new Object[]{x,y,z});map.put("position",keys);return this;
        }
    }
    /** molang: a sine wave in degrees per second, with a phase */
    static String wave(double amp,double degPerSec,double phase,double offset){
        String s="math.sin(query.anim_time * "+num(degPerSec)+(phase!=0?" + "+num(phase):"")+") * "+num(amp);
        return offset!=0?num(offset)+" + "+s:s;
    }
    static String spin(double degPerSec){return "query.anim_time * "+num(degPerSec);}

    // ------------------------------------------------------------------ painting
    static int hash(int x,int y,int seed){int h=x*374761393+y*668265263+seed*1442695041;h=(h^(h>>>13))*1274126177;return h^(h>>>16);}
    static int shade(int rgb,double f){
        int r=(int)Math.max(0,Math.min(255,((rgb>>16)&255)*f)),g=(int)Math.max(0,Math.min(255,((rgb>>8)&255)*f)),b=(int)Math.max(0,Math.min(255,(rgb&255)*f));
        return (r<<16)|(g<<8)|b;
    }
    static int mix(int a,int b,double t){
        t=Math.max(0,Math.min(1,t));
        return (int)Math.round(((a>>16)&255)*(1-t)+((b>>16)&255)*t)<<16|(int)Math.round(((a>>8)&255)*(1-t)+((b>>8)&255)*t)<<8|(int)Math.round((a&255)*(1-t)+(b&255)*t);
    }
    static int jitter(int rgb,int amount,int n){
        int d=(Math.floorMod(n,2*amount+1))-amount;
        int r=Math.max(0,Math.min(255,((rgb>>16)&255)+d)),g=Math.max(0,Math.min(255,((rgb>>8)&255)+d)),b=Math.max(0,Math.min(255,(rgb&255)+d));
        return (r<<16)|(g<<8)|b;
    }
    static int hex(String s){return Integer.parseInt(s,16);}
    /** the colour of a pixel of a style; GLOW set where it shines */
    static int base(String style,String face,int x,int y,int w,int h,int n){
        boolean edge=x==0||y==0||x==w-1||y==h-1,side=!face.equals("up")&&!face.equals("down");
        int colon=style.indexOf(':');String kind=colon<0?style:style.substring(0,colon);int k=colon<0?0:hex(style.substring(colon+1));
        switch(kind){
            case "butterfly":return butterfly((k&2)!=0,(k&1)!=0,face,x,y,w);
            // White plate: bright above, cool lavender below, a lit left edge; k is its white.
            case "pearl":{
                double t=(y+0.5)/h;
                int c=mix(mix(k,0xFFFFFF,0.55),mix(k,0x7C7FA8,0.52),t*t*0.55+t*0.45);
                if(!side)return jitter(edge?mix(k,0xC9A552,0.35):mix(k,0xFFFFFF,0.3),3,n);
                if(y==0)c=0xFFFFFF;else if(y==h-1)c=mix(k,0x5A5C86,0.62);
                else if(x==0)c=mix(c,0xFFFFFF,0.55);else if(x==w-1)c=mix(c,0x6A6C98,0.4);
                else if((x+y/2)%6==1)c=mix(c,0xFFFFFF,0.35);
                return jitter(c,3,n);}
            // Pale gold without the dark lower lip of "gilt": champagne above, amber below.
            case "aurum":{
                double t=(y+0.5)/h;int c=mix(0xF6CE74,0xC98B32,t);
                if(y==0)c=0xFFF1BE;else if(y==h-1&&h>2)c=0xB07628;
                else if(x==0)c=mix(c,0xFFF1BE,0.45);else if(x==w-1&&w>2)c=mix(c,0x8A5520,0.35);
                else if((x+y)%5==0)c=mix(c,0xFFF6D2,0.5);
                return jitter(c,3,n);}
            // The sky before there was light to name it: deep indigo, a drift of violet, stars.
            case "night":{
                double drift=Math.sin(x*0.55+y*0.21)+Math.sin(y*0.33-x*0.18);
                int c=mix(0x0E0F2A,0x3A2A6E,Math.max(0,drift)*0.42);
                c=mix(c,0x1C3A78,Math.max(0,-drift)*0.30);
                int s=Math.floorMod(n>>4,37);
                if(side&&w>3&&s==0)return 0xFFFFFF|GLOW;
                if(side&&w>3&&s==1)return 0x9FC4FF|GLOW;
                if(side&&w>3&&s==2)return mix(c,0xC8B0FF,0.45);
                return jitter(edge&&!side?shade(c,0.8):c,3,n);}
            // A feather of light: white-gold along its quill, fading to lavender at its edges.
            case "plume":{
                int dx=Math.min(x,w-1-x);double t=(y+0.5)/h;
                int c=mix(0xFFFFFF,0xB9B4E4,t*0.7);
                if(w>2&&x==w/2)return mix(0xFFF6CC,0xF2C860,t)|GLOW;
                if(dx==0)c=mix(c,0x8E8ABF,0.35);
                if(side&&(y+(x<w/2?x:w-1-x))%4==3)c=mix(c,0x8280B4,0.4);
                return jitter(c,3,n);}
            // Faceted metal with a dark joint at the bottom, warm rim and diagonal reflection.
            case "enamel":{
                int dx=Math.min(x,w-1-x),dy=Math.min(y,h-1-y);
                double t=(y+0.5)/h;
                int c=mix(mix(k,0xF4F2FE,0.19),mix(k,0x0C0924,0.54),t);
                if(y==0)c=mix(k,0xFFF8D9,0.55);
                else if(y==h-1)c=mix(k,0x0A091D,0.64);
                else if(dx==0)c=shade(k,x==0?1.14:0.66);
                else if(dx==1&&dy==1&&w>4&&h>3)c=0xFFDF99;
                else if((x+y/2)%7==1)c=mix(c,0xFBF6FF,0.17);
                return jitter(c,3,n);}
            case "damask":{
                int dx=Math.min(x,w-x-1);
                int c=jitter(mix(k,0x120B2C,0.48*(1-y/(double)h)),3,n);
                if(dx%4==1)c=mix(c,0xEBACD9,0.13);
                if(dx%4==2)c=shade(c,0.68);
                return edge?shade(c,0.72):c;}
            case "basalt":{
                int c=mix(0x1E1926,0x63343A,Math.floorMod(hash(x/2,y/3,2),9)/12.0);
                if(side&&w>2&&h>3){
                    int line=Math.floorMod(x+y/2+(y/3)%2,w);
                    if(line==1&&y>0&&y<h-1)return (y%4==1?0xFFBC4F:0xF24213)|GLOW;
                    if(line==2&&y%4==1)return 0xA01C13;
                }
                return jitter(edge?shade(c,.75):c,6,n);}
            case "gilt":{
                int c=y==0?0xFFE6A1:y==h-1?0x854520:x==0?0xFFD678:x==w-1?0xA86328:0xDB8F2D;
                if(y>0&&y<h-1&&x>0&&x<w-1&&(x+y)%5==0)c=0xFFF0B5;
                return jitter(c,4,n);}
            case "opal":{
                double t=(x+y*1.4)/Math.max(1,w+h*1.4-2.4);
                if(x==0&&y==0)return mix(k,0xFFFFFF,.74)|GLOW;
                if(x+y==1)return mix(k,0xFFFFFF,.28)|GLOW;
                return t>.8?shade(k,.45):k|GLOW;}

            case "crystal":{int c=jitter(k,10,n);if(Math.floorMod(x+y,4)==0)c=mix(k,0xFFFFFF,0.55);else if(Math.floorMod(x-y,5)==0)c=shade(k,0.78);return c|GLOW;}
            case "glow":{return jitter(k,8,n)|GLOW;}
            case "cloth":{int c=jitter(k,5,n);if(x%3==2)c=shade(c,0.82);if(side&&y>=h-1)return shade(k,0.55);return edge?shade(c,0.88):c;}
            case "hair":{int streak=Math.floorMod(hash(x,0,7),5);int c=streak==0?mix(k,0xFFFFFF,0.35):streak==1?shade(k,0.7):k;c=jitter(c,6,n);
                if(y==0&&!face.equals("down"))c=mix(k,0xFFFFFF,0.45);return edge?shade(c,0.85):c;}
            case "fur":{int c=jitter(k,12,n);if(Math.floorMod(n>>5,5)==0)c=mix(c,0xFFFFFF,0.25);return edge?shade(c,0.85):c;}
            case "skin":{int c=jitter(k==0?0xE8D2C0:k,4,n);return edge?shade(c,0.92):c;}
        }
        switch(style){
            case "void":return jitter(0x06070A,3,n);
            case "shadow":{int c=jitter(0x14121C,4,n);if(Math.floorMod(n>>4,19)==0)return 0x3AFF8A|GLOW;if(Math.floorMod(x+2*y,5)==0)c=0x1E1A2A;return edge?shade(c,0.7):c;}
            case "rags":{int c=jitter(0x221E2C,5,n);if(x%3==1)c=jitter(0x2C2638,4,n);if(side&&y>=h-1&&Math.floorMod(x,2)==0)return 0x0E0C14;return edge?shade(c,0.8):c;}
            case "iron":{int c=jitter(0x4A4A52,6,n);if(Math.floorMod(n>>6,13)==0)c=0x6A3A22;if(y==0&&side)c=0x6A6A74;return edge?shade(c,0.7):c;}
            case "chain":{int c=Math.floorMod(x+y,3)==0?0x8A8A94:Math.floorMod(x+y,3)==1?0x5A5A64:0x2E2E34;return jitter(c,4,n);}
            case "char":{int c=jitter(0x2A2426,6,n);if(Math.floorMod(n>>6,9)==0)c=0x3C3436;return edge?shade(c,0.7):c;}
            case "ember":{int c=jitter(0xFF8A2A,14,n);if(Math.floorMod(x+y,3)==0)c=0xFFD27A;return c|GLOW;}
            case "bone":{int c=jitter(0xE2DAC4,8,n);if(Math.floorMod(n>>7,13)==0)c=0xB7AE95;return edge?shade(c,0.78):c;}
            case "horn":{double t=h<=1?0:y/(double)(h-1);int c=jitter(mix(0x2A2420,0xC8B89A,side?1-t:0.5),6,n);if(y%3==0&&side)c=shade(c,0.8);return c;}
            case "coins":{int cx=Math.floorMod(x,3),cy=Math.floorMod(y,3);int c=cx==1&&cy==1?0x9A6A14:jitter(0xF2C440,10,n);if(cx==0&&cy==0)c=0xFFF0A0;return c;}
            case "flesh":{int c=jitter(0x5A0E14,8,n);if(Math.floorMod(n>>5,7)==0)c=0x8A2A30;if(Math.floorMod(x*7+y*3,13)==0)c=0xB04048;return c;}
            case "leather":{int c=jitter(0x5A3A22,6,n);if(x%4==3)c=0x4A2E1A;return edge?shade(c,0.75):c;}
            case "blade":{int c=jitter(0xC8CED8,4,n);if(x==w/2&&w>2)c=0x8E96A6;if(x==0||x==w-1)c=0xF2F6FF;return c;}
            case "obsidian":{int c=jitter(0x1A1424,5,n);if(Math.floorMod(n>>6,17)==0)c=0x3B2A5A;return edge?shade(c,0.75):c;}
            default:throw new IllegalArgumentException(style);
        }
    }
    static final String[] FACES={"up","down","east","north","west","south"};
    // Atlas coordinates may be shared only when the complete material and every decal agree.
    // Linked insertion order and stable sorting keep regeneration reproducible.
    static void pack(Model m){
        Map<Cube,StringBuilder> keys=new LinkedHashMap<>();
        for(Bone b:m.bones)for(Cube c:b.cubes)
            keys.put(c,new StringBuilder(c.style).append(Arrays.toString(c.size)));
        for(Deco d:m.decos){
            int[] face=d.cube.face(d.face);
            if(d.x<0||d.y<0||d.x+d.w>face[2]||d.y+d.h>face[3])
                throw new IllegalArgumentException(m.id+" decal outside "+d.face+" of "+d.cube.style);
            keys.get(d.cube).append('/').append(d.face).append(':').append(d.x).append(',').append(d.y)
                .append(',').append(d.w).append(',').append(d.h).append(',').append(d.color).append(',').append(d.glow);
        }
        Map<String,Cube> tiles=new LinkedHashMap<>();
        for(var entry:keys.entrySet()){
            Cube c=entry.getKey(),first=tiles.putIfAbsent(entry.getValue().toString(),c);
            if(first!=null)c.uv=first.uv;
        }
        var all=new ArrayList<>(tiles.values());
        all.sort(Comparator.comparingInt(Cube::boxH).thenComparingInt(Cube::boxW).reversed());
        // Only the two caps sit above the four side faces. Reuse the two empty corners
        // of a deep box for smaller details. This packing step runs only in the art tool.
        BitSet used=new BitSet();
        int h=0;
        for(Cube c:all){
            int w=c.boxW(),d=c.size[2];
            if(w>m.tw)throw new IllegalStateException(m.id+": oversized tile");
            search: for(int top=0;top<=h;top++){
                column: for(int left=0;left<=m.tw-w;left++){
                    int start=top*m.tw+left;
                    for(int row=0;row<c.boxH();row++){
                        int pad=row<d?d:0,offset=start+row*m.tw;
                        int hit=used.nextSetBit(offset+pad);
                        if(hit>=0&&hit<offset+w-pad)continue column;
                    }
                    c.uv[0]=left;c.uv[1]=top;
                    for(int row=0;row<c.boxH();row++){
                        int pad=row<d?d:0,offset=start+row*m.tw;
                        used.set(offset+pad,offset+w-pad);
                    }
                    h=Math.max(h,top+c.boxH());
                    break search;
                }
            }
        }
        m.th=16;while(m.th<h)m.th*=2;
    }
    // Small motifs stay on the base mesh. A '.' leaves the material intact.
    static void motif(Model m,Cube c,String face,int left,int top,int[] palette,String... rows){
        for(int y=0;y<rows.length;y++)for(int x=0;x<rows[y].length();x++){
            char key=rows[y].charAt(x);if(key=='.')continue;
            int color=palette[Character.digit(key,16)];
            m.deco(c,face,x+left,y+top,1,1,color&0xffffff,(color&GLOW)!=0);
        }
    }
    static void front(Model m,Cube c,int[] palette,String... rows){
        motif(m,c,"north",0,0,palette,rows);
    }
    static void trim(Model m,Cube c,int y,int dark,int bright){
        m.band(c,y,1,dark,false);m.band(c,y+1,1,bright,false);
    }
    static void paint(Model m,File tex,File glow) throws Exception {
        BufferedImage img=new BufferedImage(m.tw,m.th,BufferedImage.TYPE_INT_ARGB),gm=new BufferedImage(m.tw,m.th,BufferedImage.TYPE_INT_ARGB);
        int seed=m.id.hashCode();
        Set<int[]> painted=new HashSet<>();
        for(Bone b:m.bones)for(Cube c:b.cubes){
            if(!painted.add(c.uv))continue;
            seed++;
            for(String f:FACES){
                int[] r=c.face(f);
                for(int x=0;x<r[2];x++)for(int y=0;y<r[3];y++){
                    int v=base(c.style,f,x,y,r[2],r[3],hash(x,y,seed+f.hashCode()));
                    if(v==-1)continue; // open air at the wing edges
                    int rgb=v&0xFFFFFF;
                    if((v&GLOW)==0)rgb=shade(rgb,switch(f){case "up"->1.12;case "down"->0.7;case "south"->0.9;case "east","west"->0.86;default->1.0;});
                    img.setRGB(r[0]+x,r[1]+y,0xFF000000|rgb);
                    if((v&GLOW)!=0)gm.setRGB(r[0]+x,r[1]+y,0xFF000000|rgb);
                }
            }
        }
        for(Deco d:m.decos){
            int[] r=d.cube.face(d.face);
            for(int x=0;x<d.w;x++)for(int y=0;y<d.h;y++){
                if(d.x+x>=r[2]||d.y+y>=r[3])continue;
                int px=r[0]+d.x+x,py=r[1]+d.y+y;
                img.setRGB(px,py,0xFF000000|d.color);gm.setRGB(px,py,d.glow?0xFF000000|d.color:0);
            }
        }
        ImageIO.write(img,"png",tex);ImageIO.write(gm,"png",glow);
    }
    /** the same texture turned to weathered stone, for the lord's statue */
    static void statue(File tex,File out,File glow,File glowOut) throws Exception {
        var src=ImageIO.read(tex);var img=new BufferedImage(src.getWidth(),src.getHeight(),BufferedImage.TYPE_INT_ARGB);
        for(int x=0;x<src.getWidth();x++)for(int y=0;y<src.getHeight();y++){
            int p=src.getRGB(x,y),a=p>>>24;if(a==0)continue;
            double lum=(((p>>16)&255)*0.3+((p>>8)&255)*0.59+(p&255)*0.11)/255.0;
            int c=mix(0x3C3A3A,0xC8C4BC,0.22+lum*0.7);
            int n=hash(x,y,7);if(Math.floorMod(n,7)==0)c=mix(c,0x2A2828,0.3);else if(Math.floorMod(n>>5,11)==0)c=mix(c,0x5A6A4A,0.25);
            img.setRGB(x,y,a<<24|c);
        }
        ImageIO.write(img,"png",out);Files.copy(glow.toPath(),glowOut.toPath(),StandardCopyOption.REPLACE_EXISTING);
    }

    // ------------------------------------------------------------------ json
    static String num(double d){double r=Math.round(d*1000)/1000.0;return r==Math.rint(r)?Long.toString((long)r):String.format(Locale.ROOT,"%.3f",r).replaceAll("0+$","");}
    static String val(Object o){return o instanceof String s?"\""+s+"\"":num(((Number)o).doubleValue());}
    static String vec(double... v){StringBuilder s=new StringBuilder("[");for(int i=0;i<v.length;i++){if(i>0)s.append(", ");s.append(num(v[i]));}return s.append("]").toString();}
    static String vec(Object[] v){StringBuilder s=new StringBuilder("[");for(int i=0;i<v.length;i++){if(i>0)s.append(", ");s.append(val(v[i]));}return s.append("]").toString();}
    static String geo(Model m){
        StringBuilder s=new StringBuilder();
        s.append("{\n\t\"format_version\": \"1.12.0\",\n\t\"minecraft:geometry\": [\n\t\t{\n\t\t\t\"description\": {\n");
        s.append("\t\t\t\t\"identifier\": \"geometry.").append(m.id).append("\",\n\t\t\t\t\"texture_width\": ").append(m.tw)
         .append(",\n\t\t\t\t\"texture_height\": ").append(m.th).append(",\n\t\t\t\t\"visible_bounds_width\": 6,\n\t\t\t\t\"visible_bounds_height\": 6,\n\t\t\t\t\"visible_bounds_offset\": [0, 1.5, 0]\n\t\t\t},\n\t\t\t\"bones\": [\n");
        for(int i=0;i<m.bones.size();i++){
            Bone b=m.bones.get(i);
            s.append("\t\t\t\t{\"name\": \"").append(b.name).append("\"");
            if(b.parent!=null)s.append(", \"parent\": \"").append(b.parent).append("\"");
            s.append(", \"pivot\": ").append(vec(b.pivot));
            if(b.rotation!=null)s.append(", \"rotation\": ").append(vec(b.rotation));
            if(!b.cubes.isEmpty()){
                s.append(", \"cubes\": [");
                for(int j=0;j<b.cubes.size();j++){
                    Cube c=b.cubes.get(j);if(j>0)s.append(", ");
                    s.append("{\"origin\": ").append(vec(c.origin)).append(", \"size\": ").append(vec(c.size[0],c.size[1],c.size[2])).append(", \"uv\": ").append(vec(c.uv[0],c.uv[1]));
                    if(c.inflate!=0)s.append(", \"inflate\": ").append(num(c.inflate));
                    if(c.rot!=null)s.append(", \"pivot\": ").append(vec(c.pivot)).append(", \"rotation\": ").append(vec(c.rot));
                    s.append("}");
                }
                s.append("]");
            }
            s.append("}").append(i<m.bones.size()-1?",":"").append("\n");
        }
        return s.append("\t\t\t]\n\t\t}\n\t]\n}\n").toString();
    }
    @SuppressWarnings("unchecked")
    static String channel(Object value){
        if(value instanceof Object[] v)return vec(v);
        StringBuilder s=new StringBuilder("{");boolean first=true;
        for(var e:((TreeMap<Double,Object[]>)value).entrySet()){if(!first)s.append(", ");first=false;s.append("\"").append(num(e.getKey())).append("\": ").append(vec(e.getValue()));}
        return s.append("}").toString();
    }
    static String anims(Model m){
        StringBuilder s=new StringBuilder("{\n\t\"format_version\": \"1.8.0\",\n\t\"animations\": {\n");
        int i=0;
        for(var e:m.anims.entrySet()){
            Anim a=e.getValue();
            s.append("\t\t\"").append(e.getKey()).append("\": {\n");
            if(a.loop)s.append("\t\t\t\"loop\": true,\n");
            s.append("\t\t\t\"animation_length\": ").append(num(a.length)).append(",\n\t\t\t\"bones\": {\n");
            int j=0;
            for(var bone:a.bones.entrySet()){
                s.append("\t\t\t\t\"").append(bone.getKey()).append("\": {");
                int k=0;for(var ch:bone.getValue().entrySet()){if(k++>0)s.append(", ");s.append("\"").append(ch.getKey()).append("\": ").append(channel(ch.getValue()));}
                s.append("}").append(++j<a.bones.size()?",":"").append("\n");
            }
            s.append("\t\t\t}\n\t\t}").append(++i<m.anims.size()?",":"").append("\n");
        }
        return s.append("\t}\n}\n").toString();
    }

    // ------------------------------------------------------------------ shared pieces
    /** a ring of n bars round (cx,cy) at depth z, radius r, in the bone's x-y plane */
    static void ring(Bone b,double cx,double cy,double z,double r,int n,int length,int thick,String style){
        for(int i=0;i<n;i++){double a=Math.PI*2*i/n,x=cx+Math.cos(a)*r,y=cy+Math.sin(a)*r;
            b.c(x-length/2.0,y-thick/2.0,z,length,thick,1,style).inflate(i%2*.045).turn(x,y,z+0.5,0,0,-(Math.toDegrees(a)+90));}
    }
    /** a hanging chain of links from (x,y,z) down, each link a bone of its own so it swings */
    static void chain(Model m,String name,String parent,double x,double y,double z,int links){
        String p=parent;
        for(int i=0;i<links;i++){
            Bone l=m.bone(name+i,p,x,y-i*3,z);
            if(i%2==0)l.c(x-0.5,y-i*3-3,z-1,1,3,2,"chain");else l.c(x-1,y-i*3-3,z-0.5,2,3,1,"chain");
            p=l.name;
        }
    }
    static Bone find(Model m,String name){for(Bone b:m.bones)if(b.name.equals(name))return b;throw new IllegalArgumentException(m.id+": no bone "+name);}
    /** a weapon socket: an empty bone where the lord's separate weapon model is drawn */
    static void socket(Model m,String parent,double x,double y,double z){m.bone("weapon",parent,x,y,z);}

    // 黄金王 · ivory, garnet, blackened gold. The royal blades follow the animated halo as one separate mesh.
    static Model pride(){
        Model m=new Model("pride_lord",128);
        String G="gilt",A="enamel:EBA635",D="enamel:38263B",C="damask:AC1439",R="opal:FF2438",W="enamel:FFF0C6";
        int[] p={0x251629,0x803B20,0xF3A530,0xFFE99E,0xFA203D|GLOW,0xFFF691|GLOW,0xAB1234,0xFFF8E4};
        m.bone("root",null,0,0,0);
        Bone hips=m.bone("hips","root",0,22,0);
        hips.c(-4.5,20,-2.5,9,5,5,D).inflate(-.04);
        Cube belt=hips.c(-5,21,-3,10,2,6,G);front(m,belt,p,"1223443221","0102332010");
        Bone sash=m.bone("tasset_front","hips",0,21,-3);
        Cube silk=sash.c(-3.5,11,-3.8,7,10,1,C);
        front(m,silk,p,"3233323","2063602","1.626.1","..121..","...3...","..242..",".21612.","21...12","1232321","0123210");
        sash.c(-1.5,10.3,-4,3,2,1,G);
        for(int s:new int[]{-1,1}){
            String n=s<0?"right":"left"; double x=2.6*s;
            Bone tas=m.bone("tasset_"+n,"hips",s*5,21,0);
            tas.c(s*5-.5,13,-2.5,1,8,5,A).inflate(.035).turn(s*5,21,0,0,0,10*s);
            Bone thigh=m.bone(n+"_thigh","hips",x,21,0).rot(0,0,-s*4);
            thigh.c(x-1.5,13,-1.5,3,8,3,D);thigh.c(x-2,15,-2.2,4,5,1,A);
            Bone leg=m.bone(n+"_shin",n+"_thigh",x,13,0);
            Cube boot=leg.c(x-2,4,-2,4,9,4,A);
            front(m,boot,p,"3113","2332","0220","1331","1221",".11.",".22.","1001","2332");
            leg.c(x-2.5,11,-2.5,5,2,5,G).inflate(.065);leg.c(x-1,11,-3.1,2,2,1,R);
            leg.c(x-2,2,-4,4,2,6,D);leg.c(x-1.5,2,-6,3,2,3,G).turn(x,3,-4,-14,0,0);
        }
        Bone coat=m.bone("coat_a","hips",0,22,3);coat.c(-5,12,3,10,10,1,D);
        Bone coat2=m.bone("coat_b","coat_a",0,12,3);trim(m,coat2.c(-5.5,2,3,11,10,1,C),8,0x722027,0xFFCE69);
        Bone body=m.bone("body","hips",0,24,0);
        body.c(-4.5,23,-2.5,9,12,5,D);
        Cube chest=body.c(-5.5,26,-3.3,11,9,2,A).inflate(.04);
        front(m,chest,p,"33210001233","12231013221","01223232210","30102220103","23310301332","01232223210","..0123210..","21..030..12","10221212201");
        body.c(-1.5,29,-4,3,3,1,R).turn(0,30.5,-3.5,0,0,45);
        body.c(-4,35,-3,8,2,6,G);body.c(-2,36,-2,4,3,4,D);
        for(int s:new int[]{-1,1}){
            String n=s<0?"right":"left"; double x=s*6.2;
            Bone pa=m.bone(n+"_pauldron","body",x,35,0);
            for(int i=0;i<3;i++){
                int w=8-i;double center=x+s*(1.2-i*.32);
                Cube layer=pa.c(center-w*.5,34.2-i*1.55,-4+i*.41,w,2,8-i,i==1?D:A).turn(x,35-i*1.55,0,0,0,s*(18+i*6));
                m.band(layer,0,1,i==1?0xAA531F:0xFFE59D,false);
            }
            pa.c(x+s*2-1,34.3,-1.5,2,5,3,G).turn(x+s*2,35,0,0,0,-s*38);
            pa.c(x+s*2-1,33.3,-4.45,2,2,1,R).turn(x+s*2,34.3,-4,0,0,45);
            Bone arm=m.bone(n+"_arm","body",x,33,0);arm.c(x-1.5,25,-1.5,3,8,3,D);
            Bone fore=m.bone(n+"_forearm",n+"_arm",x,25,0);
            Cube bracer=fore.c(x-2,18,-2,4,7,4,A);
            front(m,bracer,p,"3333","2112","2442","0220","1331","1001","3223");
            fore.c(x-2.5,22.5,-2.5,5,2,5,G).inflate(.035);fore.c(x-1.5,15,-2,3,3,4,D);
            if(s<0)m.bone("right_item","right_forearm",x,16,0);
            else socket(m,"left_forearm",x,16,0);
        }
        String parent="body";
        for(int i=0;i<3;i++){
            String name=new String[]{"cape_top","cape_mid","cape_low"}[i];int w=14+2*i,h=i==2?14:9,y=new int[]{35,26,17}[i];
            Bone cape=m.bone(name,parent,0,y,3.4);parent=name;
            Cube cloth=cape.c(-w/2.,y-h,3.5,w,h,1,C);
            for(String f:List.of("north","south")){
                for(int k:new int[]{0,w-1})m.deco(cloth,f,k,0,1,h,0xE29830,false);
                if(i==2)motif(m,cloth,f,0,h-4,p,"2....2......2....2","22..232....232..22","123321233332123321","001100012210001100");
            }
            if(i==0)motif(m,cloth,"south",2,0,p,"2...33...2","22..22..22",".232..232.",".22344322.","..121121..","...2332...","....22....");
        }
        Bone head=m.bone("head","body",0,37,0);
        Cube face=head.c(-3.5,38,-3.5,7,7,7,D);
        front(m,face,p,"2223222","3124213","1302031","0542450","2013102","0212120","..131..");
        head.c(-4,43,-4,8,3,8,A);head.c(-.5,39,-4,1,5,1,G).inflate(.05);
        for(int s:new int[]{-1,1}){
            head.c(s*3.5-.5,38,-3.1,1,6,5,G).turn(s*3.5,43,0,-8,0,6*s);
            head.c(s*3.7-.5,38,-1,1,2,1,R).inflate(.035);
        }
        double[][] tufts={{0,-1,-55,0},{-2,-1,-50,16},{2,-1,-50,-16},{-1.5,1.5,-75,12},{1.5,1.5,-75,-12},{-3,.5,-35,24},{3,.5,-35,-24}};
        for(int i=0;i<tufts.length;i++){
            var a=tufts[i];Bone spike=m.bone("spike"+i,"head",a[0],45,a[1]).rot(a[2],0,a[3]);
            spike.c(a[0]-1,45,a[1]-1,2,i==0?7:5,2,i%2==0?G:W);
        }
        Bone crown=m.bone("crown","head",0,48.5,0);
        for(int i=0;i<8;i++){
            double a=45*i,x=4.6*Math.sin(Math.toRadians(a)),z=-4.6*Math.cos(Math.toRadians(a));
            crown.c(x-2,48,z-.5,4,1,1,G).inflate(i%2==0?.04:0).turn(x,48,z,0,-a,0);
            Cube point=crown.c(x-.5,49,z-.5,1,i%2==0?4:2,1,G);
            m.band(point,0,1,0xFF4250,true);
        }
        Bone halo=m.bone("halo","body",0,31,7);
        ring(halo,0,31,6.5,12,18,5,2,G);
        for(int i=0;i<6;i++){
            double a=Math.PI*i/3;double x=Math.sin(a)*12,y=31+Math.cos(a)*12;
            halo.c(x-1.5,y-1.5,6,3,3,1,R).turn(x,y,6.5,0,0,i*60+45);
        }
        // Keep the floating arsenal clear of the floor when its radius expands.
        m.anim("idle",true,4).p("root",0,wave(0.9,90,0,2.5),0).s("body",1,wave(0.012,180,0,1),1)
            .r("head",wave(2,45,0,-4),wave(4,30,0,0),0).r("crown",0,spin(90),0).p("crown",0,wave(0.3,90,90,0),0)
            .r("halo",0,0,spin(-45)).r("cape_top",wave(3,90,0,4),0,0).r("cape_mid",wave(4,90,45,3),0,0)
            .r("cape_low",wave(6,90,90,4),0,0).r("coat_a",wave(3,90,30,3),0,0).r("coat_b",wave(5,90,75,3),0,0)
            .r("tasset_front",wave(3,90,0,-2),0,0).r("tasset_left",0,0,wave(2,90,0,-2)).r("tasset_right",0,0,wave(2,90,90,2))
            .r("right_arm",wave(3,90,0,-8),0,wave(2,90,0,6)).r("right_forearm",-25,0,0).r("left_arm",-15,0,-38)
            .r("left_forearm",-70,0,0).r("right_thigh",wave(3,90,0,10),0,0).r("left_thigh",wave(3,90,90,4),0,0).r("right_shin",18,0,0)
            .r("left_shin",10,0,0).r("spike0",wave(2,90,0,0),0,0).r("spike1",wave(2,90,30,0),0,0).r("spike2",wave(2,90,60,0),0,0)
            .r("spike3",wave(2,90,90,0),0,0).r("spike4",wave(2,90,120,0),0,0).r("spike5",wave(2,90,150,0),0,0)
            .r("spike6",wave(2,90,180,0),0,0);
        m.anim("walk",true,4).p("root",0,wave(0.9,90,0,2.5),0).r("body",9,0,0).r("halo",0,0,spin(-90)).r("crown",0,spin(180),0)
            .r("cape_top",wave(4,180,0,18),0,0).r("cape_mid",wave(6,180,45,12),0,0).r("cape_low",wave(8,180,90,12),0,0)
            .r("coat_a",wave(4,180,30,15),0,0).r("coat_b",wave(6,180,75,10),0,0).r("right_thigh",22,0,0).r("left_thigh",14,0,0)
            .r("right_shin",20,0,0).r("left_shin",16,0,0).r("right_arm",10,0,8).r("left_arm",-15,0,-38).r("left_forearm",-70,0,0);
        m.anim("attack",false,0.5).rk("right_arm",0,0,0,0).rk("right_arm",0.2,-150,0,15).rk("right_arm",0.5,0,0,0);
        m.anim("dormant",true,4).p("root",0,wave(0.4,90,0,1.2),0).r("head",20,0,0).r("halo",0,0,spin(-15)).s("halo",0.75,0.75,0.75)
            .r("crown",0,spin(30),0).p("crown",0,-0.8,0).r("right_arm",-55,35,0).r("left_arm",-55,-35,0).r("right_forearm",-55,0,0)
            .r("left_forearm",-55,0,0).r("right_thigh",4,0,0).r("left_thigh",4,0,0).r("cape_top",2,0,0).r("cape_mid",2,0,0)
            .r("cape_low",2,0,0);
        m.anim("gate",true,1).r("right_arm",-165,0,18).r("right_forearm",-5,0,0).r("left_arm",-35,0,-65).r("left_forearm",-10,0,0)
            .r("head",-8,0,0).r("body",-4,0,0).s("halo",1.3,1.3,1.3).r("halo",0,0,spin(-360)).p("halo",0,8,0).r("crown",0,spin(360),0)
            .r("cape_top",wave(4,720,0,22),0,0).r("cape_mid",wave(6,720,45,14),0,0).r("cape_low",wave(8,720,90,12),0,0);
        m.anim("chain",true,1).r("left_arm",-90,-15,0).r("left_forearm",-5,0,0).r("right_arm",-15,0,10).r("right_forearm",-60,0,0)
            .r("body",-3,18,0).r("head",-5,-12,0).r("halo",0,0,spin(-180)).s("halo",1.1,1.1,1.1);
        m.anim("volley",true,1).r("right_arm",-172,0,22).r("left_arm",-172,0,-22).r("right_forearm",0,0,0).r("left_forearm",0,0,0)
            .r("head",-28,0,0).r("body",-8,0,0).s("halo",1.6,1.6,1.6).r("halo",0,0,spin(-720)).p("halo",0,16,0).r("weapon",-116,13,10)
            .r("crown",0,spin(720),0).r("cape_top",wave(8,1080,0,28),0,0).r("cape_mid",wave(10,1080,45,18),0,0)
            .r("cape_low",wave(12,1080,90,15),0,0);
        return m;
    }
    // The Archer's recurved sun bow and a luminous bowstring. The king casts volleys with his free hand.
    static Model prideBow(){
        Model m=new Model("pride_bow",16);
        double x=6.2,y=16;
        Bone bow=m.bone("longbow",null,x,y,0).rot(85,143,10);
        bow.c(x-1,y-3,-1,2,6,2,"leather");
        for(int s:new int[]{-1,1}){
            bow.c(x-1.5,y+s*4-1.5,-1.5,3,3,3,"gilt");
            bow.c(x-1,y+s*4-1,-2,2,2,1,"opal:FF2E35").turn(x,y+s*4,-1.5,0,0,45);
            bow.c(x-1,y+s*8-4,-1,2,8,2,"gilt").turn(x,y+s*4,0,0,0,-s*33);
            bow.c(x-5.4,y+s*13.3-3,-1,2,6,2,"enamel:A22337").inflate(.035).turn(x-4.4,y+s*10.6,0,0,0,-s*42);
            bow.c(x-8.9,y+s*17.6-2,-.5,1,4,1,"opal:FFCC51").turn(x-8.4,y+s*15.6,0,0,0,s*27);
            bow.c(x+1,y+s*6.5-3,-.5,1,6,1,"opal:FFF290").turn(x+1.5,y+s*4,0,0,0,s*21);
        }
        bow.c(x-8.85,y-16,0,1,32,1,"glow:FFE299");
        return m;
    }
    static Model prideBlades(){
        Model m=new Model("pride_blades",16);
        int[] p={0x321539,0xA95020,0xF9AF37,0xFFEEAE,0xFF244A|GLOW,0xFFFFE8|GLOW};
        for(int i=0;i<6;i++){
            Bone b=m.bone("halo_blade"+i,null,0,31,7).rot(0,0,60*i);
            b.c(-.5,43,6.5,1,4,1,"enamel:792540").inflate(.08);
            Cube guard=b.c(-3.5,46,6.3,7,2,1,"gilt");
            front(m,guard,p,"3204023","0123210");
            Cube blade=b.c(-1.5,48,6.5,3,8,1,"blade");
            for(String f:List.of("north","south"))motif(m,blade,f,0,0,p,"353","353","323","303","343","303","323","121");
            b.c(-.5,56,6.5,1,3,1,"opal:FFF0A2");
        }
        return m;
    }

    // ================================================================== 暴怒之主 · 狂王
    /**
     * A hulking horned beast, hunched forward: charred hide split by glowing cracks, great curling horns, a jaw that opens on
     * a furnace, broken shackles on wrists and ankles with chains that swing, spikes down its spine, a short tail.
     */
    static Model wrath(){
        Model m=new Model("wrath_lord",128);
        String HIDE="basalt",IRON="iron",HORN="horn",BONE="bone",FIRE="ember";
        m.bone("root",null,0,0,0);
        Bone hips=m.bone("hips","root",0,24,2);
        hips.c(-6,21,-1,12,6,8,HIDE);hips.c(-6.5,22,-1.5,13,2,9,"leather");
        Bone loinF=m.bone("loin_front","hips",0,22,-1.5);loinF.c(-4,14,-2,8,8,1,"cloth:5A1414");
        Bone loinB=m.bone("loin_back","hips",0,22,7);loinB.c(-4.5,13,6.5,9,9,1,"cloth:5A1414");
        for(int side=-1;side<=1;side+=2){
            String n=side<0?"right":"left";double x=side*4.5;
            Bone thigh=m.bone(n+"_thigh","hips",x,22,2).rot(-22,0,side*-6);
            thigh.c(x-3,13,-1,6,10,6,HIDE);thigh.c(x-3.5,18,-1.5,7,3,7,HIDE);
            Bone shin=m.bone(n+"_shin",n+"_thigh",x,13,2).rot(48,0,0);
            shin.c(x-2,4,0,4,9,4,HIDE);shin.c(x-2.6,6,-0.6,5,3,5,IRON);
            chain(m,n+"_ankle_chain",n+"_shin",x+side*2.6,6,2,2);
            Bone foot=m.bone(n+"_foot",n+"_shin",x,4,2).rot(-26,0,0);
            foot.c(x-2.5,0,-3,5,4,6,HIDE);
            for(int t=0;t<3;t++)foot.c(x-2+t*1.5,0,-5,1,2,2,BONE);
            foot.c(x-1,0,3,2,2,2,BONE);
        }
        Bone body=m.bone("body","hips",0,26,2).rot(15,0,0);
        body.c(-7,26,-3,14,10,9,HIDE);
        body.c(-6,27,-4,12,7,1,HIDE);
        for(int s:new int[]{-1,1})for(int i=0;i<3;i++)
            body.c(s*3.15-2.5,27+i*2.5,-4.65,5,1,1,"horn").turn(s*3.15,27+i*2.5,-4,-8,0,-s*24);
        for(int i=0;i<5;i++)body.c(-0.5,30+i*2.5,6,1,3,3,BONE).inflate(i%2*.04).turn(0,31+i*2.5,6,-30,0,0);   // the spine's spikes
        Bone chest=m.bone("chest","body",0,36,1);
        Cube torso=chest.c(-10,35,-4,20,8,10,HIDE).inflate(-.035);
        Cube core=chest.c(-2.5,36,-4.9,5,5,1,"opal:FF4511").turn(0,38.5,-4.4,0,0,45);
        int[] fire={0x130E1D,0x80322B,0xFB3B12|GLOW,0xFFA526|GLOW,0xFFFDAF|GLOW};
        front(m,core,fire,"01210","12321","23432","12321","01210");
        motif(m,torso,"north",0,0,fire,"1012............2101",".1012..........2101.","..1012........2101..","...1012......2101...","....1012....2101....");
        chest.c(-9.5,40,-3,5,4,8,HIDE);chest.c(4.5,40,-3,5,4,8,HIDE);   // the shoulders' mass
        for(int i=0;i<4;i++)chest.c(-0.5,43,0.5+i*2.4,1,3+(i%2),2,BONE).inflate(.05).turn(0,43,1+i*2.4,-25,0,0);
        // a broken collar of iron, its chain hanging from the front
        chest.c(-5,42,-4.5,10,2,1,IRON);chest.c(-5.5,42,-4,1,2,8,IRON).inflate(.06);chest.c(4.5,42,-4,1,2,8,IRON).inflate(.06);
        chain(m,"collar_chain","chest",0,42,-4.5,3);
        Bone neck=m.bone("neck","chest",0,43,-1).rot(-11,0,0);
        neck.c(-3,42,-4,6,5,6,HIDE);
        Bone head=m.bone("head","neck",0,46,-3);
        Cube skull=head.c(-4,44,-9,8,7,7,HIDE);
        // Scowling mask, a split basalt brow, tusks and a ridge of flame.
        front(m,skull,fire,"12100121","01211210","00022000","11033011","32011023","01000010","00111100");
        for(int s:new int[]{-1,1}){
            head.c(s*2.3-2.5,49,-10.3,5,2,4,"char").inflate(s<0?.035:0).turn(s*2.3,50,-9,0,0,-s*19);
            head.c(s*2.35-1.5,48.4,-10,3,1,1,"opal:FF6415").turn(s*2.35,49,-9,0,0,-s*19);
            head.c(s*3.3-.5,42.7,-11.4,1,4,2,BONE).turn(s*3.3,46,-10,-8,0,s*12);
            head.c(s*4.1-1,46,-6,2,7,3,FIRE).turn(s*4,46,-4,-25,0,-s*20);
        }
        Cube muzzle=head.c(-3,44,-11,6,4,2,"char").inflate(.04);
        front(m,muzzle,fire,"110011","000000","020020","000000");
        for(int i=0;i<3;i++)head.c(-2.5+i*2,43.5,-11.3,1,2,1,BONE).inflate(-.035);
        head.c(-3.5,50,-4,7,4,4,FIRE).turn(0,50,-3,-23,0,0);
        Bone jaw=m.bone("jaw","head",0,44.5,-4);
        jaw.c(-3.5,42,-11,7,2,7,HIDE);jaw.c(-3,43.5,-10.5,6,1,5,"flesh").inflate(.025);
        for(int i=0;i<3;i++)jaw.c(-2.5+i*2,44,-11,1,1,1,BONE).inflate(.065);
        for(int side=-1;side<=1;side+=2){
            String n=side<0?"right":"left";double x=side*4;
            // A flared ram horn on each side, with two broad changes of direction and a hot tip.
            Bone h0=m.bone(n+"_horn","head",x,50,-6).rot(0,0,side*57);
            Cube base=h0.c(x-2,49.5,-8,4,5,4,HORN);m.band(base,3,1,0xFF6722,true);
            Bone h1=m.bone(n+"_horn1",n+"_horn",x,54,-6).rot(13,0,-side*32);
            h1.c(x-1.5,53.5,-7.5,3,5,3,"char");
            Bone h2=m.bone(n+"_horn2",n+"_horn1",x,58,-6).rot(11,0,-side*39);
            Cube tip=h2.c(x-1,57.6,-7,2,4,2,"horn");m.band(tip,1,1,0xFF5621,true);
            Bone h3=m.bone(n+"_horn3",n+"_horn2",x,61,-6).rot(5,0,-side*20);
            h3.c(x-.5,60.6,-6.5,1,3,1,"opal:FF982A");
        }
        for(int side:new int[]{-1,1}){
            String n=side<0?"right":"left";double x=side*10;
            Bone arm=m.bone(n+"_arm","chest",x,41,0);
            Cube armSkin=arm.c(x-3.5,31,-3.5,7,11,7,HIDE);trim(m,armSkin,6,0x221B2A,0x73555A);
            arm.c(x-4.5,37.5,-4.5,9,6,9,"enamel:4E3640").turn(x,41,0,0,0,side*13);
            for(int i=0;i<3;i++){
                double px=x+side*(i*2-1);
                arm.c(px-1,42-i*.35,-3+i*2,2,6-i,2,i==0?"ember":"horn").inflate(.045).turn(px,42,0,-7*i,0,side*(16+i*16));
            }
            Bone fore=m.bone(n+"_forearm",n+"_arm",x,31,0);
            fore.c(x-3.5,20,-3.5,7,11,7,HIDE).inflate(.045);
            Cube cuff=fore.c(x-4.5,22,-4.5,9,5,9,"enamel:483645");
            trim(m,cuff,0,0x211626,0xA05A33);m.band(cuff,3,1,0xFF5313,true);
            fore.c(x-1+side*3,26,-1,2,6,2,"horn").turn(x+side*3,27,0,-12,0,side*40);
            chain(m,n+"_wrist_chain",n+"_forearm",x+side*4.5,22,0,4);
            Bone hand=m.bone(n+"_hand",n+"_forearm",x,20,0);
            hand.c(x-3,15,-3,6,5,6,HIDE);
        }
        Bone tail=m.bone("tail","hips",0,24,8).rot(-30,0,0);tail.c(-1.5,21,8,3,3,6,HIDE).inflate(.04);
        Bone tail1=m.bone("tail1","tail",0,22.5,14).rot(-15,0,0);tail1.c(-1,21.5,14,2,2,6,HIDE);tail1.c(-0.5,23,15,1,2,2,BONE);
        Bone tail2=m.bone("tail2","tail1",0,22.5,20);tail2.c(-0.5,22,20,1,1,4,FIRE);
        Bone embers=m.bone("embers","root",0,30,0);
        for(int i=0;i<7;i++){
            double a=Math.PI*2*i/7;
            embers.c(Math.cos(a)*17-.5,25+i*3,Math.sin(a)*13-.5,1,1,1,FIRE);
        }

        String[] chains={"right_wrist_chain","left_wrist_chain","collar_chain","right_ankle_chain","left_ankle_chain"};
        Anim idle=m.anim("idle",true,3);
        idle.p("root",0,-1.4,0).s("chest",wave(0.02,120,0,1),wave(0.02,120,0,1),wave(0.02,120,0,1)).r("head",wave(3,60,0,0),wave(6,40,0,0),0).r("jaw",wave(4,120,0,6),0,0)
            .r("right_arm",wave(3,120,0,-10),0,12).r("left_arm",wave(3,120,60,-10),0,-12).r("right_forearm",-30,0,0).r("left_forearm",-30,0,0)
            .r("tail",wave(6,90,0,-30),wave(12,60,0,0),0).r("tail1",wave(8,90,40,-15),0,0)
            .r("loin_front",wave(3,120,0,0),0,0).r("loin_back",wave(4,120,30,8),0,0);
        for(String c:chains)for(int i=0;i<(c.contains("wrist")?4:c.contains("collar")?3:2);i++)idle.r(c+i,wave(6,90,i*40,0),0,wave(5,70,i*50,0));
        idle.r("embers",0,spin(30),0).p("embers",0,wave(1.5,60,0,0),0);
        Anim walk=m.anim("walk",true,1.4);
        walk.r("embers",0,spin(60),0);
        walk.p("root",0,wave(.55,514,0,-1.55),0).r("right_thigh",wave(26,257,0,-3),0,0).r("left_thigh",wave(26,257,180,-3),0,0)
            .r("right_shin",wave(17,257,90,4),0,0).r("left_shin",wave(17,257,270,4),0,0)
            .r("right_arm",wave(22,257,180,-10),0,12).r("left_arm",wave(22,257,0,-10),0,-12).r("body",wave(3,514,0,30),wave(5,257,0,0),0)
            .r("head",wave(4,514,0,0),0,0).r("tail",-25,wave(18,257,0,0),0).r("loin_front",wave(12,257,0,-6),0,0).r("loin_back",wave(10,257,90,14),0,0);
        for(String c:chains)for(int i=0;i<(c.contains("wrist")?4:c.contains("collar")?3:2);i++)walk.r(c+i,wave(18,257,i*40,6),0,wave(10,257,i*50,0));
        m.anim("attack",false,0.6).rk("right_arm",0,-10,0,12).rk("right_arm",0.25,-170,0,20).rk("right_arm",0.45,-20,0,0).rk("right_arm",0.6,-10,0,12)
            .rk("right_forearm",0,-30,0,0).rk("right_forearm",0.25,-60,0,0).rk("right_forearm",0.45,0,0,0).rk("right_forearm",0.6,-30,0,0)
            .rk("body",0,0,0,0).rk("body",0.25,-12,0,0).rk("body",0.45,14,0,0).rk("body",0.6,0,0,0).rk("jaw",0,6,0,0).rk("jaw",0.3,28,0,0).rk("jaw",0.6,6,0,0);
        m.anim("charge",true,0.7).r("body",22,0,0).r("head",-10,0,0).r("jaw",22,0,0)
            .r("right_arm",55,0,20).r("left_arm",55,0,-20).r("right_forearm",-10,0,0).r("left_forearm",-10,0,0)
            .r("right_thigh",wave(40,514,0,-30),0,6).r("left_thigh",wave(40,514,180,-30),0,-6).r("right_shin",wave(30,514,90,40),0,0).r("left_shin",wave(30,514,270,40),0,0)
            .p("root",0,wave(1.5,1028,0,0),0).r("tail",-50,0,0);
        m.anim("slam",true,1).rk("right_arm",0,-170,0,25).rk("right_arm",0.5,-175,0,30).rk("right_arm",0.75,-20,0,-10).rk("right_arm",1,-170,0,25)
            .rk("left_arm",0,-170,0,-25).rk("left_arm",0.5,-175,0,-30).rk("left_arm",0.75,-20,0,10).rk("left_arm",1,-170,0,-25)
            .rk("body",0,-18,0,0).rk("body",0.5,-22,0,0).rk("body",0.75,36,0,0).rk("body",1,-18,0,0)
            .rk("jaw",0,10,0,0).rk("jaw",0.75,32,0,0).rk("jaw",1,10,0,0).r("right_forearm",-15,0,0).r("left_forearm",-15,0,0);
        m.anim("roar",true,1).r("head",-35,0,0).r("neck",-30,0,0).r("jaw",40,0,0).r("body",-10,0,0).r("chest",-8,0,0)
            .r("right_arm",-40,0,55).r("left_arm",-40,0,-55).r("right_forearm",-35,0,0).r("left_forearm",-35,0,0)
            .s("chest",wave(0.05,720,0,1.05),wave(0.05,720,0,1.05),wave(0.05,720,0,1.05)).r("tail",-60,wave(20,720,0,0),0);
        m.anim("stagger",true,1.5).r("head",wave(10,240,0,25),wave(18,120,0,0),wave(10,180,0,0)).r("jaw",18,0,0).r("body",wave(6,240,0,40),0,wave(8,120,0,0))
            .r("right_arm",20,0,30).r("left_arm",20,0,-30).r("right_forearm",-5,0,0).r("left_forearm",-5,0,0).p("root",0,-2,0);
        m.anim("dormant",true,4).p("root",0,-8,0).r("right_thigh",-59,0,4).r("left_thigh",-59,0,-4).r("right_shin",48,0,0).r("left_shin",48,0,0)
            .r("right_foot",11,0,0).r("left_foot",11,0,0).r("body",34,0,0).r("head",30,0,0).r("neck",10,0,0).r("jaw",2,0,0)
            .r("right_arm",-30,0,20).r("left_arm",-30,0,-20).r("right_forearm",-50,0,0).r("left_forearm",-50,0,0)
            .s("chest",wave(0.015,45,0,1),wave(0.015,45,0,1),wave(0.015,45,0,1)).r("tail",10,25,0);
        return m;
    }

    /** Mirrored gauntlets occupy the two hand sockets, even during the overhead slam. */
    static Model wrathClaw(int side){
        String name=side<0?"right":"left";
        Model m=new Model("wrath_claw_"+name,32);
        double x=side*10;Bone b=m.bone("gauntlet",null,x,20,0);
        Cube plate=b.c(x-4,15,-4,8,6,4,"enamel:482631").inflate(.04);
        front(m,plate,new int[]{0x191121,0xA64B22,0xFD4B18|GLOW,0xFFB739|GLOW},
            "11122111","01022010","00133100","01200210","02000020","11111111");
        b.c(x+side*3.4-1.5,15,-1,3,6,5,"enamel:6F3C30").inflate(.075);
        for(int i=0;i<3;i++){
            double cx=x+(i-1)*2.7;
            b.c(cx-1,11,-4.5,2,6,2,"horn").turn(cx,16,-3.5,-32,0,7*(i-1));
            b.c(cx-.5,9.2,-7.5,1,3,1,"opal:FF8327").turn(cx,12,-7,12,0,7*(i-1));
        }
        b.c(x-side*3.6-1,12,-1,2,5,2,"bone").turn(x-side*3.6,16,0,-30,0,0);
        return m;
    }
    // ================================================================== 嫉妒之主 · 无貌之影
    /**
     * A faceless shade in a ragged hooded cloak: a void where the face should be, one green eye burning in it, tatters
     * hanging from the cloak's hem that stir, bandaged arms, a clawed left hand; shards of shadow circling it. Its dagger
     * is a model of its own; a copied weapon shows at "right_item" instead.
     */
    static Model envy(){
        Model m=new Model("envy_lord",128);
        String RAG="damask:233647",WRAP="enamel:33465B",EYE="glow:6AFF9A";
        m.bone("root",null,0,0,0);
        Bone hips=m.bone("hips","root",0,14,0);
        hips.c(-3.5,13,-2,7,3,4,RAG);hips.c(-4,14,-2.5,8,1,5,"leather").inflate(.025);hips.c(-1,14,-2.8,2,1,1,"crystal:3AFF8A").inflate(.04);
        for(int side=-1;side<=1;side+=2){
            String n=side<0?"right":"left";double x=side*1.8;
            Bone thigh=m.bone(n+"_thigh","hips",x,13,0).rot(4,0,side*-2);thigh.c(x-1.2,7,-1.2,2,6,2,WRAP);
            Bone shin=m.bone(n+"_shin",n+"_thigh",x,7,0).rot(6,0,0);shin.c(x-1.2,1,-1.2,2,6,2,"shadow").inflate(.035);shin.c(x-1.5,0,-2.2,3,1,3,"rags");
        }
        // the cloak's hem: eight tatters round the waist, each its own bone so they stir
        for(int i=0;i<8;i++){double a=Math.PI*2*i/8,x=Math.sin(a)*3.4,z=-Math.cos(a)*2.6;int len=6+(i%3)*2;
            Bone t=m.bone("tatter"+i,"hips",x,13.5,z).rot(Math.cos(a)*-8,0,Math.sin(a)*8);
            t.c(x-1,13.5-len,z-0.5,2,len,1,RAG).turn(x,13.5,z,0,-Math.toDegrees(a),0);}
        Bone body=m.bone("body","hips",0,16,0);
        body.c(-3,16,-1.5,6,8,3,"shadow");
        body.c(-3.5,17,-2,7,7,1,RAG).inflate(.04);body.c(-3.5,17,1,7,7,1,RAG).inflate(.04);
        for(int i=0;i<3;i++)body.c(-3+i*0.4,18+i*2,-2.3,6-i,1,1,WRAP).inflate(.03);   // bindings across the chest
        Bone cloak=m.bone("cloak","body",0,24,1.5);cloak.c(-4.5,15,1.5,9,9,1,RAG);
        Bone cloak1=m.bone("cloak1","cloak",0,15,1.5);cloak1.c(-5,8,1.5,10,7,1,RAG);
        Bone cloak2=m.bone("cloak2","cloak1",0,8,1.5);for(int i=0;i<5;i++)cloak2.c(-5+i*2,2+(i%2)*2,1.5,2,6-(i%2)*2,1,RAG).inflate(i%2==0?.04:0);
        Bone mantle=m.bone("mantle","body",0,24,0);mantle.c(-5,22,-2.5,10,3,5,RAG).inflate(.07);mantle.c(-5.5,21,-2,1,3,4,RAG);mantle.c(4.5,21,-2,1,3,4,RAG);
        Bone head=m.bone("head","body",0,24,0);
        Cube face=head.c(-2.5,24.5,-2.6,5,6,5,"void");
        head.c(-3.5,24,-1.5,7,7,5,RAG);head.c(-3.5,30,-3.5,7,2,6,RAG).inflate(.045);head.c(-3.5,24,-3.5,1,7,2,RAG);head.c(2.5,24,-3.5,1,7,2,RAG);
        Bone peak=m.bone("hood_peak","head",0,31,1).rot(-16,0,0);peak.c(-2,31,0,4,3,4,RAG);peak.c(-1,33,1.5,2,3,2,RAG);peak.c(-0.5,35,2.5,1,2,1,RAG).inflate(.04);
        Cube eye=head.c(0.3,27.6,-2.92,2,1,1,EYE);head.c(-1.8,27.6,-2.7,1,1,1,"glow:1F8A48");
        for(int side=-1;side<=1;side+=2){
            String n=side<0?"right":"left";double x=side*4.2;
            Bone arm=m.bone(n+"_arm","body",x,23,0).rot(5,0,side*-6);arm.c(x-1,15,-1,2,8,2,WRAP).inflate(.035);arm.c(x-1.5,20,-1.5,3,3,3,RAG);
            Bone fore=m.bone(n+"_forearm",n+"_arm",x,15,0).rot(-20,0,0);fore.c(x-1,8,-1,2,7,2,WRAP).inflate(.045);fore.c(x-1.3,12,-1.3,2,2,2,"shadow");
            Bone hand=m.bone(n+"_hand",n+"_forearm",x,8,0);hand.c(x-1,6,-1,2,2,2,"shadow");
            if(side>0)for(int f=0;f<3;f++)hand.c(x-1+f*0.8,3.5,-1.2,1,3,1,"obsidian").inflate(.025).turn(x-0.5+f*0.8,6,-1,-20+f*10,0,0);
            else{m.bone("right_item","right_hand",x,6,-1);socket(m,"right_hand",x,7,0);}
        }
        // shards of shadow, circling
        Bone shards=m.bone("shards","root",0,18,0);
        for(int i=0;i<6;i++){double a=Math.PI*2*i/6,x=Math.cos(a)*7,z=Math.sin(a)*7;shards.c(x-0.5,16+(i%3)*3,z-0.5,1,2+(i%2),1,i%2==0?"crystal:3AFF8A":"obsidian");}
        // Turquoise eye set in a split cowl, with a luminous seam that continues onto the cloak.
        int[] p={0x080C19,0x19243A,0x315166,0x388E86,0x16EDB0|GLOW,0xCAFFE7|GLOW,0x9A7A60};
        front(m,face,p,"10001","01010","03430","00100","10001","01010");
        front(m,eye,p,"54");
        for(int s:new int[]{-1,1}){
            Cube edge=head.c(3.1*s-1,25,-3.8,2,6,2,"enamel:174743").turn(3.1*s,30,-3,0,0,6*s);
            front(m,edge,p,"33","12","03","01","34","10");
            head.c(1.7*s-2,30,-4,4,1,2,"enamel:209881").inflate(s<0?.04:.07).turn(1.7*s,30,-3,0,0,17*s);
            Cube fin=mantle.c(s*4.6-1.5,21,-3,3,5,5,"enamel:254155").inflate(.08).turn(s*4.6,22,0,0,0,s*35);
            front(m,fin,p,"230","023","134","012","101");
            String n=s<0?"right":"left";
            Cube wrap=find(m,n+"_forearm").cubes.get(0);
            m.band(wrap,2,1,0x145D56,false);m.band(wrap,3,1,0x22CF9C,true);
            Cube sleeve=find(m,n+"_arm").cubes.get(0);
            m.band(sleeve,4,1,0x162428,false);m.band(sleeve,6,1,0x22766D,false);
        }
        front(m,mantle.cubes.get(0),p,"2100330012","1321551231","0023443200");
        Cube gem=body.c(-1.5,19.5,-3,3,3,1,"opal:22EBAE").turn(0,21,-2.5,0,0,45);
        front(m,gem,p,"030","454","030");
        motif(m,cloak.cubes.get(0),"south",0,0,p,
            "31.....13","021...120",".132.231.",".2134312.","213050312",".2134312.","..10301..","...141...","....3....");
        motif(m,cloak1.cubes.get(0),"south",0,0,p,"2...33...2","12..11..21",".2..44..2.",".13....31.","...2332...","....33....","....22....");
        for(int i=0;i<8;i++){
            var hem=find(m,"tatter"+i).cubes.get(0);trim(m,hem,hem.size[1]-2,0x177B69,0x183747);
        }
        Bone trinkets=m.bone("trinkets","hips",0,13,-2.5);
        for(int i=0;i<3;i++){
            Cube talisman=trinkets.c(-3+i*2.4,10+(i%2),-3.2,1,3,1,"chain");
            m.band(talisman,2,1,new int[]{0xEF3752,0x7FFFC6,0x8FB2FB}[i],true);
        }
        Bone shards2=m.bone("shards2","root",0,20,0);
        for(int i=0;i<5;i++){
            double a=Math.PI*2*i/5+.35,x=Math.cos(a)*10,z=Math.sin(a)*10;
            Cube shard=shards2.c(x-.5,13+(i%4)*4,z-.5,1,4,1,"enamel:216677").turn(x,15+(i%4)*4,z,20,0,27);
            m.band(shard,0,1,0x3DFEC2,true);
        }
        Bone eyes=m.bone("eyes","root",0,22,0);
        for(int i=0;i<3;i++){
            double a=Math.PI*2*i/3+.3;
            Cube orb=eyes.c(Math.cos(a)*8-1.5,21+i*3,Math.sin(a)*8-.5,3,1,1,"void");
            front(m,orb,p,"343");motif(m,orb,"south",0,0,p,"343");
        }
        String[] tat=new String[8];for(int i=0;i<8;i++)tat[i]="tatter"+i;
        Anim idle=m.anim("idle",true,4);
        idle.p("root",0,wave(0.6,90,0,0),0).r("head",wave(3,45,0,6),wave(10,30,0,0),wave(4,60,0,0)).r("body",wave(2,90,0,8),0,0)
            .r("cloak",wave(4,90,0,6),0,0).r("cloak1",wave(6,90,40,6),0,0).r("cloak2",wave(8,90,80,6),0,0).r("hood_peak",wave(5,90,0,-25),0,0)
            .r("right_arm",wave(4,90,0,-10),0,10).r("right_forearm",-35,0,0).r("left_arm",wave(4,90,90,-5),0,-14).r("left_forearm",-25,0,0)
            .r("shards",0,spin(40),0);
        for(int i=0;i<8;i++)idle.r(tat[i],wave(6,90,i*45,0),0,wave(4,70,i*45,0));
        idle.r("shards2",0,spin(-25),0).r("eyes",0,spin(18),0).p("eyes",0,wave(1,60,0,0),0).r("trinkets",wave(8,120,0,0),0,wave(5,90,0,0));
        Anim walk=m.anim("walk",true,1).r("weapon",0,0,37);
        walk.r("shards2",0,spin(-80),0).r("eyes",0,spin(60),0).r("trinkets",wave(20,720,0,10),0,0);
        walk.p("root",0,wave(0.5,720,0,1),0).r("body",16,0,0).r("right_thigh",wave(25,360,0,0),0,0).r("left_thigh",wave(25,360,180,0),0,0)
            .r("right_shin",wave(15,360,90,15),0,0).r("left_shin",wave(15,360,270,15),0,0).r("right_arm",30,0,15).r("right_forearm",-20,0,0)
            .r("left_arm",wave(15,360,0,10),0,-12).r("cloak",30,0,0).r("cloak1",wave(10,720,0,15),0,0).r("cloak2",wave(14,720,60,15),0,0).r("shards",0,spin(120),0);
        for(int i=0;i<8;i++)walk.r(tat[i],wave(14,720,i*45,12),0,wave(6,720,i*45,0));
        m.anim("attack",false,0.4).rk("right_arm",0,-10,0,10).rk("right_arm",0.15,-100,0,-10).rk("right_arm",0.3,-60,0,0).rk("right_arm",0.4,-10,0,10)
            .rk("right_forearm",0,-35,0,0).rk("right_forearm",0.15,10,0,0).rk("right_forearm",0.4,-35,0,0).rk("body",0,8,0,0).rk("body",0.15,24,-15,0).rk("body",0.4,8,0,0);
        m.anim("vanish",true,1).r("weapon",15,0,42).p("root",0,-3,0).s("root",wave(0.08,720,0,0.92),wave(0.12,720,0,0.85),wave(0.08,720,0,0.92))
            .r("body",30,0,0).r("head",20,0,0).r("right_arm",-20,0,40).r("left_arm",-20,0,-40).r("shards",0,spin(720),0)
            .r("cloak",50,0,0).r("cloak1",30,0,0);
        m.anim("summon",true,1).r("right_arm",-150,0,30).r("left_arm",-150,0,-30).r("right_forearm",0,0,0).r("left_forearm",0,0,0)
            .r("head",-20,0,0).r("body",-6,0,0).r("shards",0,spin(360),0).s("shards",1.4,1.4,1.4);
        m.anim("usurp",true,1).r("left_arm",-85,-20,0).r("left_forearm",-10,0,0).r("head",-6,-15,0).r("body",10,15,0)
            .r("right_arm",-20,0,20).r("right_forearm",-40,0,0).r("shards",0,spin(240),0);
        m.anim("dormant",true,4).p("root",0,-5,0).r("right_thigh",-90,10,0).r("left_thigh",-90,-10,0).r("right_shin",100,0,0).r("left_shin",100,0,0)
            .r("body",35,0,0).r("head",25,0,0).r("right_arm",-40,30,0).r("left_arm",-40,-30,0).r("right_forearm",-60,0,0).r("left_forearm",-60,0,0)
            .r("cloak",-5,0,0).r("cloak1",6,0,0).r("cloak2",12,0,0).r("shards",0,spin(15),0).s("shards",0.6,0.6,0.6);
        return m;
    }
    /** Envy's dagger: a wavy kris of black glass, its edge burning green, an eye set in the guard. Drawn at the right hand. */
    static Model envyDagger(){
        Model m=new Model("envy_dagger",32);
        double x=-4.2;Bone b=m.bone("dagger",null,x,7,0).rot(79,0,-23);
        b.c(x-.5,6.5,-2,1,1,5,"leather");b.c(x-1,6,2,2,2,1,"opal:26FFAA").inflate(.03);
        b.c(x-2.5,6.5,-2.5,5,1,1,"enamel:237F74").inflate(.05);b.c(x-1,6,-3.3,2,2,1,"opal:5AEEAF");
        for(int s:new int[]{-1,1})b.c(x+s*2-.5,6.5,-4,1,1,3,"enamel:1E4B59").turn(x+s*2,7,-2,0,-s*24,0);
        Cube blade=b.c(x-1.5,6.5,-11,3,1,8,"obsidian");
        for(String f:List.of("up","down"))motif(m,blade,f,0,0,new int[]{0x102039,0x26FD9F|GLOW,0x318B83,0xC1FFFA|GLOW},
            "112","102","132","102","122","112","102","121");
        b.c(x-1.35,6.5,-14,2,1,4,"enamel:159D8C").inflate(.035).turn(x,7,-10,0,16,0);
        b.c(x-2.1,6.5,-16,1,1,3,"opal:42FA9A").turn(x-1,7,-13,0,17,0);
        return m;
    }

    // ================================================================== 贪婪之主 · 黄金骑王 (the rider)
    /**
     * A crowned rider in heavy gold, sat high on its beast (a model of its own, at "mount"): a great crown, a coin-studded
     * cape, a fat sack of gold in its left hand, its lance (another model) couched in its right.
     */
    static Model greed(){
        Model m=new Model("greed_lord",128);
        String G="gilt",A="enamel:BC761E",D="enamel:15283B",C="damask:147364",J="opal:14FFD4";
        int[] p={0x0A1726,0x185153,0x19816D,0x18FAC5|GLOW,0xFFE38A,0xCF852C,0x743C22,0xFFF3C5};
        m.bone("root",null,0,0,0);m.bone("mount","root",0,0,0);
        Bone hips=m.bone("hips","root",0,24,2);
        hips.c(-4.5,24,-1,9,4,6,D);hips.c(-5,25,-1.5,10,2,7,"coins");
        Bone body=m.bone("body","hips",0,27,2);
        body.c(-5,27,-1,10,10,6,D).inflate(-.04);
        Cube breast=body.c(-4.5,28,-2,9,9,2,A).inflate(.04);
        front(m,breast,p,"441101144","554101455","005414500","410555014","254030452","025434520","101545101","440151044","554444455");
        body.c(-1.5,30.5,-2.45,3,3,1,J).turn(0,32,-2,0,0,45);
        body.c(-5.5,27,-1.5,11,1,7,"coins").inflate(.065);body.c(-4,36,-1.7,8,2,7,G);
        String parent="body";
        for(int i=0;i<3;i++){
            String id=i==0?"cape":"cape"+i;int y=37-i*8,w=12+i;
            Bone cape=m.bone(id,parent,0,y,5);parent=id;
            Cube c=cape.c(-w/2.,y-8,5,w,8,1,C).inflate(i==1?.07:.03);
            for(int x:new int[]{0,w-1})m.deco(c,"south",x,0,1,8,0xFFBD4D,false);
            if(i==0)motif(m,c,"south",1,0,p,"45..44..54",".45566554.","..450054..","..403304..","..450054..",".46544564.","45..44..54","....55....");
            if(i==2)trim(m,c,6,0x592B15,0xFFBC46);
        }
        Bone head=m.bone("head","body",0,37,1);
        Cube face=head.c(-3.5,38,-2,7,7,6,D).inflate(-.035);
        front(m,face,p,"4554554","6445446","0005000","3304033","1514151","1014101","0505050");
        head.c(-1,38,-2.4,2,6,1,G);
        Bone crown=m.bone("crown","head",0,44,1.5);
        Cube crest=crown.c(-4,43.6,-2.5,8,2,8,G);
        front(m,crest,p,"45544554","02133120");
        crown.c(-3.5,45,-2,7,3,7,C);
        for(int i=0;i<6;i++){
            double a=i*Math.PI/3,x=Math.sin(a)*3.6,z=1.5-Math.cos(a)*3.6;
            Cube spire=crown.c(x-1,45,z-.5,2,i%3==0?6:4,1,G).inflate(.05).turn(x,45,z,0,-60*i,0);
            m.band(spire,0,1,0x32FEC8,true);
        }
        crown.c(-1.5,44.5,-3,3,3,1,J).turn(0,46,-2.5,0,0,45);
        for(int s:new int[]{-1,1}){
            String n=s<0?"right":"left";double x=s*4;
            Bone thigh=m.bone(n+"_thigh","hips",x,24,1).rot(-62,0,-s*48);
            thigh.c(x-2,17,-1,4,7,4,D);thigh.c(x-2.5,19,-1.5,5,4,5,A);
            Bone shin=m.bone(n+"_shin",n+"_thigh",x,17,1).rot(78,0,0);
            Cube boot=shin.c(x-1.5,10,-.5,3,7,3,D);trim(m,boot,3,0x93521B,0xE5AA4E);
            shin.c(x-2,15,-1.4,4,3,4,G).inflate(.035);shin.c(x-1.5,10,-2.5,3,2,3,A).inflate(.05);
            head.c(s*3.5-.5,38,-1.5,1,6,5,A).turn(s*3.5,43,0,-8,0,-s*8);
            x=s*6.5;
            Bone pa=m.bone(n+"_pauldron","body",x,36,1);
            Cube plate=pa.c(x-3,33.4,-2.5,6,5,7,G).turn(x,36,1,0,0,s*18);
            front(m,plate,p,"544445","460064","403304","460064","544445");
            pa.c(x-2.5,31.5,-2,5,3,6,D).turn(x,33,1,0,0,s*27);
            pa.c(x+s*1.5-1,37,-1,2,4,3,G).turn(x+s*1.5,37,0,0,0,s*28);
            Bone arm=m.bone(n+"_arm","body",x,35,1);arm.c(x-1.5,28,-.5,3,7,3,D);
            Bone fore=m.bone(n+"_forearm",n+"_arm",x,28,1);
            Cube bracer=fore.c(x-2,22,-1,4,6,4,A);trim(m,bracer,1,0x104848,0xEBA03A);
            fore.c(x-1.5,20,-.5,3,2,3,D);
            if(s<0)socket(m,n+"_forearm",x,20,1);
            else{
                Bone sack=m.bone("sack","left_forearm",x,20,1);
                Cube bag=sack.c(x-3,13,-2,6,6,6,"leather").inflate(.06);front(m,bag,p,"114411","465564","650056","650056","465564","..44..");
                sack.c(x-2,18,-1,4,2,4,C);sack.c(x-2.5,18.5,-1.5,5,1,5,"coins");
                Bone spill=m.bone("spill","sack",x,13,1);
                for(int i=0;i<4;i++)spill.c(x-1+(i%2),11.5-i*1.6,.5,1,1,1,G);
            }
        }

        Anim idle=m.anim("idle",true,3);
        // Pose the couched lance in the channels, avoiding an additive second rotation during a charge.
        idle.r("right_arm",-42,0,23).r("right_forearm",-57,0,0).r("left_arm",-22,0,-24).r("left_forearm",-23,0,0);
        idle.p("hips",0,wave(0.4,120,0,0),0).r("head",wave(2,60,0,-3),wave(6,40,0,0),0).r("crown",0,0,wave(1.5,60,0,0))
            .r("cape",wave(3,120,0,5),0,0).r("cape1",wave(4,120,40,4),0,0).r("cape2",wave(5,120,80,4),0,0).r("sack",wave(6,120,0,0),0,wave(4,90,0,0));
        m.anim("walk",true,1).r("right_arm",-46,0,21).r("right_forearm",-50,0,0).r("left_arm",-28,0,-21).r("left_forearm",-20,0,0).p("hips",0,wave(1,720,0,0),0).r("body",wave(3,720,0,4),0,0).r("head",wave(3,720,90,0),0,0)
            .r("cape",wave(6,720,0,16),0,0).r("cape1",wave(8,720,40,12),0,0).r("cape2",wave(10,720,80,10),0,0).r("sack",wave(15,720,0,0),0,0);
        m.anim("attack",false,0.5).rk("right_arm",0,-50,0,10).rk("right_arm",0.2,-80,0,0).rk("right_arm",0.35,-95,0,0).rk("right_arm",0.5,-50,0,10)
            .rk("right_forearm",0,-40,0,0).rk("right_forearm",0.2,-60,0,0).rk("right_forearm",0.35,0,0,0).rk("right_forearm",0.5,-40,0,0)
            .rk("body",0,0,0,0).rk("body",0.35,14,-10,0).rk("body",0.5,0,0,0);
        m.anim("charge",true,0.6).r("body",18,-8,0).r("head",-12,8,0).r("right_arm",-80,8,10).r("right_forearm",-5,0,0)
            .r("left_arm",-40,0,-20).r("cape",50,0,0).r("cape1",wave(10,1200,0,25),0,0).r("cape2",wave(14,1200,60,25),0,0).p("hips",0,wave(1.6,1200,0,0),0);
        m.anim("rain",true,1).r("left_arm",-170,0,-15).r("left_forearm",-5,0,0).r("sack",wave(25,720,0,180),0,wave(10,720,90,0)).p("spill",0,wave(3,720,0,-2),0)
            .r("right_arm",-120,0,25).r("right_forearm",-20,0,0).r("head",-25,0,0).r("body",-6,0,0);
        m.anim("dormant",true,4).r("weapon",-60,0,38).p("hips",0,-1,0).r("body",28,0,0).r("head",30,0,0).r("right_arm",-10,0,15).r("left_arm",-10,0,-15)
            .r("right_forearm",-20,0,0).r("left_forearm",-20,0,0).r("cape",8,0,0).r("crown",wave(2,30,0,6),0,0);
        return m;
    }
    /** Greed's lance: a great golden lance, its vamplate a broad diamond, a jade point. Couched in the right hand. */
    static Model greedLance(){
        Model m=new Model("greed_lance",64);
        double x=-6.5,y=21,z=1;
        Bone b=m.bone("lance",null,x,y,z).rot(90,0,0);
        b.c(x-1,y-1,z+4,2,2,4,"gilt");b.c(x-1,y-1,z-1,2,2,5,"leather").inflate(-.035);
        Cube guard=b.c(x-3.5,y-3.5,z-3,7,7,2,"gilt").turn(x,y,z-2,0,0,45);
        front(m,guard,new int[]{0x392115,0x0B604E,0xDFA331,0xFFE39F,0x14EEC5|GLOW},
            "3024203","0312130","2111112","4211124","2111112","0312130","3024203");
        for(int i=0;i<4;i++){
            int d=6-i;
            b.c(x-d*.5,y-d*.5,z-6-i*3,d,d,4,i%2==0?"enamel:116255":"gilt").inflate(.05).turn(x,y,z-3-i*3,0,0,45);
        }
        b.c(x-1,y-1,z-26,2,2,11,"gilt");
        for(int s:new int[]{-1,1})b.c(x+s*1.5-.5,y-.5,z-23,1,1,6,"opal:15FFC1").turn(x+s*1.5,y,z-23,0,s*28,0);
        b.c(x-1.5,y-1.5,z-29,3,3,4,"opal:12DFB5").turn(x,y,z-26,0,0,45);
        b.c(x-.5,y-.5,z-34,1,1,6,"opal:FFDE7C");
        return m;
    }
    /**
     * Greed's mount: a heavy golden beast, lion-maned and boar-tusked, its barding studded with coins and gems, a saddle
     * under its rider. Drawn at the rider's "mount" bone; its legs and head are moved by the game as it walks or charges.
     */
    static Model greedMount(){
        Model m=new Model("greed_mount",128);
        // A heavy leonine war beast. The dark coat separates the gold barding from the rider.
        String hide="fur:51352C",mane="hair:972F1B",G="gilt",D="enamel:2F2030",J="opal:18FFC3",C="damask:0B715B";
        int[] p={0x130F1D,0x603222,0xD98929,0xFFF09E,0x1CFFD1|GLOW,0x155043,0x239979,0xC84320};
        Bone body=m.bone("mount_body",null,0,18,2);
        body.c(-6,13,-9,12,11,22,hide);
        Cube cloth=body.c(-6.5,14,-6,13,10,16,C).inflate(.035);
        for(String face:List.of("east","west"))motif(m,cloth,face,0,0,p,
            "2333333333333332","3002255555522003","3520325555230253","2512032552302152",
            "2.523013310325.2","2..5230440325..2","2...52300325...2","26...523325...62","3232322332232323","0122011221102210");
        Cube saddle=body.c(-5,23.3,-3.5,10,2,9,"leather").inflate(.065);
        m.band(saddle,0,1,0x73212A,false);
        body.c(-5.5,24,4,11,3,2,G).inflate(.045);body.c(-4,24,-4,8,2,2,D);
        Cube chest=body.c(-6.5,14,-10.2,13,9,3,D);
        front(m,chest,p,"3322200022233","1032222222301","5103311133015","5510233320155","6621044401266","0523104013250","0052310132500","...5233325...","....01210....");
        for(int s:new int[]{-1,1}){
            body.c(6*s-1,12,-8,2,10,5,G).turn(6*s,18,-7,-12,0,s*6);
            body.c(6.3*s-1,17,7,2,7,6,"enamel:B47C21").inflate(.07);
            body.c(6.7*s-.5,14,-1.5,1,10,1,"leather").inflate(.07);
            body.c(6.7*s-1,13,-3,2,1,4,G).inflate(.045);
            for(int i=0;i<3;i++)body.c(6.25*s-.5,12,-3+i*5,1,3,2,G);
        }
        Bone neck=m.bone("mount_neck","mount_body",0,21,-8).rot(-5,0,0);
        neck.c(-4,18,-15,8,9,9,hide);
        for(int i=0;i<3;i++){
            int w=15-i*2;
            neck.c(-w*.5,16.5+i*3,-14.5+i*.6,w,5,8,i==1?G:mane).inflate(.075).turn(0,21,-10,16,0,0);
        }
        for(int s:new int[]{-1,1})for(int i=0;i<3;i++){
            double x=s*(4.5+i*.8);
            neck.c(x-1.5,16+i*3,-14,3,8,4,i==1?"hair:E17725":mane).turn(x,23,-12,25,0,-s*27);
        }
        Bone head=m.bone("mount_head","mount_neck",0,24,-14);
        Cube skull=head.c(-4.5,19,-22,9,9,9,hide);
        front(m,skull,p,"222232222","052333250","202232202","440232044","011232110","070111070","110000011","101111101","...000...");
        head.c(-3,19,-25,6,4,4,"fur:AF7439").inflate(.04);
        Cube nose=head.c(-2.5,21,-25.6,5,2,1,D);front(m,nose,p,"11011","00000");
        head.c(-1.5,23,-22.6,3,6,8,G).inflate(.045);
        head.c(-1,25,-23,2,2,1,J).turn(0,26,-22.5,0,0,45);
        for(int s:new int[]{-1,1}){
            head.c(s*3-2,25,-22.6,4,2,4,G).turn(s*3,26,-21,0,0,s*18);
            head.c(s*3-1,23.7,-22.4,2,1,1,J).turn(s*3,24,-22,0,0,s*15);
            head.c(s*3.5-1,18,-24,2,6,2,"bone").turn(s*3.5,19,-23,37,0,s*15);
            head.c(s*4-1,26,-18,2,5,2,G).turn(s*4,26,-17,-27,0,s*25);
            head.c(s*4-.5,31,-17.5,1,2,1,J).turn(s*4,26,-17,-27,0,s*25);
            head.c(s*4.5-1,20,-21,2,5,5,mane);
        }
        Bone jaw=m.bone("mount_jaw","mount_head",0,20,-17);
        jaw.c(-3,17,-24,6,2,6,hide);jaw.c(-2.5,18.6,-23.7,5,1,4,"flesh");
        for(boolean front:new boolean[]{true,false})for(int s:new int[]{-1,1}){
            String id="mount_"+(front?"front_":"back_")+(s<0?"right":"left");
            double x=4.3*s,z=front?-5.8:8.5;
            Bone up=m.bone(id,"mount_body",x,15,z);up.c(x-2.5,8,z-2.5,5,9,5,hide);
            Cube cuff=up.c(x-3,10,z-3,6,5,6,D).inflate(.035);front(m,cuff,p,"322223","210012","204402","310013","123321");
            Bone low=m.bone(id+"_low",id,x,8,z);
            Cube shin=low.c(x-2,2,z-2,4,7,4,"enamel:AD6418");
            trim(m,shin,3,0x442A26,0xFFCD54);
            Cube paw=low.c(x-2.5,0,z-3.7,5,3,6,D);front(m,paw,p,"11111","20202","30303");
        }
        Bone tail=m.bone("mount_tail","mount_body",0,21,12).rot(30,0,0);
        tail.c(-1,20,12,2,2,8,hide);tail.c(-1.5,19.5,18,3,3,3,G);
        tail.c(-2,18.6,21,4,4,6,mane).turn(0,21,21,-55,0,0);
        return m;
    }

    // The butterfly markings are painted on both sides of a cutout. Flip the UV pattern on the far side.
    static final String[] FOREWING={
        "..............0000","...........0006450",".........001466210",".......00126632210",
        ".....001263332210.","....012633222110..","...0123322100000..","..01232210454410..",
        ".012221034553210..","012211034553210...","01111023443210....","0110122332100.....",
        "01012332100.......","001221100.........","011000............","000..............."};
    static final String[] HINDWING={
        "0000000000....","012333221100..","0122223332210.","00110001233210",
        ".0104550122210","..01454301110.","..0124432010..","...01233210...","....0112310...",
        ".....001210...",".......010....","........0....."};
    static int butterfly(boolean top,boolean left,String face,int x,int y,int w){
        if(!face.equals("north")&&!face.equals("south"))return -1;
        String line=(top?FOREWING:HINDWING)[y];
        char pixel=line.charAt(left==face.equals("north")?x:w-1-x);
        return switch(pixel){
            case '0'->0x291137;case '1'->0x5B235D;case '2'->top?0xAF276F:0x7528B6;
            case '3'->top?0xFA579C:0xB865F4;case '4'->0xFE95CE|GLOW;
            case '5'->0xFFF6D8|GLOW;case '6'->0xFFB46E;default->-1;
        };
    }
    // ================================================================== 色欲之主 · 魅影魔女
    /**
     * A floating enchantress on two pairs of butterfly wings: a gown of three falling tiers, long rose-gold hair, a heart
     * tiara, gloved arms; her rose sceptre is a model of its own.
     */
    static Model lust(){
        Model m=new Model("lust_lord",128);
        String A="damask:852256",B="damask:391345",H="hair:D65285",J="opal:FFA4CE",G="gilt";
        int[] p={0x230E30,0x63204F,0xB83371,0xFF63A1,0xFFD68B,0xFF91CD|GLOW,0xFFF4D4|GLOW,0xF4A392};
        m.bone("root",null,0,0,0);
        Bone hips=m.bone("hips","root",0,17,0);hips.c(-3,16,-2,6,3,4,B).inflate(.035);hips.c(-3.5,17,-2.5,7,1,5,G);
        // Slit mantle, velvet underskirt and raised, flaring panels.
        String parent="hips";
        for(int i=0;i<3;i++){
            String id=i==0?"skirt":"skirt"+i;int y=16-i*5,w=6+i*2,d=4+i*2;
            Bone b=m.bone(id,parent,0,y,0);parent=id;
            Cube gown=b.c(-w*.5,y-5,-d*.5,w,5,d,B);
            for(int s:new int[]{-1,1}){
                double x=s*(w*.5-1);
                Cube panel=b.c(x-1.5,y-6,-d*.5-.7,3,6,d+1,A).turn(x,y,0,0,0,-s*16);
                front(m,panel,p,"232","131","252","232","141","404");
            }
            if(i==0)front(m,gown,p,"044440","012210","..55..","..33..","..44..");
            if(i==1)front(m,gown,p,"...22...","..2552..","..1661..","..2332..","...44...");
            if(i==2){
                front(m,gown,p,"..3.44.3..","..134431..",".12155121.",".41422414.","4020440204");
                for(int x:new int[]{-3,0,3})b.c(x-.5,0,-4,1,2,1,J).inflate(.045).turn(x,1,-3.5,0,0,45);
            }
        }
        Bone body=m.bone("body","hips",0,19,0);
        Cube bodice=body.c(-3,19,-2,6,7,4,A).inflate(.055);
        front(m,bodice,p,"432234","145541","214412","021120","144441","020020","414414");
        body.c(-1,22.8,-2.4,2,2,1,J).turn(0,24,-2,0,0,45);
        body.c(-3.5,25,-2.2,7,1,4,B).inflate(.035);
        Bone head=m.bone("head","body",0,26,0);
        head.c(-1,26,-1,2,1,2,"skin");
        Cube face=head.c(-3,27,-3,6,6,6,"skin:FFD9BB").inflate(-.03);
        front(m,face,p,"122221","2....2","00..00","65..56","7....7","..22..");
        head.c(-3.5,32,-3.5,7,2,7,H);head.c(-3.5,27,1.5,7,6,2,H).inflate(.035);
        for(int s:new int[]{-1,1}){
            head.c(3*s-.5,26,-3.3,1,7,5,H).turn(s*3,32,0,0,0,-s*6);
            head.c(1.5*s-1.5,31.5,-3.6,3,2,1,H).inflate(s<0?.035:0).turn(s*1.5,32.5,-3,0,0,12*s);
        }
        Bone tiara=m.bone("tiara","head",0,33,0);
        tiara.c(-4,33,-3.7,8,1,6,"enamel:411440").inflate(.04);
        tiara.c(-1,32.7,-4,2,2,1,"opal:FF428D").turn(0,33.7,-3.5,0,0,45);
        for(int s:new int[]{-1,1}){
            tiara.c(s*2.5-.5,33,-3.5,1,4,1,G).inflate(.04).turn(s*2.5,33,-3,0,0,s*37);
            tiara.c(s*3.3-1,31,-1,2,3,3,"enamel:A91F61").inflate(.08);
        }
        Bone veil=m.bone("veil","head",0,32,-2.5);
        veil.c(-4,32,-3,8,1,1,"damask:822459").inflate(.08);
        Bone hair=m.bone("hair","head",0,29,2.5);hair.c(-3,21,2.5,6,8,2,H);
        Bone hair1=m.bone("hair1","hair",0,21,2.5);hair1.c(-2.5,14,2.5,5,7,2,H);hair1.c(-1.5,15,3,3,2,2,G);
        Bone hair2=m.bone("hair2","hair1",0,14,2.5);hair2.c(-1.5,9,2.5,3,5,2,H);
        for(int s:new int[]{-1,1}){
            String n=s<0?"right":"left";double x=s*3.4;
            Bone arm=m.bone(n+"_arm","body",x,25,0).rot(0,0,-s*9);
            arm.c(x-1,19,-1,2,6,2,B);arm.c(x-1.5,23,-1.5,3,3,3,A);
            Bone fore=m.bone(n+"_forearm",n+"_arm",x,19,0);
            Cube glove=fore.c(x-1,12,-1,2,7,2,B).inflate(.04);trim(m,glove,3,0xB94D67,0xFFE3AB);
            if(s<0)socket(m,n+"_forearm",x,13,0);
            Bone sleeve=m.bone(n+"_sleeve",n+"_arm",x,19,0).rot(0,0,-s*12);
            Cube cuff=sleeve.c(x-1.5,11,0,3,9,3,A);front(m,cuff,p,"222","141","020","131","252","131","040","212","404");
            Bone up=m.bone(n+"_wing","body",s,24,1.5);
            up.c(s<0?-19:1,22,2,18,16,1,s<0?"butterfly:2":"butterfly:3");
            Bone low=m.bone(n+"_wing_low","body",s,21,1.5);
            low.c(s<0?-15:1,10,2.2,14,12,1,s<0?"butterfly:0":"butterfly:1");
            up.c(s*1.8-.5,23,1.4,1,13,1,G).turn(s*1.8,23,2,0,0,s*47);
            low.c(s*3.8-.5,13,1.8,1,8,1,"enamel:A73484").turn(s*3.8,21,2,0,0,-s*29);
        }
        Bone petals=m.bone("petals","root",0,18,0);
        for(int i=0;i<8;i++){
            double a=Math.PI*2*i/8,x=Math.cos(a)*11,z=Math.sin(a)*11,y=9+i*3;
            petals.c(x-.5,y,z-.5,1,1,1,i%2==0?J:A).turn(x,y+.5,z,0,0,45);
        }

        Anim idle=m.anim("idle",true,3);
        idle.p("root",0,wave(1.2,120,0,3),0).r("right_wing",0,wave(18,240,0,-25),0).r("left_wing",0,wave(18,240,0,25),0)
            .r("right_wing_low",0,wave(14,240,30,-20),0).r("left_wing_low",0,wave(14,240,30,20),0)
            .r("skirt",wave(3,120,0,0),0,0).r("skirt1",wave(4,120,40,0),0,0).r("skirt2",wave(5,120,80,0),0,0)
            .r("hair",wave(4,120,0,6),0,0).r("hair1",wave(6,120,40,4),0,0).r("hair2",wave(8,120,80,4),0,0).r("head",wave(3,60,0,0),wave(8,40,0,0),wave(4,60,0,0))
            .r("right_arm",wave(4,120,0,-26),0,32).r("right_forearm",-83,0,0).r("weapon",-69,57,0).r("left_arm",wave(4,120,90,-10),0,-14).r("left_forearm",-50,0,0)
            .r("petals",0,spin(30),0).p("petals",0,wave(1.5,60,0,0),0).r("veil",wave(4,120,0,10),0,0).r("right_sleeve",wave(6,120,0,10),0,0).r("left_sleeve",wave(6,120,90,10),0,0);
        m.anim("walk",true,1).r("petals",0,spin(90),0).r("veil",30,0,0).p("root",0,wave(0.8,720,0,3),0).r("body",12,0,0).r("right_wing",0,wave(30,720,0,-25),0).r("left_wing",0,wave(30,720,0,25),0)
            .r("right_wing_low",0,wave(24,720,30,-20),0).r("left_wing_low",0,wave(24,720,30,20),0).r("skirt",20,0,0).r("skirt1",wave(6,720,0,12),0,0).r("skirt2",wave(8,720,60,12),0,0)
            .r("hair",30,0,0).r("hair1",wave(8,720,0,18),0,0).r("hair2",wave(10,720,60,15),0,0).r("right_arm",-28,0,32).r("right_forearm",-82,0,0).r("weapon",-66,56,0).r("left_arm",20,0,-15);
        m.anim("attack",false,0.5).rk("right_arm",0,-26,0,32).rk("right_arm",0.2,-150,0,-20).rk("right_arm",0.4,-63,0,30).rk("right_arm",0.5,-26,0,32)
            .rk("weapon",0,-69,57,0).rk("weapon",.2,0,0,0).rk("weapon",.4,-10,0,0).rk("weapon",.5,-69,57,0)
            .rk("right_forearm",0,-83,0,0).rk("right_forearm",.2,-10,0,0).rk("right_forearm",.4,-27,0,0).rk("right_forearm",.5,-83,0,0)
            .rk("body",0,0,0,0).rk("body",0.2,-8,-15,0).rk("body",0.4,10,20,0).rk("body",0.5,0,0,0);
        m.anim("charm",true,1).r("right_arm",-26,0,32).r("right_forearm",-83,0,0).r("weapon",-69,57,0).rk("left_arm",0,-100,30,0).rk("left_arm",0.4,-120,40,0).rk("left_arm",0.7,-80,-10,-20).rk("left_arm",1,-100,30,0)
            .r("left_forearm",-90,0,0).r("head",-10,-10,0).r("body",-6,0,0).r("right_wing",0,-55,0).r("left_wing",0,55,0);
        m.anim("cast",true,1).r("weapon",0,0,0).r("right_arm",-165,0,10).r("right_forearm",0,0,0).r("left_arm",-60,0,-50).r("left_forearm",-20,0,0)
            .r("head",-20,0,0).r("right_wing",0,wave(10,720,0,-60),0).r("left_wing",0,wave(10,720,0,60),0).r("right_wing_low",0,-50,0).r("left_wing_low",0,50,0)
            .p("root",0,wave(0.6,720,0,5),0);
        m.anim("mirage",true,1).r("root",0,spin(720),0).p("root",0,4,0).r("right_arm",-90,0,60).r("left_arm",-90,0,-60)
            .r("skirt1",-20,0,0).r("skirt2",-30,0,0).r("hair",50,0,0);
        m.anim("dormant",true,4).p("root",0,wave(0.5,60,0,0),0).r("right_wing",0,-75,0).r("left_wing",0,75,0).r("right_wing_low",0,-70,0).r("left_wing_low",0,70,0)
            .r("head",25,0,10).r("body",20,0,0).r("right_arm",-60,30,0).r("left_arm",-60,-30,0).r("right_forearm",-60,0,0).r("left_forearm",-60,0,0)
            .r("weapon",-73,35,-9).r("skirt",-10,0,0).r("hair",-10,0,0);
        return m;
    }
    /** Lust's sceptre: a slender rod of rose-gold wound with a ribbon, a heart of crystal crowned with a rose at its head. */
    static Model lustSceptre(){
        Model m=new Model("lust_sceptre",16);
        double x=-3.4,y=13;Bone b=m.bone("sceptre",null,x,y,0).rot(180,0,0);
        b.c(x-1,y-7,-1,2,2,2,"opal:FF80BF").inflate(.045).turn(x,y-6,0,0,0,45);
        Cube staff=b.c(x-.5,y-5,-.5,1,17,1,"gilt");
        for(int i=0;i<4;i++)m.band(staff,1+i*4,1,0xAE224F,false);
        b.c(x-1.5,y+10,-1,3,2,2,"enamel:632461").inflate(.06);
        for(int s:new int[]{-1,1}){
            b.c(x+s-1,y+11,-1,2,5,2,"gilt").turn(x+s,y+11,0,0,0,s*38);
            b.c(x+s*3.7-.5,y+14,-.5,1,5,1,"gilt").turn(x+s*3.7,y+14,0,0,0,-s*22);
            b.c(x+s*4.3-.5,y+14,-.5,1,4,1,"opal:FF609D").inflate(.05).turn(x+s*4.3,y+14,0,0,0,s*29);
        }
        b.c(x-1.5,y+14,-1.5,3,3,3,"opal:FF348A").turn(x,y+15.5,0,0,0,45);
        b.c(x-.5,y+18,-.5,1,2,1,"opal:FFDF9E");
        return m;
    }

    // ================================================================== 暴食之主 · 噬魂枪王
    /**
     * A tall soul hunter. The segmented cuirass hides a second mouth. Two hinges expose its inner fire in Gorge.
     * The tongue channel moves the lower soul crystal.
     */
    static Model gluttony(){
        Model m=new Model("gluttony_lord",128);
        String A="enamel:702138",D="enamel:312133",G="enamel:C48542",B="bone",S="opal:A9FF53";
        int[] p={0x100F1C,0x392335,0x892644,0xE96047,0xFFCD83,0xBCFF52|GLOW,0xF4FFAD|GLOW,0xF7DEC4};
        m.bone("root",null,0,0,0);
        Bone hips=m.bone("hips","root",0,17,0);
        hips.c(-5,16,-3,10,4,6,D);
        Cube belt=hips.c(-5.5,16,-3.5,11,2,7,G).inflate(.045);
        front(m,belt,p,"01041314010","24103530142");
        Cube tabard=hips.c(-2.5,6,-3.6,5,10,1,"damask:8F1332").turn(0,16,-3.5,-8,0,0);
        front(m,tabard,p,"43234","12121",".030.",".141.","..2..","..4..",".131.",".404.","2.3.2","01410");
        Cube back=hips.c(-5,4,3,10,13,1,"damask:601B33").turn(0,17,3,32,0,0);
        motif(m,back,"south",0,1,p,"2..1331..2",".2.1221.2.",".12133121.","..124421..","...1221...","....33....",
            "..212212..",".21133112.","1212..2121","2132112312","1100330011","0022002200");
        for(int s:new int[]{-1,1}){
            String n=s<0?"right":"left";double x=s*3.45;
            Bone thigh=m.bone(n+"_thigh","hips",x,17,0).rot(-6,0,-s*6);
            thigh.c(x-2,9,-2,4,9,4,D);
            Cube guard=thigh.c(x+s*1.3-2.5,11,-3,5,6,6,A).turn(x,17,0,0,0,-s*10);
            front(m,guard,p,"12221","21112","32023","43234","14341","01410");
            Bone shin=m.bone(n+"_shin",n+"_thigh",x,9,0).rot(10,0,0);
            Cube greave=shin.c(x-2,2,-2,4,8,4,D).inflate(.035);
            front(m,greave,p,"4334","0220","1331","1221","1331","0110","2442","1001");
            shin.c(x-1.5,7,-3,3,3,2,G).turn(x,8.5,-2,0,0,45);
            shin.c(x-2.5,0,-4.4,5,2,7,A);
        }
        Bone belly=m.bone("belly","hips",0,19,0);
        Cube mail=belly.c(-5,18,-3.5,10,12,7,D).inflate(-.04);
        motif(m,mail,"south",0,0,p,"0110440110","1012332101","2111221112","1211441121","1321331231","0122442210",
            "1311331131","0112442110","3211001123","0232112320","1123443211","2201221022");
        for(int s:new int[]{-1,1}){
            belly.c(s*5-1,19,-3.6,2,11,7,A).turn(s*5,24,0,0,0,s*11);
            for(int i=0;i<3;i++)belly.c(s*(4.6+.4*i)-1.5,19+i*3.1,-4.2,3,2,4,G)
                .turn(s*5,20+i*3,-3,0,0,-s*24);
        }
        Bone inside=m.bone("maw_inside","belly",0,23,-3.6);
        Cube cavity=inside.c(-4,18,-4.15,8,11,1,"void").inflate(.04);
        front(m,cavity,p,"00000000","01055010","10133101","00155100","01566510","03566530","01566510","10133101","01055010","00111100","00000000");
        Bone upper=m.bone("maw_upper","belly",0,29,-4.5);
        Bone lower=m.bone("maw_lower","belly",0,18,-4.5);
        Cube ribs=upper.c(-4.5,24,-5.6,9,5,2,A);
        front(m,ribs,p,"411000114","142101241","013434310","411242114","741141147");
        Cube lowerPlate=lower.c(-4.5,18,-5.6,9,5,2,A);
        front(m,lowerPlate,p,"147414741","211242112","021141120","..21212..","411141114");
        for(int i=0;i<5;i++){
            double x=i*2-4;
            upper.c(x-.5,22.6,-5.95,1,2,1,B).turn(x,24,-5,0,0,x*6);
            if(i<4)lower.c(x+.5,22.55,-5.65,1,2,1,B).turn(x+1,23,-5,0,0,-(x+1)*4);
        }
        Bone fang=m.bone("tongue","maw_lower",0,20,-5.5);
        fang.c(-1,19,-6,2,2,1,S).turn(0,20,-5.5,0,0,45);
        Bone chest=m.bone("chest","belly",0,29,0);
        Cube carapace=chest.c(-7,28,-4,14,7,8,D).inflate(-.04);
        motif(m,carapace,"south",0,0,p,"10222144122201",".012132231210.","3...212212...3","13101244210131","02121355312120","..2121441212..","...12322321...");
        for(int s:new int[]{-1,1}){
            Cube wing=chest.c(s*3.8-3.5,30,-5,7,4,3,A).inflate(s<0?.04:0).turn(s*3.8,32,-4,0,0,22*s);
            front(m,wing,p,"4111114","1344431","2111112","0422240");
            chest.c(s*5.4-1.5,32,-2,3,5,5,D).turn(s*5,32,0,0,0,22*s);
        }
        chest.c(-2,29,-5.5,4,4,1,G).turn(0,31,-5,0,0,45);
        chest.c(-1,30,-6,2,2,1,S).turn(0,31,-5,0,0,45);
        Bone head=m.bone("head","chest",0,35,0);
        head.c(-2,34,-1.5,4,3,4,D);
        Cube helm=head.c(-3.5,35,-3.9,7,8,7,D);
        front(m,helm,p,"1112111","3124213","0203020","0000000","1201021","0141410","2024202","1001001");
        head.c(-.5,38.6,-4.8,1,5,1,G);
        // A low, raked visor and two swept fangs leave the eyes in shadow except for the green slits.
        for(int s:new int[]{-1,1}){
            Cube brow=head.c(s*2-2,40,-4.6,4,2,5,A).inflate(s<0?.035:0).turn(s*2,41,-4,0,0,-s*23);
            front(m,brow,p,"2432","1001");
            head.c(s*1.65-1.5,39.15,-4.3,3,1,1,"glow:ABFF3C").turn(s*1.65,39.5,-4.1,0,0,-s*19);
            head.c(s*3.5-.5,36,-3.5,1,6,5,G).turn(s*3.5,41,0,0,0,-s*9);
            head.c(s*3-1,40,-1.5,2,7,2,B).turn(s*3,40,0,-41,0,s*33);
        }
        Bone plume=m.bone("plume","head",0,43,0);
        plume.c(-1.5,42,-2,3,4,4,A);plume.c(-1,45,-1,2,3,7,"damask:B62338").turn(0,46,0,-8,0,0);
        plume.c(-1,38,4.5,2,8,2,"damask:AD1235").inflate(.04).turn(0,46,5,30,0,0);
        // A split red pennant streams from the free shoulder. Each segment swings at its seam.
        Bone scarf=m.bone("scarf","chest",0,35,4).rot(29,7,-46);
        chest.c(-4,34.5,-3.3,8,2,8,"damask:D91432");
        Cube band=scarf.c(-3,23,4,6,13,1,"damask:B8092C");
        motif(m,band,"south",0,0,p,"220022","212212","..33..","..44..",".3113.","..33..","......","13..31","13..31","13..31","13..31","13..31","13..31");
        Bone ends=m.bone("scarf_tips","scarf",0,23,4.5).rot(4,0,-8);
        for(int s:new int[]{-1,1}){
            int len=s>0?11:15;
            Cube tip=ends.c(1.5*s-1.5,23-len,4,3,len,1,"damask:C61530").turn(s*1.5,23,4.5,0,0,-s*5);
            for(String face:List.of("north","south"))motif(m,tip,face,0,len-5,p,"231","141","232","121","010");
        }
        for(int s:new int[]{-1,1}){
            String n=s<0?"right":"left";double x=s*8;
            Bone pa=m.bone(n+"_pauldron","chest",x,34,0);
            Cube plate=pa.c(x-3.5,31,-4,7,5,8,A).turn(x,34,0,0,0,s*18);
            front(m,plate,p,"4344434","2011102","0105010","7211127","1717171");
            pa.c(x-3,29.6,-3.4,6,3,7,D).turn(x,31,0,0,0,s*23);
            for(int i=0;i<2;i++)pa.c(x+s*(i+1)-1,34.5,-2+i*3,2,5+i,2,B).turn(x+s,35,0,-15,0,s*(33+i*15));
            Bone arm=m.bone(n+"_arm","chest",x,32,0);
            arm.c(x-2,23,-2,4,10,4,D).inflate(.04);
            Bone fore=m.bone(n+"_forearm",n+"_arm",x,23,0);
            Cube cuff=fore.c(x-2.5,15,-2.5,5,8,5,A);
            front(m,cuff,p,"41414","24242","11011","20502","21512","10101","24442","01010");
            fore.c(x-2,12,-2,4,4,4,D);
            if(s<0)socket(m,n+"_forearm",x,13,0);
        }
        Bone skulls=m.bone("skulls","hips",0,17,-3);
        for(int s:new int[]{-1,1}){
            skulls.c(s*5-.5,14,-3.5,1,3,1,"chain");
            Cube mask=skulls.c(s*5-1.5,12,-4.2,3,3,2,B);front(m,mask,p,"747","050",".0.");
        }
        Bone souls=m.bone("souls","root",0,26,0);
        for(int i=0;i<3;i++){
            double a=Math.PI*2*i/3,x=Math.cos(a)*15,z=Math.sin(a)*12;
            Cube coal=souls.c(x-.5,17+i*6,z-.5,1,2,1,S).turn(x,18+i*6,z,0,0,25);
            m.band(coal,0,1,0xFFFFA1,true);
        }

        Anim idle=m.anim("idle",true,3);
        idle.r("scarf",wave(4,120,0,-4),0,wave(4,120,70,0)).r("scarf_tips",wave(6,120,45,-9),0,wave(5,120,115,12));
        idle.r("maw_upper",wave(3,120,0,-3),0,0).r("maw_lower",wave(4,120,0,4),0,0).r("tongue",wave(3,180,0,0),wave(8,120,0,0),0)
            .s("belly",wave(0.025,120,0,1),wave(0.02,120,0,1),wave(0.025,120,0,1)).r("head",wave(3,60,0,0),wave(6,40,0,0),0)
            .r("right_arm",wave(3,120,0,-48),0,24).r("right_forearm",-67,0,0).r("weapon",-44,0,45).r("left_arm",wave(3,120,90,-10),0,-12).r("left_forearm",-35,0,0).r("plume",wave(6,120,0,-20),0,0)
            .r("souls",0,spin(35),0).p("souls",0,wave(1.5,60,0,0),0).r("skulls",wave(5,120,0,0),0,0);
        m.anim("walk",true,1.2).r("scarf",wave(7,300,0,5),0,wave(4,300,0,4)).r("scarf_tips",wave(6,300,80,-6),0,0)
            .r("right_arm",-46,0,24).r("right_forearm",-63,0,0).r("weapon",-36,0,44).r("root",0,0,wave(5,300,0,0)).p("root",0,wave(0.8,600,0,0),0)
            .r("right_thigh",wave(25,300,0,0),0,4).r("left_thigh",wave(25,300,180,0),0,-4).r("right_shin",wave(15,300,90,10),0,0).r("left_shin",wave(15,300,270,10),0,0)
            .r("left_arm",wave(15,300,0,-10),0,-12).r("maw_lower",wave(6,600,0,8),0,0).r("plume",wave(10,600,0,-20),0,0);
        m.anim("attack",false,0.6).rk("weapon",0,-44,0,45).rk("weapon",0.22,0,0,0).rk("weapon",0.43,0,0,0).rk("weapon",.6,-44,0,45).rk("right_arm",0,-48,0,24).rk("right_arm",0.25,-60,0,5).rk("right_arm",0.4,-90,0,0).rk("right_arm",0.6,-48,0,24)
            .rk("right_forearm",0,-67,0,0).rk("right_forearm",0.25,-70,0,0).rk("right_forearm",0.4,0,0,0).rk("right_forearm",0.6,-67,0,0)
            .rk("chest",0,0,0,0).rk("chest",0.4,10,-12,0).rk("chest",0.6,0,0,0);
        m.anim("lunge",true,0.8).r("scarf",wave(6,900,0,28),0,15).r("scarf_tips",wave(10,900,70,2),0,0)
            .r("weapon",0,0,0).r("hips",20,0,0).r("chest",10,-10,0).r("head",-15,10,0).r("right_arm",-90,0,0).r("right_forearm",0,0,0)
            .r("left_arm",30,0,-30).r("right_thigh",-40,0,0).r("left_thigh",35,0,0).r("right_shin",30,0,0).r("maw_lower",25,0,0).r("maw_upper",-15,0,0);
        m.anim("gorge",true,1).r("scarf",wave(9,720,0,6),0,-9).r("scarf_tips",wave(12,720,85,10),0,0)
            .r("right_forearm",-32,0,0).r("left_forearm",-18,0,0).r("weapon",-65,74,7)
            .r("maw_upper",wave(6,720,0,-40),0,0).r("maw_lower",wave(8,720,0,55),0,0).r("tongue",wave(20,720,0,30),wave(15,360,0,0),0)
            .r("right_arm",-60,0,60).r("left_arm",-60,0,-60).r("head",-25,0,0).s("belly",wave(0.05,720,0,1.08),wave(0.04,720,0,1.05),wave(0.05,720,0,1.08));
        m.anim("throw",true,1).rk("weapon",0,53,0,0).rk("weapon",0.5,58,0,0).rk("weapon",0.7,-8,0,0).rk("weapon",1,53,0,0).rk("right_arm",0,-170,0,10).rk("right_arm",0.5,-175,0,15).rk("right_arm",0.7,-85,0,0).rk("right_arm",1,-170,0,10)
            .r("right_forearm",-10,0,0).rk("chest",0,-12,20,0).rk("chest",0.7,10,-20,0).rk("chest",1,-12,20,0).r("left_arm",-60,0,-30);
        m.anim("dormant",true,4).r("scarf",-34,0,21).r("scarf_tips",8,0,9).r("weapon",-41,0,32).r("right_forearm",-42,0,0).p("root",0,-6,0).r("right_thigh",-73,0,6).r("left_thigh",-73,0,-6).r("right_shin",67,0,0).r("left_shin",67,0,0)
            .r("head",25,0,0).r("chest",10,0,0).r("right_arm",-50,0,20).r("left_arm",-20,0,-20).r("maw_upper",0,0,0).r("maw_lower",2,0,0)
            .s("belly",wave(0.02,45,0,1),wave(0.015,45,0,1),wave(0.02,45,0,1));
        return m;
    }
    /** Gluttony's lance: long and heavy, a jagged head of soul-iron barbed with bone, a green rune burning down its channel. */
    static Model gluttonyLance(){
        Model m=new Model("gluttony_lance",64);
        double x=-8,y=14,z=0;Bone b=m.bone("lance",null,x,y,z).rot(90,0,0);
        String steel="enamel:362237",brass="enamel:DD8E37",blade="enamel:8D1238";
        Cube shaft=b.c(x-1,y-18,-5,2,36,2,steel).turn(x,y,-4,90,0,0);
        for(int j:new int[]{0,4,14,17,28,33}){
            boolean lit=j==4||j==28;
            m.band(shaft,j,1,lit?0xB2FF58:0xDE9042,lit);
        }
        b.c(x-1.5,y-1.5,13,3,3,3,brass);b.c(x-.5,y-.5,16,1,1,4,"opal:B9FF6A");
        b.c(x-2,y-2,-24,4,4,3,brass).turn(x,y,-22,0,0,45);
        Cube edge=b.c(x-2.5,y-1,-37,5,2,14,blade).inflate(.045);
        for(String f:List.of("up","down"))motif(m,edge,f,0,0,new int[]{0x251122,0xBA2442,0xFFE087,0xA4FF52|GLOW},
            "21112","21012","20302","21012","21312","21312","20302","20302","21312","21312","21012","20302","21312","22122");
        b.c(x-1.5,y-1,-41,3,2,5,"blade");b.c(x-.5,y-.5,-45,1,1,5,"opal:CDFF55");
        for(int s:new int[]{-1,1}){
            b.c(x+s*2-1,y-1,-32,2,2,9,blade).turn(x+s*2,y,-32,0,s*28,0);
            b.c(x+s*5.8-.5,y-.5,-25,1,1,5,"bone").turn(x+s*5.8,y,-25,0,-s*20,0);
        }
        b.c(x-.5,y-1.4,-35,1,3,10,"opal:B4FF4C");
        return m;
    }

    // ================================================================== 懒惰之主 · 沉眠剑王
    /**
     * A sleep-walking knight, slumped: dull blue-grey plate, a helm whose visor droops half shut on two pale slits, a
     * drooping plume like a nightcap's tassel, a blanket of a cloak spotted with stars. Its vast sword is a model of its own.
     */
    static Model sloth(){
        Model m=new Model("sloth_lord",128);
        String A="enamel:697FAD",D="enamel:273658",B="damask:212A62",W="enamel:C5D9FF",J="opal:86E6FF";
        int[] p={0x0F132E,0x233567,0x697AAC,0xBCCAF0,0xE4F9FF,0x99EAFF|GLOW,0xFFF3B0|GLOW,0xC79850};
        m.bone("root",null,0,0,0);
        Bone hips=m.bone("hips","root",0,20,0);
        hips.c(-4.5,18,-2.5,9,5,5,D).inflate(.025);hips.c(-5,19,-3,10,1,6,"leather");
        Bone faulds=m.bone("faulds","hips",0,19,0);
        Cube tab=faulds.c(-3.5,10,-3.1,7,9,1,B);
        front(m,tab,p,"3227223","1715171","...3...","..2.2..","..5.5..",".2.1.2.","..353..",".23232.","..121..");
        for(int s:new int[]{-1,1}){
            String n=s<0?"right":"left";double x=s*2.7;
            Bone thigh=m.bone(n+"_thigh","hips",x,19,0).rot(2,0,-s*5);
            thigh.c(x-1.5,11,-1.5,3,8,3,D);thigh.c(x-2,13,-2.2,4,5,1,A);
            Bone leg=m.bone(n+"_shin",n+"_thigh",x,11,0).rot(2,0,0);
            Cube boot=leg.c(x-2,2,-2,4,9,4,A);
            front(m,boot,p,"2342","0320","1331","1221","1331","1221","0110","3223","2112");
            leg.c(x-2.5,9,-2.5,5,3,5,W);leg.c(x-1,9.5,-3,2,2,1,D).turn(x,10.5,-2.5,0,0,45);
            leg.c(x-2,0,-4,4,2,6,D);leg.c(x-1.5,.15,-5.5,3,2,3,A).turn(x,1,-4,-10,0,0);
            Bone tas=m.bone(n+"_tasset","hips",s*4.5,19,0);
            Cube panel=tas.c(s*4.5-1.5,12,-2.8,3,7,5,D).turn(s*4.5,19,0,0,0,-s*13);
            front(m,panel,p,"323","111","323","101","252","212","343");
        }
        Bone body=m.bone("body","hips",0,22,0);
        body.c(-4.5,21,-2.5,9,12,5,D).inflate(-.04);
        Cube breast=body.c(-5.5,24,-3.4,11,9,2,A);
        front(m,breast,p,"32311111323","23321112332","01233333210","31011011013","23300100332","12321112321","10123332101","..0123210..","....131....");
        body.c(-4.5,32,-3,9,2,6,W);
        body.c(-1.5,27.2,-4.1,3,3,1,J).turn(0,28.7,-3.6,0,0,45);
        String parent="body";
        for(int i=0;i<3;i++){
            int w=14+i,y=33-i*9,h=i==2?13:9;String id=i==0?"cloak":"cloak"+i;
            Bone cape=m.bone(id,parent,0,y,3);parent=id;
            Cube c=cape.c(-w/2.,y-h,3,w,h,1,B);
            for(String face:List.of("north","south")){
                for(int x:new int[]{0,w-1})m.deco(c,face,x,0,1,h,0x7885B2,false);
                for(int j=0;j<5;j++)m.deco(c,face,1+(j*5+i)%(w-2),1+(i+j*3)%(h-3),1,1,j%2==0?0xC6D7FA:0x607AB2,j%3==0);
                if(i==1)motif(m,c,face,3,0,p,"...345...","..34.....",".34...6..",".45..565.",".45...6..",".34......","..345..3.","...3443..","....23...");
                if(i==2)motif(m,c,face,0,h-4,p,"1..2...22...2..1","21252.2552.25212","3323233443323233","1112111221112111");
            }
        }
        Bone head=m.bone("head","body",0,34,-.5);
        head.c(-1.5,33,-1.5,3,3,3,D);
        Cube helm=head.c(-3.5,35,-3.8,7,8,7,D);
        front(m,helm,p,"1234321","3217123","0123210","0002000","5503055","0203020","0104010","..232..");
        for(int s:new int[]{-1,1}){
            head.c(s*2-2,39.6,-4.4,4,2,4,W).inflate(s<0?.04:0).turn(s*2,40.5,-4,0,0,s*11);
            head.c(s*3.5-.5,35.5,-3.6,1,6,5,A).turn(s*3.5,41,0,0,0,-s*8);
            head.c(s*3.6-.5,39,-1.5,1,5,3,W).turn(3.6*s,39,0,-45,0,s*18);
        }
        head.c(-.5,38,-4.6,1,6,2,A);
        head.c(-1,41,-4.9,2,2,1,J).turn(0,42,-4.3,0,0,45);
        Bone plume=m.bone("plume","head",0,43,0);
        plume.c(-1.5,42,-2,3,4,4,A);plume.c(-1,44,-1,2,3,2,J);
        Bone plume1=m.bone("plume1","plume",0,46,0);
        plume1.c(-1.5,45,-1,3,6,2,"hair:849EDD").inflate(.045);
        Bone plume2=m.bone("plume2","plume1",0,50,0);
        plume2.c(-1,49,-1,2,6,2,"hair:DCE6FF");plume2.c(-.5,55,-.5,1,2,1,J).inflate(.04);
        for(int s:new int[]{-1,1}){
            String n=s<0?"right":"left";double x=s*6;
            Bone pa=m.bone(n+"_pauldron","body",x,32,0);
            for(int i=0;i<3;i++){
                int w=7-i;
                Cube plate=pa.c(x+s*(1-i*.3)-w*.5,31-i*1.8,-3.5+i*.35,w,3,7-i,i==0?W:i==1?A:D)
                    .turn(x,32-i*1.8,0,0,0,s*(17+i*8));
                m.band(plate,2,1,0x334466,false);
            }
            pa.c(x-1,31,-4,2,2,1,J).turn(x,32,-3,0,0,45);
            Bone arm=m.bone(n+"_arm","body",x,31,0);
            arm.c(x-1.5,23,-1.5,3,8,3,D);
            Bone fore=m.bone(n+"_forearm",n+"_arm",x,23,0);
            Cube gauntlet=fore.c(x-2,16,-2,4,7,4,A);
            front(m,gauntlet,p,"3443","2332","1551","0220","1331","3003","1221");
            fore.c(x-1.5,12,-1.5,3,4,3,D);
            if(s<0)socket(m,n+"_forearm",x,14,0);
        }
        Bone pillow=m.bone("pillow","body",0,29,4);
        Cube roll=pillow.c(-5,28,4,10,3,3,B);
        for(int x:new int[]{1,8})m.deco(roll,"south",x,0,1,3,0x956D38,false);
        Bone lantern=m.bone("lantern","hips",3.5,18,-2);
        lantern.c(3.5,16,-3.5,1,2,1,"chain");
        Cube lamp=lantern.c(2.5,12,-4.5,3,4,3,D);
        for(String f:List.of("north","east","west","south"))motif(m,lamp,f,0,0,p,"777","161","161","777");
        Bone dreams=m.bone("dreams","head",0,46,0);
        for(int i=0;i<5;i++){double a=Math.PI*2*i/5;dreams.c(Math.cos(a)*6-.5,45+i%3*2,Math.sin(a)*6-.5,1,1,1,J).turn(0,46,0,0,0,15);}
        Anim idle=m.anim("idle",true,5);
        idle.r("head",wave(5,72,0,9),wave(6,36,0,0),wave(5,72,90,0)).r("body",wave(2,72,0,6),0,wave(3,36,0,0)).p("root",0,wave(0.4,72,0,0),0)
            .r("right_arm",wave(2,72,0,-18),0,21).r("right_forearm",-25,0,0).r("weapon",-18,0,33).r("left_arm",wave(5,72,60,-5),0,-4).r("left_forearm",-5,0,0)
            .r("plume",wave(5,72,0,30),0,0).r("plume1",wave(8,72,40,70),0,0).r("plume2",wave(10,72,80,40),0,0)
            .r("cloak",wave(2,72,0,6),0,0).r("cloak1",wave(3,72,40,4),0,0).r("cloak2",wave(4,72,80,4),0,0)
            .r("dreams",0,spin(20),0).p("dreams",0,wave(1,45,0,0),0).r("lantern",wave(8,72,0,0),0,wave(5,72,90,0));
        m.anim("walk",true,2).r("dreams",0,spin(40),0).r("lantern",wave(18,360,0,0),0,0).p("root",0,wave(0.6,360,0,0),0).r("body",18,wave(4,180,0,0),0)
            .r("right_thigh",wave(16,180,0,0),0,0).r("left_thigh",wave(16,180,180,0),0,0).r("right_shin",wave(10,180,90,12),0,0).r("left_shin",wave(10,180,270,12),0,0)
            .r("right_arm",30,0,14).r("right_forearm",8,0,0).r("weapon",16,0,22).r("left_arm",wave(10,180,0,-5),0,-4).r("head",wave(6,360,0,22),0,0)
            .r("cloak",wave(4,360,0,10),0,0).r("cloak1",wave(6,360,40,8),0,0).r("plume1",wave(12,360,0,70),0,0);
        m.anim("attack",false,0.9).rk("weapon",0,-18,0,33).rk("weapon",.34,0,0,0).rk("weapon",.65,-46,0,20).rk("weapon",.9,-18,0,33).rk("right_arm",0,-18,0,21).rk("right_arm",0.4,-160,0,-20).rk("right_arm",0.65,-30,0,30).rk("right_arm",0.9,-18,0,21)
            .rk("right_forearm",0,-25,0,0).rk("right_forearm",0.4,-30,0,0).rk("right_forearm",0.65,0,0,0).rk("right_forearm",0.9,-25,0,0)
            .rk("body",0,14,0,0).rk("body",0.4,0,-15,0).rk("body",0.65,25,20,0).rk("body",0.9,14,0,0);
        m.anim("doze",true,3).r("weapon",-18,0,28).r("head",wave(4,120,0,45),0,15).r("body",wave(3,120,0,25),0,0).r("right_arm",-40,0,10).r("right_forearm",-30,0,0)
            .r("left_arm",-35,0,-20).r("left_forearm",-50,0,0).p("root",0,-1,0).r("plume1",90,0,0).r("plume2",60,0,0);
        m.anim("oath",true,1).r("weapon",0,0,0).r("right_arm",-175,0,-5).r("right_forearm",0,0,0).r("left_arm",-170,0,5).r("left_forearm",0,0,0)
            .r("head",-15,0,0).r("body",-5,0,0).r("plume1",30,0,0).r("cloak",wave(6,720,0,20),0,0).r("cloak1",wave(8,720,40,15),0,0);
        m.anim("sweep",true,1).r("weapon",0,0,0).rk("body",0,10,60,0).rk("body",0.5,10,-70,0).rk("body",1,10,60,0)
            .r("right_arm",-90,0,40).r("right_forearm",0,0,0).r("left_arm",-80,0,-20).r("head",0,0,0).r("cloak",30,0,0);
        m.anim("dormant",true,5).r("weapon",14,0,26).p("root",0,-8,0)
            .r("right_thigh",-12,2,4).r("left_thigh",-92,-8,0).r("right_shin",111,0,0).r("left_shin",88,0,0)
            .r("faulds",-24,0,0).r("left_tasset",-58,0,0).r("cloak",9,0,0).r("cloak1",5,0,0).r("cloak2",10,0,0)
            .r("body",20,0,0).r("head",wave(3,45,0,40),0,20).r("right_arm",-70,0,0).r("right_forearm",-30,0,0).r("left_arm",-20,0,-15)
            .r("plume1",100,0,0).r("plume2",80,0,0);
        return m;
    }
    /** Sloth's vast sword: a blade near as tall as its bearer, pale runes asleep down its fuller, a moon for a pommel, a guard of closed eyes. */
    static Model slothSword(){
        Model m=new Model("sloth_greatsword",64);
        double x=-6,y=14,z=0;Bone b=m.bone("sword",null,x,y,z);
        b.c(x-1.5,y+2,z-1.5,3,3,3,"opal:C4F8FF").inflate(.04).turn(x,y+3.5,z,0,0,45);
        b.c(x-1,y-5,z-1,2,8,2,"enamel:28314D");
        Cube guard=b.c(x-6.5,y-7,z-1.5,13,3,3,"enamel:687BAC");
        int[] p={0x0C182B,0x253965,0x657CB5,0xC8DDFD,0xFFF8EE,0x59DEFF|GLOW,0xA6F7FF|GLOW};
        front(m,guard,p,"3321000001233","0123456543210","..001323100..");
        for(int s:new int[]{-1,1}){
            b.c(x+6*s-1,y-7,z-1,2,5,2,"enamel:AFCAEA").turn(x+6*s,y-6,z,0,0,s*29);
            b.c(x+s*2-1,y-13,z-1,2,6,2,"enamel:394E80").inflate(.05).turn(x+s*2,y-7,z,0,0,-s*14);
        }
        b.c(x-1.5,y-8,-2,3,3,2,"opal:49BEFF").turn(x,y-6.5,z,0,0,45);
        Cube blade=b.c(x-2.5,y-34,z-1,5,27,2,"blade");
        String[] runes={"40104","41514","42524","43234","42524","41614"};
        for(String f:List.of("north","south"))for(int i=0;i<27;i++)
            motif(m,blade,f,0,i,p,i>23?"43634":runes[i%6]);
        b.c(x-1.5,y-37,z-1,3,3,2,"blade");b.c(x-.5,y-39,z-.5,1,2,1,"opal:A0ECFF");
        return m;
    }

    // ================================================================== 原初之主 · 裁定者
    /**
     * What the seven were before they were seven: a white knight in gold over midnight, a crown and a double halo set with a
     * gem for each sin, a cloak of the first night sky, six wings of light that hang folded until it casts. Its sword and the
     * light in its left hand are bones of its own ("sword", "orb"); "halo" is hidden once broken (client/SinBossClient), and
     * the wings are left. The clips and the bones they share keep the names PrimordialLord and its renderer use.
     */
    static final class Primordial {
        // the seven, in the order they circle its halo: pride greed sloth envy wrath gluttony lust
        static final int[] SINS={0xFFDF7E,0xF5A623,0x9294BA,0x43C982,0xE63248,0xBA9162,0xF66ABC};
        static final String P="pearl:EEF0FA",G="aurum",U="enamel:2C2B4C",N="night",V="void",L="opal:FFF3C4";
        static String gem(int i){return "opal:"+String.format("%06X",SINS[Math.floorMod(i,7)]);}
        static int glow(int c){return c|GLOW;}
        /** a gold edge round a plate's faces */
        static void edge(Model m,Cube c,String... faces){for(String f:faces){int[] r=c.face(f);int w=r[2],h=r[3];
            m.deco(c,f,0,0,w,1,0xF7D681,false);m.deco(c,f,0,h-1,w,1,0xA8762A,false);if(h>2){m.deco(c,f,0,1,1,h-2,0xE2B24C,false);m.deco(c,f,w-1,1,1,h-2,0xB98532,false);}}}

        static Model lord(){
            Model m=new Model("primordial_lord",128);
            int[] g={0x15152F,0x8A5C1E,0xD9A23C,0xFFE59A,0xFFF6D0|GLOW,0xFFFFFF|GLOW,0xB9BCDA,0xFFFFFF};
            m.bone("root",null,0,0,0);
            // ---------------------------------------------------------------- legs
            for(int s:new int[]{-1,1}){
                String n=s<0?"right":"left";double x=3.4*s;
                Bone thigh=m.bone(n+"_thigh","root",3.2*s,38,0);
                thigh.c(x-2,23,-2,4,15,4,U);
                Cube cuisse=thigh.c(x-2.5,26,-3,5,10,4,P);edge(m,cuisse,"north");
                motif(m,cuisse,"north",2,2,g,"3","2");
                Cube side=thigh.c(x+s*2.2-1,25,-2.5,2,11,5,P).turn(x+s*2.2,36,0,0,0,-s*4);trim(m,side,8,0xA8762A,0xF7D681);
                Bone shin=m.bone(n+"_shin",n+"_thigh",3.2*s,23,0);
                shin.c(x-1.5,4,-1.5,3,18,4,U);
                Cube greave=shin.c(x-2.5,8,-3,5,12,5,P);
                edge(m,greave,"north");motif(m,greave,"north",2,1,g,"3","3","3","2","2","2","2","1","1");
                m.band(greave,10,1,0xD9A23C,false);
                shin.c(x-3,5,-3.3,6,3,6,G).inflate(.02);                                    // the ankle
                Cube knee=shin.c(x-2,20,-4.2,4,4,3,G).turn(x,22,-3,0,0,45);
                front(m,knee,g,"3222","2442","2442","2221");
                shin.c(x-1,23.6,-4.4,2,5,1,P).inflate(.05).turn(x,23.6,-4,-9,0,0);            // the poleyn's horn
                Cube wing=shin.c(x+s*3.4-.5,6,-1,1,8,4,P).turn(x+s*3.2,6,0,-14,0,s*15);       // winged ankles
                m.band(wing,7,1,0xE2B24C,false);
                shin.c(x+s*3.9-.5,6,2,1,5,3,G).inflate(-.03).turn(x+s*3.4,6,2,-26,0,s*19);
                Cube foot=shin.c(x-2.5,0,-4,5,5,7,P);m.band(foot,4,1,0xD9A23C,false);
                shin.c(x-2,0,-6.6,4,3,3,P).inflate(.03);shin.c(x-1.5,0,-8.4,3,2,2,G);
                shin.c(x-.5,1,2.5,1,2,3,G).turn(x,2,3,16,0,0);
            }
            // ---------------------------------------------------------------- hips, faulds, tabard
            Bone hips=m.bone("hips","root",0,38,0);
            hips.c(-5,34,-2.8,10,6,6,U);
            Cube belt=hips.c(-6,38,-3.6,12,3,7,G);front(m,belt,g,"322212212223","211233332112","121111111121");
            Cube buckle=hips.c(-2,37.4,-4.7,4,4,1,L).turn(0,39.4,-4.2,0,0,45);
            hips.c(-2.5,36.9,-4.4,5,5,1,G).turn(0,39.4,-4.2,0,0,45);
            for(int s:new int[]{-1,1}){
                Cube f0=hips.c(s*4.4-2,30,-4.1,4,9,1,P).turn(s*4.4,39,-3.6,7,0,-s*7);edge(m,f0,"north","south");motif(m,f0,"north",0,2,g,".33.","2332",".22.",".11.");
                Cube f1=hips.c(s*6.3-1,31,-3.5,2,9,7,P).turn(s*6,39,0,0,0,-s*15);m.band(f1,8,1,0xD9A23C,false);m.band(f1,3,1,0xD9A23C,false);
                Cube f2=hips.c(s*7.4-1,25.5,-3,1,7,6,P).turn(s*6,39,0,0,0,-s*17);m.band(f2,6,1,0xD9A23C,false);m.deco(f2,s<0?"east":"west",2,2,2,2,SINS[s<0?4:3],true);
            }
            Bone tabard=m.bone("tabard","hips",0,37,-3.6);
            Cube cloth=tabard.c(-3,15,-5,6,22,1,N);
            for(String f:List.of("north","south")){m.deco(cloth,f,0,0,1,22,0xE2B24C,false);m.deco(cloth,f,5,0,1,22,0xB98532,false);m.deco(cloth,f,0,20,6,1,0xF7D681,false);m.deco(cloth,f,0,21,6,1,0x8A5C1E,false);
                for(int i=0;i<7;i++){int c=SINS[i];m.deco(cloth,f,2,3+i*2+(i>3?1:0),2,1,c,true);}}      // the seven, one under another
            tabard.c(-1.5,12.6,-5,3,3,1,G).turn(0,14.1,-4.5,0,0,45);
            // ---------------------------------------------------------------- body
            Bone body=m.bone("body","hips",0,41,0);
            body.c(-4,40.5,-2.6,8,7,5,U);
            for(int i=0;i<3;i++){Cube lame=body.c(-4.5+(2-i)*.5,41+i*2,-3.4-i*.25,8+i,2,2,P).inflate(-.02*i);m.band(lame,1,1,0xD9A23C,false);}
            body.c(-6,46,-2.5,12,11,6,U);
            Cube chest=body.c(-6.5,47,-4.4,13,10,4,P);
            edge(m,chest,"north");
            motif(m,chest,"north",0,1,g,
                ".33.......33.",
                ".2233...3322.",
                "...223.322...",
                ".....2.2.....",
                "...2.....2...",
                "..12.....21..",
                ".11.......11.",
                "1...........1");
            body.c(-5,45.4,-5,10,3,3,P).inflate(-.03);
            for(int s:new int[]{-1,1}){                                                             // the breast's two raised plates
                Cube pec=body.c(s*3.4-3,50,-5.4,6,6,2,P).turn(s*3.4,53,-4.6,0,s*9,-s*8);
                m.deco(pec,"north",0,5,6,1,0xD9A23C,false);m.deco(pec,"north",s<0?0:5,0,1,5,0xE2B24C,false);
                body.c(s*4-3.5,56,-4.6,6,1,2,G).inflate(.06).turn(s*3.5,56.5,-4,0,0,s*9);
                body.c(s*6.1-.5,46,-3,1,8,6,G).inflate(-.05);
            }
            // its heart: all seven in one light
            body.c(-3,48.5,-6.2,6,6,1,G).turn(0,51.5,-5.7,0,0,45);
            Cube heart=body.c(-2,49.5,-6.9,4,4,1,"glow:FFF6D8").turn(0,51.5,-6.2,0,0,45);
            front(m,heart,new int[]{glow(0xFFFFFF),glow(0xFFEFB0),glow(0xE8C8FF)},"1001","0000","0000","2001");
            for(int i=0;i<7;i++){double a=Math.toRadians(-90+(i-3)*360/7.0);double x=Math.cos(a)*4.6,y=51.5+Math.sin(a)*4.6;body.c(x-.5,y-.5,-6.3,1,1,1,"glow:"+String.format("%06X",SINS[i])).turn(x,y,-5.8,0,0,45);}
            // gorget and the high collar behind the head
            Cube gorget=body.c(-4,56,-3.6,8,3,7,G);front(m,gorget,g,"33333333","21122112","12222221");
            for(int s:new int[]{-1,1}){
                Cube col=body.c(s*3.6-3,56,3.4,6,9,1,P).turn(s*1,56,3.9,-16,s*10,s*13);edge(m,col,"north","south");
                Cube wingc=body.c(s*6.8-1.5,56,2,3,7,1,P).turn(s*5.5,56,2.5,-12,s*34,s*28);edge(m,wingc,"north","south");
            }
            // ---------------------------------------------------------------- shoulders and arms
            for(int s:new int[]{-1,1}){
                String n=s<0?"right":"left";double x=9.5*s;
                Bone pa=m.bone(n+"_pauldron","body",s*8,55,0);
                Cube p0=pa.c(s*10.5-5,54.6,-5,10,3,10,P).turn(s*7,56,0,0,0,s*14);m.band(p0,2,1,0xD9A23C,false);m.deco(p0,"up",s<0?0:9,0,1,10,0xE2B24C,false);
                Cube p1=pa.c(s*11.3-4,52.2,-4.5,8,3,9,P).turn(s*7,56,0,0,0,s*21);m.band(p1,2,1,0xD9A23C,false);
                Cube p2=pa.c(s*11.6-3,50,-4,6,3,8,P).turn(s*7,56,0,0,0,s*27);m.band(p2,2,1,0xD9A23C,false);
                pa.c(s*9-1.5,54.4,-6,3,3,1,L).turn(s*9,55.9,-5.5,0,0,45);pa.c(s*9-2,53.9,-5.7,4,4,1,G).turn(s*9,55.9,-5.3,0,0,45);
                // three feathers of white steel sweeping up off each, broad at the root and drawn to a gold point
                for(int i=0;i<3;i++){
                    int low=6-i,high=5-i;double fx=s*(8.6+i*2.4),fy=56.6-i*.8,fz=-1+i*1.5,rx=-16-i*4,rz=s*(18+i*18);
                    pa.c(fx-1.5,fy-1,fz-1,3,2,3,G).inflate(-.1).turn(fx,fy,fz,rx,0,rz);
                    Cube a=pa.c(fx-1.5,fy+1,fz-.5,3,low,2,P).inflate(-.02).turn(fx,fy,fz,rx,0,rz);m.deco(a,"north",1,0,1,low,0xF7D681,false);
                    Cube b=pa.c(fx-1,fy+1+low,fz-.5,2,high,1,P).turn(fx,fy,fz,rx,0,rz);
                    pa.c(fx-.5,fy+1+low+high,fz-.5,1,2,1,G).turn(fx,fy,fz,rx,0,rz);
                }
                Bone arm=m.bone(n+"_arm","body",9*s,55,0);
                arm.c(x-2,42,-2,4,13,4,U);
                Cube rer=arm.c(x-2.5,45,-2.5,5,6,5,P);m.band(rer,5,1,0xD9A23C,false);m.band(rer,0,1,0xF7D681,false);
                arm.c(x-2.5,41,-2.9,5,3,6,G).inflate(-.04);
                arm.c(x-1,41.5,2.4,2,5,2,P).turn(x,42,2.6,24,0,0);                                  // the elbow's horn
                Bone fore=m.bone(n+"_forearm",n+"_arm",9.5*s,42,0);
                fore.c(x-1.5,28,-1.5,3,13,3,U);
                Cube vam=fore.c(x-2.5,31,-2.5,5,8,5,P);edge(m,vam,"north");m.deco(vam,"north",2,2,1,2,SINS[s<0?0:6],true);
                Cube cuff=fore.c(x-3,37.4,-3,6,3,6,G);
                fore.c(x-3,30.4,-3,6,1,6,G);
                Cube fin=fore.c(x+s*2.9-.5,32,-1.5,1,9,4,P).turn(x+s*2.6,32,0,-12,0,s*16);m.band(fin,0,1,0xF7D681,false);
                fore.c(x-2,27.6,-2.2,4,3,4,U).inflate(.12);
                for(int f=0;f<4;f++)fore.c(x-2+f*1.02,26.2,-2.1,1,2,2,U).turn(x,27.6,-1,-18,0,0);
                fore.c(x-2,29,-2.7,4,1,1,G);
            }
            // ---------------------------------------------------------------- the sword of judgement
            m.bone("sword","right_forearm",-9.5,29.5,0).rot(-50,0,0);
            Bone sword=m.bone("sword_held","sword",-9.5,29.5,0).rot(0,90,0);                        // held edge forward, built facing us
            double sx=-9.5;
            sword.c(sx-1,26,-1,2,9,2,"leather");m.band(sword.cubes.get(0),2,1,0xE2B24C,false);m.band(sword.cubes.get(0),6,1,0xE2B24C,false);
            sword.c(sx-1.5,35,-1.5,3,3,3,L);sword.c(sx-1,34.4,-1,2,1,2,G).inflate(.3);
            Cube guard=sword.c(sx-3.5,23.4,-1.5,7,3,3,G);front(m,guard,g,"2233322","1234321",".12221.");motif(m,guard,"south",0,0,g,"2233322","1234321");
            sword.c(sx-1.5,23,-2.2,3,3,1,L).turn(sx,24.5,-1.7,0,0,45);sword.c(sx-1.5,23,1.2,3,3,1,L).turn(sx,24.5,1.7,0,0,45);
            for(int s:new int[]{-1,1}){                                                             // the guard is a pair of wings
                sword.c(sx+s*5.5-2.5,24,-1,5,2,2,P).turn(sx+s*3,25,0,0,0,-s*24);
                sword.c(sx+s*8-2.5,25,-.5,5,2,1,G).turn(sx+s*6.5,26,0,0,0,-s*50);
                sword.c(sx+s*4.6-2,22,-.5,4,2,1,G).turn(sx+s*3,23,0,0,0,s*18);
            }
            Cube blade=sword.c(sx-2.5,-9,-.5,5,33,1,"blade");
            Cube ridge=sword.c(sx-1.5,-8,-1,3,32,2,"blade");                                        // thick enough to be seen edge on
            for(String f:List.of("north","south")){
                m.deco(blade,f,0,0,1,33,0xFFFFFF,false);m.deco(blade,f,4,0,1,33,0xC4C8E0,false);m.deco(blade,f,1,0,3,33,0xDDE0F0,false);
                m.deco(ridge,f,0,0,3,32,0xDDE0F0,false);m.deco(ridge,f,1,2,1,30,0xFFF2C0,true);
                for(int i=0;i<7;i++){int y=3+i*4;m.deco(ridge,f,0,y+1,3,1,shade(SINS[i],1),true);m.deco(ridge,f,1,y,1,3,mix(SINS[i],0xFFFFFF,.45),true);}
            }
            for(String f:List.of("east","west")){m.deco(blade,f,0,0,1,33,0xFFF8E4,true);m.deco(ridge,f,0,0,2,32,0xC4C8E0,false);}
            sword.c(sx-1.5,-12,-.5,3,3,1,"blade").inflate(-.01);sword.c(sx-.5,-15,-.5,1,3,1,"glow:FFF6D8");
            for(int s:new int[]{-1,1})sword.c(sx+s*2.6-1,18,-.5,2,5,1,G).inflate(.05).turn(sx+s*2.6,23,0,0,0,-s*10);
            // ---------------------------------------------------------------- the light in its left hand
            Bone orb=m.bone("orb","left_forearm",9.5,24,-1);
            orb.c(8,22.5,-2.5,3,3,3,"glow:FFF6D8");orb.c(8.5,23,-2,2,2,2,"glow:FFFFFF").turn(9.5,24,-1,45,45,0);
            for(int i=0;i<7;i++){double a=Math.PI*2*i/7,x=9.5+Math.sin(a)*3.4,z=-1+Math.cos(a)*3.4;orb.c(x-.5,23.5+(i%2)*.4,z-.5,1,1,1,"glow:"+String.format("%06X",SINS[i])).turn(x,24,z,0,Math.toDegrees(a),0);}
            // ---------------------------------------------------------------- the cloak: the sky before there was light
            String parent="body";
            int[][] cl={{14,57,18},{16,39,18},{18,21,16}};String[] cn={"cape_a","cape_b","cape_c"};
            for(int i=0;i<3;i++){
                Bone c=m.bone(cn[i],parent,0,cl[i][1],4.2);parent=cn[i];int w=cl[i][0],h=cl[i][2];
                Cube q=c.c(-w/2.0,cl[i][1]-h,4.2,w,h,1,N);
                for(String f:List.of("north","south")){m.deco(q,f,0,0,1,h,0xE2B24C,false);m.deco(q,f,w-1,0,1,h,0xE2B24C,false);
                    if(i==2){motif(m,q,f,0,h-5,g,"3.......33.......3","23.....3223.....32","223...321123...322","122333221122333221","011111100001111110");}}
                if(i==0)sun(m,q,7,9);                                                              // the seven round one star
            }
            for(int s:new int[]{-1,1}){                                                             // two ribbons of light off the shoulders
                String n=s<0?"right":"left";
                Bone r0=m.bone(n+"_ribbon",  "body",s*6.5,56,5);r0.c(s*6.5-1,40,5.3,2,16,1,"cloth:F4F2FF");m.band(r0.cubes.get(0),15,1,0xE2B24C,false);
                Bone r1=m.bone(n+"_ribbon1",n+"_ribbon",s*6.5,40,5.8);r1.c(s*6.5-1,25,5.3,2,15,1,"cloth:F4F2FF").inflate(-.02);m.band(r1.cubes.get(0),13,1,0xF7D681,false);m.band(r1.cubes.get(0),14,1,0x8A5C1E,false);
                r1.c(s*6.5-1,23,5.3,2,2,1,G).turn(s*6.5,24,5.8,0,0,45);
            }
            // ---------------------------------------------------------------- the helm
            Bone head=m.bone("head","body",0,58,0);
            head.c(-2,57,-2,4,3,4,U);
            head.c(-4,59,-3.6,8,9,8,P);
            Cube face=head.c(-3,59,-4.3,6,8,1,V);
            front(m,face,new int[]{glow(0xFFFFFF),glow(0xFFE9A0),glow(0xE0A83C),0x0A0A18},"333333","333333","233332","003300","323323","333333","333333","333333");
            for(int s:new int[]{-1,1}){
                Cube cheek=head.c(s*2.6-1.5,58,-5.1,3,4,2,P).turn(s*2.6,61,-4,-4,-s*14,s*6);
                m.deco(cheek,"north",0,0,3,1,0xF7D681,false);m.deco(cheek,"north",s<0?2:0,1,1,3,0xD9A23C,false);
                head.c(s*2.3-2.5,65,-5.2,5,2,2,G).inflate(-.02).turn(s*.3,65.4,-4.2,0,-s*10,-s*13);    // a brow in two halves
                Cube templ=head.c(s*4.1-.5,60,-3.4,1,7,6,P);m.band(templ,6,1,0xD9A23C,false);m.band(templ,0,1,0xF7D681,false);
                // a swept fin at each temple
                Cube fin=head.c(s*4.9-.5,61.5,-1.5,1,3,6,P).turn(s*4.6,63,-1.5,30,s*9,0);m.deco(fin,"up",0,0,1,6,0xF7D681,false);
                head.c(s*4.9-.5,64,-1.2,1,2,4,G).inflate(-.04).turn(s*4.6,64.5,-1.2,40,s*12,0);
                head.c(s*4.6-1,62.6,-3.2,2,2,2,gem(s<0?4:3)).turn(s*4.6,63.6,-2.2,45,0,0);
            }
            head.c(-.5,58.8,-5.7,1,6,1,G);                                                          // the nasal
            head.c(-1,57.8,-5.4,2,2,2,P);
            head.c(-4.5,66.6,-4.2,9,2,9,G);
            head.c(-1.5,66,-5.6,3,3,1,L).turn(0,67.5,-5.1,0,0,45);
            head.c(-.5,68,-3.6,1,3,7,P).inflate(-.02);
            // the crown: seven points, a sin's light at each
            Bone crown=m.bone("crown","head",0,68.5,0);
            for(int i=0;i<7;i++){                                                                   // pride's at the brow
                double a=(i-3)*46,r=Math.toRadians(a),x=4.4*Math.sin(r),z=.2-4.4*Math.cos(r);int tall=new int[]{3,4,5,8,5,4,3}[i];int sin=i==3?0:i<3?i+1:i;
                crown.c(x-1,68,z-.5,2,2,1,G).turn(x,68,z,0,-a,0);
                Cube spike=crown.c(x-.5,69.5,z-.5,1,tall,1,G).turn(x,69.5,z,Math.cos(r)*9,0,Math.sin(r)*13);
                crown.c(x-.5,69.5+tall,z-.5,1,i==3?3:2,1,"glow:"+String.format("%06X",SINS[sin])).inflate(.12).turn(x,69.5,z,Math.cos(r)*9,0,Math.sin(r)*13);
            }
            // ---------------------------------------------------------------- the halo
            Bone halo=m.bone("halo","body",0,62,8.5);
            ring(halo,0,62,8,17,28,4,2,G);
            for(int i=0;i<7;i++){
                double a=Math.PI*2*i/7,x=Math.sin(a)*17,y=62+Math.cos(a)*17,d=Math.toDegrees(a);
                halo.c(x-2.5,y-2.5,8.2,5,5,1,G).inflate(.08).turn(x,y,8.7,0,0,d+45);
                halo.c(x-1.5,y-1.5,7.4,3,3,3,gem(i)).turn(x,y,8.9,0,0,d+45);
                double rx=Math.sin(a)*20.5,ry=62+Math.cos(a)*20.5;
                halo.c(rx-1,ry-.5,8.2,2,4,1,G).inflate(.02).turn(rx,ry,8.7,0,0,d);halo.c(rx-.5,ry+3.5,8.2,1,5,1,"glow:FFF0B8").turn(rx,ry,8.7,0,0,d);
                for(int k=1;k<3;k++){double b=a+Math.PI*2*k/21,bx=Math.sin(b)*18,by=62+Math.cos(b)*18;halo.c(bx-.5,by,8.2,1,3,1,G).inflate(-.04).turn(bx,by,8.7,0,0,Math.toDegrees(b));}
            }
            Bone inner=m.bone("halo_inner","halo",0,62,8.5);
            ring(inner,0,62,8.1,12.5,21,4,1,"glow:FFF0B8");
            for(int i=0;i<14;i++){double a=Math.PI*2*i/14,x=Math.sin(a)*13.4,y=62+Math.cos(a)*13.4;inner.c(x-.5,y,8.1,1,i%2==0?3:1,1,P).inflate(-.06).turn(x,y,8.6,0,0,Math.toDegrees(a));}
            // ---------------------------------------------------------------- six wings of light, hanging folded; its spells open them
            for(int s:new int[]{-1,1})for(int i=0;i<3;i++){
                String n=(s<0?"right":"left")+"_wing"+i;double x=s*(4.5+i*.6),y=54-i*2.2,z=6.6+i*1.2;int len=new int[]{17,15,12}[i];
                Bone w=m.bone(n,"body",x,y,z).rot(0,0,-s*new double[]{74,50,28}[i]);
                w.c(x-1.5,y-7,z-.5,3,4,1,G).inflate(.06);
                w.c(x-1,y-6.4,z-1,2,2,2,gem(s<0?i:i+3)).turn(x,y-5.4,z,0,0,45);
                w.c(x-2.5,y-7-len,z-.5,5,len,1,"plume").inflate(.03);
                w.c(x-1.5,y-11-len,z-.5,3,4,1,"plume");w.c(x-.5,y-14-len,z-.5,1,3,1,"glow:FFF0B8");
            }
            clips(m);
            return m;
        }
        /** a star with seven coloured points about it, on the cloak's back */
        static void sun(Model m,Cube q,int cx,int cy){
            for(int x=0;x<14;x++)for(int y=0;y<18;y++){
                double dx=x+.5-cx,dy=y+.5-cy,r=Math.hypot(dx,dy);
                if(r<1.2)m.deco(q,"south",x,y,1,1,0xFFFFFF,true);
                else if(r<2.3)m.deco(q,"south",x,y,1,1,0xFFE59A,true);
                else if(Math.abs(r-3.6)<.45)m.deco(q,"south",x,y,1,1,0xD9A23C,false);
            }
            for(int i=0;i<7;i++){double a=-Math.PI/2+Math.PI*2*i/7;m.deco(q,"south",(int)Math.floor(cx+Math.cos(a)*5.4),(int)Math.floor(cy+Math.sin(a)*5.4),1,1,SINS[i],true);}
        }
        // ------------------------------------------------------------------ its movements: the same ten clips, with its new parts
        /** its wings: how far each opens from rest (degrees), how much they breathe, how fast */
        static Anim wings(Anim a,double top,double mid,double low,double breath,double speed,double back){
            double[] o={top,mid,low};for(int s:new int[]{-1,1})for(int i=0;i<3;i++)a.r((s<0?"right":"left")+"_wing"+i,0,s*back,wave(breath,speed,i*35,-s*o[i]));return a;}
        static Anim cloak(Anim a,double lift,double by,double speed){
            return a.r("cape_a",wave(by*.6,speed,0,lift),0,0).r("cape_b",wave(by,speed,40,lift*.6),0,0).r("cape_c",wave(by*1.4,speed,80,lift*.6),0,0)
                .r("right_ribbon",wave(by,speed,20,lift*1.15+4),0,wave(by*.5,speed,0,3)).r("right_ribbon1",wave(by*1.6,speed,70,lift*.6),0,0)
                .r("left_ribbon",wave(by,speed,50,lift*1.15+4),0,wave(by*.5,speed,30,-3)).r("left_ribbon1",wave(by*1.6,speed,100,lift*.6),0,0);}
        static void clips(Model m){
            cloak(wings(m.anim("idle",true,4),0,0,0,2.5,90,0),4,3,90).r("body",wave(1.5,90,0,0),wave(2,45,0,0),0).r("head",wave(2,60,0,0),wave(4,30,0,0),0)
                .r("tabard",wave(2,90,0,0),0,0).r("halo",0,0,spin(30)).r("halo_inner",0,0,spin(-75)).p("halo",0,wave(.4,90,0,0),0)
                .p("orb",0,wave(.5,120,0,0),0).r("orb",0,spin(180),0).r("right_arm",0,0,wave(2,90,0,6)).r("left_arm",wave(2,90,180,-14),0,wave(2,90,0,-9))
                .r("left_forearm",-38,0,0).r("right_forearm",-6,0,0).r("right_thigh",3,0,3).r("left_thigh",-7,0,-3).r("right_shin",2,0,0).r("left_shin",6,0,0);
            cloak(wings(m.anim("walk",true,1.2),6,6,4,3,300,-8),18,5,600).r("right_thigh",wave(24,300,0,0),0,0).r("left_thigh",wave(24,300,180,0),0,0)
                .r("right_shin",wave(14,300,90,14),0,0).r("left_shin",wave(14,300,270,14),0,0).r("left_arm",wave(16,300,0,-6),0,-6).r("left_forearm",-30,0,0)
                .r("right_arm",wave(8,300,180,0),0,8).r("body",4,wave(4,300,0,0),0).r("tabard",wave(10,300,0,-6),0,0).r("halo",0,0,spin(60)).r("halo_inner",0,0,spin(-150));
            m.anim("attack",false,.5).rk("right_arm",0,0,0,0).rk("right_arm",.15,-130,20,0).rk("right_arm",.3,30,-10,0).rk("right_arm",.5,0,0,0)
                .rk("body",0,0,0,0).rk("body",.15,-5,20,0).rk("body",.3,12,-25,0).rk("body",.5,0,0,0);
            wings(m.anim("dormant",true,4),-22,-14,-8,1,45,0).p("root",0,-10,0).r("right_thigh",-80,0,0).r("right_shin",80,0,0).r("left_thigh",-5,0,0).r("left_shin",85,0,0)
                .r("body",15,0,0).r("head",25,0,0).r("right_arm",-40,0,-10).r("right_forearm",-20,0,0).r("sword",-85,0,0).r("left_arm",-45,0,-25).r("left_forearm",-30,0,0)
                .r("cape_a",-10,0,0).r("cape_b",6,0,0).r("cape_c",38,0,0).r("right_ribbon",-8,0,0).r("left_ribbon",-8,0,0).r("tabard",-40,0,0)
                .r("halo",0,0,spin(8)).r("halo_inner",0,0,spin(-16)).s("halo",.85,.85,.85);
            cloak(wings(m.anim("combo",true,1.1),14,14,10,4,330,-10),16,6,650).rk("right_arm",0,-20,0,20).rk("right_arm",.15,-140,30,0).rk("right_arm",.35,-40,-40,0).rk("right_arm",.55,-140,-30,0)
                .rk("right_arm",.75,-30,40,0).rk("right_arm",.9,-165,0,0).rk("right_arm",1.1,-10,0,0).rk("body",0,0,0,0).rk("body",.35,10,-25,0).rk("body",.75,10,25,0).rk("body",1.1,18,0,0)
                .r("halo",0,0,spin(120)).r("halo_inner",0,0,spin(-300));
            cloak(wings(m.anim("circle",true,1),30,26,20,4,360,-6),14,6,360).rk("right_arm",0,0,0,0).rk("right_arm",.4,-170,0,0).rk("right_arm",.7,-70,0,0).rk("right_arm",1,-60,0,0)
                .rk("body",0,0,0,0).rk("body",.4,-12,0,0).rk("body",.7,22,0,0).rk("body",1,18,0,0).rk("left_arm",0,0,0,0).rk("left_arm",.4,-160,0,-10).rk("left_arm",.7,-60,0,10).rk("left_arm",1,-50,0,10)
                .s("halo",1.2,1.2,1.2).r("halo",0,0,spin(180)).r("halo_inner",0,0,spin(-360));
            cloak(wings(m.anim("borrow",true,1),22,18,12,3,360,0),10,4,360).r("left_arm",-90,0,-10).r("left_forearm",-10,0,0).r("head",-5,0,0).r("body",-4,0,0).s("halo",1.25,1.25,1.25)
                .r("halo",0,0,spin(400)).r("halo_inner",0,0,spin(-720)).s("orb",2,2,2);
            cloak(wings(m.anim("ascend",true,2),52,44,34,6,90,-10),26,9,240).p("root",0,wave(1,90,0,0),0).r("right_arm",-15,0,35).r("left_arm",-15,0,-35).r("left_forearm",-10,0,0)
                .r("right_thigh",8,0,0).r("left_thigh",14,0,0).r("right_shin",18,0,0).r("left_shin",24,0,0).r("tabard",wave(8,240,0,20),0,0).s("halo",1.45,1.45,1.45)
                .r("halo",0,0,spin(90)).r("halo_inner",0,0,spin(-200)).r("head",-10,0,0);
            cloak(wings(m.anim("judgement",true,1),46,38,28,5,360,-8),20,7,360).r("left_arm",-170,0,-5).r("right_arm",-30,0,15).r("head",-20,0,0).r("body",-6,0,0).s("orb",2.5,2.5,2.5)
                .r("halo",0,0,spin(200)).r("halo_inner",0,0,spin(-420));
            cloak(wings(m.anim("genesis",true,1.5),64,58,50,6,240,-12),30,10,360).r("left_arm",-170,0,-10).r("right_arm",-170,0,10).r("right_forearm",-10,0,0).r("sword",50,0,0).r("head",-25,0,0)
                .r("body",-10,0,0).s("halo",1.7,1.7,1.7).r("halo",0,0,spin(720)).r("halo_inner",0,0,spin(-1440));
        }
    }

    // ------------------------------------------------------------------
    static void write(Path assets,Model m) throws Exception {
        Set<String> names=new HashSet<>();
        for(Bone b:m.bones){
            if(b.parent!=null&&!names.contains(b.parent))throw new IllegalStateException(m.id+": missing parent "+b.parent);
            if(!names.add(b.name))throw new IllegalStateException(m.id+": duplicate bone "+b.name);
        }
        for(var clip:m.anims.entrySet())for(String bone:clip.getValue().bones.keySet())
            if(!names.contains(bone))throw new IllegalStateException(clip.getKey()+": missing bone "+bone);
        pack(m);
        Files.writeString(assets.resolve("geo/entity/"+m.id+".geo.json"),geo(m));
        if(!m.anims.isEmpty())Files.writeString(assets.resolve("animations/entity/"+m.id+".animation.json"),anims(m));
        File tex=assets.resolve("textures/entity/"+m.id+".png").toFile(),glow=assets.resolve("textures/entity/"+m.id+"_glowmask.png").toFile();
        paint(m,tex,glow);
        statue(tex,assets.resolve("textures/entity/"+m.id+"_statue.png").toFile(),glow,assets.resolve("textures/entity/"+m.id+"_statue_glowmask.png").toFile());
        System.out.println("wrote "+m.id+" ("+m.bones.size()+" bones, "+m.cubes()+" cubes, texture "+m.tw+"x"+m.th+(m.anims.isEmpty()?"":", "+m.anims.size()+" animations")+")");
    }
    public static void main(String[] args) throws Exception {
        if(args.length<1)throw new IllegalArgumentException("Expected an asset directory, e.g. src/main/resources/assets/primordial, then the models to make (all when none is named)");
        var only=Set.of(args).size()>1?new HashSet<>(Arrays.asList(args).subList(1,args.length)):Set.<String>of();
        Path assets=Path.of(args[0]);
        for(String sub:List.of("geo","textures","animations"))Files.createDirectories(assets.resolve(sub+"/entity"));
        for(Model m:List.of(pride(),prideBow(),prideBlades(),wrath(),wrathClaw(-1),wrathClaw(1),
                envy(),envyDagger(),greed(),greedLance(),greedMount(),lust(),lustSceptre(),
                gluttony(),gluttonyLance(),sloth(),slothSword(),Primordial.lord()))if(only.isEmpty()||only.contains(m.id))write(assets,m);
    }
}
