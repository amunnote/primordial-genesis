import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/**
 * The seven Sin Lords' sigils and the four dimension cores, 16-pixel item textures, each its own shape: Pride's treasury
 * halo of blades, Wrath's broken horned shackle, Envy's hooded eye, Greed's crowned square-holed coin, Lust's winged
 * heart, Gluttony's toothed maw, Sloth's sleeping moon; the Overworld's little world, the Nether's burning shard, the
 * End's eye in obsidian, and the World core's star with three shards about it. The cores are animated, eight frames.
 * Usage, from the repository: java tools/art/SigilsAndCores.java src/main/resources/assets/primordial [preview.png]
 */
public class SigilsAndCores {
    static int[][] px;   // the canvas being drawn, ARGB (0 clear)
    static void clear(){px=new int[16][16];}
    static void p(int x,int y,int c){if(x>=0&&y>=0&&x<16&&y<16)px[x][y]=0xFF000000|c;}
    static boolean set(int x,int y){return x>=0&&y>=0&&x<16&&y<16&&px[x][y]!=0;}
    static int mix(int a,int b,double t){t=Math.max(0,Math.min(1,t));return (int)Math.round(((a>>16)&255)*(1-t)+((b>>16)&255)*t)<<16|(int)Math.round(((a>>8)&255)*(1-t)+((b>>8)&255)*t)<<8|(int)Math.round((a&255)*(1-t)+(b&255)*t);}
    static void disc(double cx,double cy,double r,int c){for(int x=0;x<16;x++)for(int y=0;y<16;y++){double dx=x+0.5-cx,dy=y+0.5-cy;if(dx*dx+dy*dy<=r*r)p(x,y,c);}}
    /** a sphere lit from the upper left, in a ramp of colours from light to dark */
    static void ball(double cx,double cy,double r,int[] ramp){for(int x=0;x<16;x++)for(int y=0;y<16;y++){double dx=x+0.5-cx,dy=y+0.5-cy,d=Math.sqrt(dx*dx+dy*dy);if(d>r)continue;
        double light=(-(dx)-(dy))/(r*1.6)+0.35-d/r*0.35;int k=(int)Math.max(0,Math.min(ramp.length-1,Math.round((1-light-0.2)*(ramp.length-1))));p(x,y,ramp[k]);}}
    static void ring(double cx,double cy,double r0,double r1,int c){for(int x=0;x<16;x++)for(int y=0;y<16;y++){double dx=x+0.5-cx,dy=y+0.5-cy,d=Math.sqrt(dx*dx+dy*dy);if(d>=r0&&d<=r1)p(x,y,c);}}
    static void line(int x0,int y0,int x1,int y1,int c){int dx=Math.abs(x1-x0),dy=-Math.abs(y1-y0),sx=x0<x1?1:-1,sy=y0<y1?1:-1,e=dx+dy;while(true){p(x0,y0,c);if(x0==x1&&y0==y1)break;int e2=2*e;if(e2>=dy){e+=dy;x0+=sx;}if(e2<=dx){e+=dx;y0+=sy;}}}
    /** rows of letters, '.' clear, others from the key "a=RRGGBB b=..." */
    static void stamp(int x0,int y0,String key,String... rows){var map=new java.util.HashMap<Character,Integer>();for(var part:key.split(" "))map.put(part.charAt(0),Integer.parseInt(part.substring(2),16));
        for(int y=0;y<rows.length;y++)for(int x=0;x<rows[y].length();x++){char ch=rows[y].charAt(x);if(ch!='.')p(x0+x,y0+y,map.get(ch));}}
    /** a dark edge round all that is drawn */
    static void outline(int c){boolean[][] edge=new boolean[16][16];for(int x=0;x<16;x++)for(int y=0;y<16;y++)if(!set(x,y)&&(set(x+1,y)||set(x-1,y)||set(x,y+1)||set(x,y-1)))edge[x][y]=true;
        for(int x=0;x<16;x++)for(int y=0;y<16;y++)if(edge[x][y])p(x,y,c);}
    static BufferedImage image(){var img=new BufferedImage(16,16,BufferedImage.TYPE_INT_ARGB);for(int x=0;x<16;x++)for(int y=0;y<16;y++)img.setRGB(x,y,px[x][y]);return img;}

    // ------------------------------------------------------------------ the sigils
    static BufferedImage pride(){clear();
        // the treasury's halo: a ring of gold, blades thrust out of it, a ruby at its heart
        for(int k=0;k<8;k++){double a=Math.PI*2*k/8-Math.PI/2;int x0=(int)Math.round(7.5+Math.cos(a)*3.6),y0=(int)Math.round(7.5+Math.sin(a)*3.6),x1=(int)Math.round(7.5+Math.cos(a)*7.2),y1=(int)Math.round(7.5+Math.sin(a)*7.2);
            line(x0,y0,x1,y1,k%2==0?0xF2F6FF:0xC8CED8);if(k%2==0)p(x1,y1,0xFFFFFF);}
        ring(8,8,3.3,5.2,0xE8B83A);ring(8,8,4.3,4.9,0xFFE89A);
        disc(8,8,3.3,0x7A1020);disc(8,8,2.4,0xD8283A);p(7,7,0xFF8A9A);p(6,7,0xFF4A5A);p(7,6,0xFFFFFF);
        outline(0x2A1A04);return image();}
    static BufferedImage wrath(){clear();
        // a broken shackle of black iron, a pair of horns curling from it, molten light in its cracks
        ring(8,9,3.6,5.6,0x4A4A52);ring(8,9,4.6,5.0,0x6A6A74);
        for(int y=7;y<=12;y++){p(14,y,0);p(13,y,0);}   // the break
        p(12,6,0xFF5A1F);p(12,12,0xFF5A1F);p(13,7,0xFFB04A);p(13,11,0xFFB04A);
        stamp(2,0,"h=E8E0D4 s=A89A80 d=6A5A48","h..........h","sh........hs",".sh......hs.","..d......d..");
        disc(8,9,2.4,0x2A0A08);p(7,8,0xFF5A1F);p(8,9,0xFFD27A);p(9,10,0xFF5A1F);p(8,8,0xFF8A2A);p(7,10,0xC81E14);   // the furnace within
        p(4,9,0xFF5A1F);p(5,12,0xFF8A2A);p(8,13,0xFF5A1F);   // cracks glowing in the iron
        outline(0x140404);return image();}
    static BufferedImage envy(){clear();
        // a hood of shadow, ragged at its hem, one green eye burning in the dark of it
        stamp(2,1,"o=1F5A38 d=0E2A1A k=050A07 g=6AFF9A w=D8FFE8 h=2F7A4A",
            "....hhhh....",
            "...hoooodh..",
            "..hoddddodh.",
            ".hodkkkkkdo.",
            ".odkkkkkkkdo",
            "hodkkkkkkkdo",
            "odkkgwgkkkkd",
            "odkkkkkkkkkd",
            "odkkkkkkkkkd",
            "odkkkkkkkkkd",
            ".dkkkkkkkkd.",
            ".od.dk.kd.d.",
            ".d..o..d..o.",
            "....d.....d.");
        outline(0x020604);return image();}
    static BufferedImage greed(){clear();
        // a square-holed coin of gold, a crown on it, gems set round its rim
        ball(8,9.5,5.8,new int[]{0xFFF4C0,0xFFE070,0xF2C440,0xD8A020,0xA8780C,0x7A5408});
        ring(8,9.5,4.4,4.9,0xA8780C);
        for(int x=6;x<=9;x++)for(int y=8;y<=11;y++)px[x][y]=0;   // the square hole
        for(int x=6;x<=9;x++){p(x,7,0x7A5408);p(x,12,0xFFE070);}for(int y=8;y<=11;y++){p(5,y,0x7A5408);p(10,y,0xFFE070);}
        stamp(4,0,"y=FFE070 g=D8A020 r=E83A3A b=4A8AFF","y..y..y.",".yyyyyy.","yrgbgrgy");
        p(2,9,0xE83A3A);p(13,9,0x4A8AFF);p(8,15,0x3AE88A);
        outline(0x221404);return image();}
    static BufferedImage lust(){clear();
        // a heart on butterfly wings: the wings first, two pairs, an eye on each upper one; the heart over their joining
        stamp(0,1,"p=F47AC0 l=FFD0EC d=B0307E e=FFFFFF q=C060E8 w=E8B0FF",
            "pp............pp",
            "plpp........pplp",
            "plelp......plelp",
            "pllpp......ppllp",
            ".ppp........ppp.",
            "..pd........dp..",
            "..qq........qq..",
            ".qwqq......qqwq.",
            ".qqq........qqq.",
            "..q..........q..");
        stamp(4,3,"r=E8406A l=FFB0C8 d=B0204A w=FFFFFF",
            ".rr..rr.",
            "rwlrrrrr",
            "rlrrrrrd",
            "rrrrrrdd",
            ".rrrrdd.",
            "..rrdd..",
            "...dd...");
        p(7,12,0xFFD0EC);p(8,12,0xFFD0EC);p(7,13,0xF47AC0);p(8,13,0xF47AC0);   // the body between the wings, under the heart
        outline(0x200416);return image();}
    static BufferedImage gluttony(){clear();
        // a maw: bronze lips, two rows of teeth, a green soul burning in its throat
        ball(8,8,6.8,new int[]{0xE8C090,0xC89A62,0xA87A44,0x8A6234,0x6A4424,0x4A3018});
        disc(8,8.5,4.4,0x3A0A0A);disc(8,9,3,0x5A0E14);
        for(int k=0;k<5;k++){int x=4+k*2;p(x,5,0xF2ECD8);p(x,6,0xF2ECD8);if(k<4){p(x+1,12,0xF2ECD8);p(x+1,11,0xF2ECD8);}}
        p(8,7,0x9AFF6A);p(7,8,0x9AFF6A);p(8,8,0xD8FFB0);p(9,9,0x9AFF6A);p(8,9,0x6ADA3A);p(7,10,0x3A9A2A);
        p(3,3,0xF2E2C2);p(4,2,0xF2E2C2);   // a glint on the bronze
        outline(0x140804);return image();}
    static BufferedImage sloth(){clear();
        // a sleeping crescent moon, its eye shut, a nightcap's tassel on its horn, a little z drifting off
        ball(7,8.5,6.2,new int[]{0xFFFFFF,0xE8ECFF,0xC8CCEC,0xA8ACD8,0x8A8EC8,0x6A6EA6});
        disc(10,7,5.2,0);   // the crescent
        for(int x=0;x<16;x++)for(int y=0;y<16;y++){double dx=x+0.5-10,dy=y+0.5-7;if(dx*dx+dy*dy<=27)px[x][y]=0;}
        p(4,8,0x4A4E86);p(5,9,0x4A4E86);p(6,9,0x4A4E86);   // the closed eye
        p(3,11,0xF4A8C0);   // a sleepy blush
        stamp(9,1,"z=CFE6FF","zzz.",".z..","zzz.");
        stamp(12,6,"z=9EB8FF","zz","z.","zz");
        outline(0x0A0A16);return image();}

    // ------------------------------------------------------------------ the cores, eight frames each
    static BufferedImage frames(java.util.function.IntFunction<BufferedImage> frame){
        var strip=new BufferedImage(16,128,BufferedImage.TYPE_INT_ARGB);
        for(int f=0;f<8;f++){var img=frame.apply(f);for(int x=0;x<16;x++)for(int y=0;y<16;y++)strip.setRGB(x,y+16*f,img.getRGB(x,y));}
        return strip;}
    static BufferedImage overworld(int f){clear();
        // a little world: grass over earth over stone, an emerald in the rock, a cloud drifting by
        double cx=8,cy=8.5,r=6.4;
        for(int x=0;x<16;x++)for(int y=0;y<16;y++){double dx=x+0.5-cx,dy=y+0.5-cy,d=Math.sqrt(dx*dx+dy*dy);if(d>r)continue;
            boolean lit=dx+dy<-1,dark=dx+dy>3;int c;
            if(y<6)c=lit?0x8AE05A:dark?0x3A8A2A:0x5ABA3A;else if(y<9)c=lit?0xA8784A:dark?0x6A4424:0x8A5A34;else c=lit?0xA8A8B0:dark?0x5A5A64:0x80808A;
            if(y==6&&(x%3==0))c=0x5ABA3A;   // grass hanging over the edge of the earth
            p(x,y,c);}
        p(6,11,0x3AE88A);p(7,11,0xB0FFD0);p(10,12,0x3AE88A);   // emeralds
        p(10,3,0x2A6A1A);p(10,2,0x3A8A2A);p(9,2,0x5ABA3A);p(11,2,0x5ABA3A);p(10,1,0x7AD04A);   // a tree on its crown
        int cloud=(f*2)%22-4;stamp(cloud,4,"w=FFFFFF s=D8E0E8",".ww.","wwws");
        outline(0x14200C);return image();}
    static BufferedImage nether(int f){clear();
        // a shard of burning netherrack, its cracks pulsing, flames licking up round it
        stamp(4,1,"r=8A2A2A d=5A1A1A l=B04A3A",
            "...rr...",
            "..rlrr..",
            "..rlrrd.",
            ".rlrrrd.",
            ".rlrrrdd",
            "rlrrrrdd",
            "rlrrrrdd",
            "rlrrrrd.",
            ".rrrrrd.",
            ".rrrrd..",
            "..rrdd..",
            "...rd...");
        double pulse=0.5+0.5*Math.sin(f*Math.PI/4);int hot=mix(0xC8401A,0xFFD27A,pulse),warm=mix(0x8A2A1A,0xFF8A2A,pulse);
        p(7,4,hot);p(8,5,hot);p(8,6,warm);p(7,7,hot);p(6,8,warm);p(7,9,hot);p(8,10,warm);p(9,7,warm);   // the crack, a molten vein
        int[][] flames={{2,12},{13,11},{3,6},{12,4}};
        for(int k=0;k<flames.length;k++){int h=(f+k*2)%4;int x=flames[k][0],y=flames[k][1];p(x,y,0xFF8A2A);if(h>0)p(x,y-1,0xFFD27A);if(h>1)p(x,y-2,0xFFF0A0);}
        outline(0x1A0404);return image();}
    static BufferedImage end(int f){clear();
        // an eye of ender set in a frame of obsidian, fragments of end stone circling it
        disc(8,8,5.2,0x1A1424);ring(8,8,4.2,5.2,0x2A1E3A);p(4,4,0x3B2A5A);p(11,11,0x0E0A16);
        disc(8,8,3.4,0x1E6A5A);disc(8,8,2.6,0x2AA88A);p(6,6,0x8AF0D0);
        int pupil=f%8<6?0x0A0A0A:0x1E6A5A;   // it blinks
        p(7,7,pupil);p(8,7,pupil);p(7,8,pupil);p(8,8,pupil);p(7,9,pupil==0x0A0A0A?0x1A1A1A:pupil);p(8,6,pupil==0x0A0A0A?0x1A1A1A:pupil);
        for(int k=0;k<3;k++){double a=Math.PI*2*(k/3.0+f/8.0);int x=(int)Math.round(7.5+Math.cos(a)*6.6),y=(int)Math.round(7.5+Math.sin(a)*6.6);p(x,y,0xE8E6B0);p(x+1,y,0xC8C690);}
        outline(0x08060C);return image();}
    static BufferedImage world(int f){clear();
        // a star of white gold at the heart of the worlds, their three shards turning about it
        ball(8,8,3.4,new int[]{0xFFFFFF,0xFFF4C0,0xFFE070,0xE8B83A,0xA87A1A});
        p(8,3,0xFFF4C0);p(8,13,0xFFF4C0);p(3,8,0xFFF4C0);p(13,8,0xFFF4C0);   // its rays
        int[][] shards={{0x5ABA3A,0x8AE05A},{0xD8402A,0xFF8A4A},{0x8A5AD8,0xC8A0FF}};
        for(int k=0;k<3;k++){double a=Math.PI*2*(k/3.0+f/8.0);double x=7.5+Math.cos(a)*5.6,y=7.5+Math.sin(a)*5.6;int ix=(int)Math.round(x),iy=(int)Math.round(y);
            p(ix,iy,shards[k][0]);p(ix,iy-1,shards[k][1]);p(ix+1,iy,shards[k][0]);p(ix,iy+1,shards[k][0]);}
        outline(0x2A1A04);return image();}

    public static void main(String[] args) throws Exception {
        Path item=Path.of(args[0]).resolve("textures/item");
        java.util.Map<String,BufferedImage> out=new java.util.LinkedHashMap<>();
        out.put("pride_sigil",pride());out.put("wrath_sigil",wrath());out.put("envy_sigil",envy());out.put("greed_sigil",greed());
        out.put("lust_sigil",lust());out.put("gluttony_sigil",gluttony());out.put("sloth_sigil",sloth());
        out.put("overworld_core",frames(SigilsAndCores::overworld));out.put("nether_core",frames(SigilsAndCores::nether));
        out.put("end_core",frames(SigilsAndCores::end));out.put("world_core",frames(SigilsAndCores::world));
        if(args.length>1){   // a preview, eight times the size: the sigils, then each core's eight frames
            var sheet=new BufferedImage(8*16*8+8*9,(1+4)*16*8+5*8,BufferedImage.TYPE_INT_ARGB);
            var g=sheet.createGraphics();g.setColor(new java.awt.Color(70,74,82));g.fillRect(0,0,sheet.getWidth(),sheet.getHeight());
            int i=0;for(var e:out.entrySet()){var img=e.getValue();
                if(img.getHeight()==16){g.drawImage(img.getScaledInstance(128,128,java.awt.Image.SCALE_FAST),8+i*136,8,null);i++;}
                else{int row=1+java.util.List.of("overworld_core","nether_core","end_core","world_core").indexOf(e.getKey());
                    for(int fr=0;fr<8;fr++)g.drawImage(img.getSubimage(0,fr*16,16,16).getScaledInstance(128,128,java.awt.Image.SCALE_FAST),8+fr*136,8+row*136,null);}}
            ImageIO.write(sheet,"png",new File(args[1]));return;
        }
        for(var e:out.entrySet()){ImageIO.write(e.getValue(),"png",item.resolve(e.getKey()+".png").toFile());
            if(e.getValue().getHeight()>16)Files.writeString(item.resolve(e.getKey()+".png.mcmeta"),"{\"animation\":{\"frametime\":3}}");
            else Files.deleteIfExists(item.resolve(e.getKey()+".png.mcmeta"));}
        System.out.println("wrote "+out.size());
    }
}
