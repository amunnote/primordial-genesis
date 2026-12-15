import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/**
 * The seven absolutions, 16-pixel item textures, each a thing of its own: Gluttony a horn of plenty spilling fruit,
 * Greed a gold ring with an emerald, Pride a jewelled crown, Lust a heart-shaped padlock, Envy a hand mirror with an
 * eye in the glass, Wrath a fang split by an ember, Sloth a bell with a crescent moon on it.
 * Usage, from the repository: java tools/art/SinAbsolutions.java src/main/resources/assets/primordial [preview.png]
 */
public class SinAbsolutions {
    static int[][] px;   // the canvas being drawn, ARGB (0 clear)
    static void p(int x,int y,int c){if(x>=0&&y>=0&&x<16&&y<16)px[x][y]=0xFF000000|c;}
    static boolean set(int x,int y){return x>=0&&y>=0&&x<16&&y<16&&px[x][y]!=0;}
    /** sixteen rows of letters, '.' clear, others from the key "a=RRGGBB b=..."; then a dark edge round all of it */
    static BufferedImage draw(int edge,String key,String... rows){
        px=new int[16][16];
        if(rows.length!=16)throw new IllegalArgumentException("16 rows, not "+rows.length);
        var map=new java.util.HashMap<Character,Integer>();
        for(var part:key.split(" "))map.put(part.charAt(0),Integer.parseInt(part.substring(2),16));
        for(int y=0;y<16;y++){
            if(rows[y].length()!=16)throw new IllegalArgumentException("row "+y+" is "+rows[y].length()+" wide");
            for(int x=0;x<16;x++){char ch=rows[y].charAt(x);if(ch!='.')p(x,y,map.get(ch));}
        }
        boolean[][] rim=new boolean[16][16];
        for(int x=0;x<16;x++)for(int y=0;y<16;y++)if(!set(x,y)&&(set(x+1,y)||set(x-1,y)||set(x,y+1)||set(x,y-1)))rim[x][y]=true;
        for(int x=0;x<16;x++)for(int y=0;y<16;y++)if(rim[x][y])p(x,y,edge);
        var img=new BufferedImage(16,16,BufferedImage.TYPE_INT_ARGB);
        for(int x=0;x<16;x++)for(int y=0;y<16;y++)img.setRGB(x,y,px[x][y]);
        return img;
    }

    /** a horn of plenty: the mouth to the upper right, fruit spilling from it, the tail curling down to the left */
    static BufferedImage gluttony(){return draw(0x2A1606,"a=F0CC88 b=C08A3C c=80521E g=FFD860 r=E8443A R=A82420 p=A050D8 P=6A2AA0 o=F8A830 l=6AC84A",
        "................",
        ".........l.pp...",
        "........rlpPpp..",
        "......grrroopP..",
        ".....gacrRooop..",
        "....gaaccRoog...",
        "....aabbcccg....",
        "...aabgbbbg.....",
        "...abbbgbc......",
        "..aabbbbgc......",
        "..abgbbcc.......",
        "..abbgcc........",
        "..bbbcg.........",
        ".abcc...........",
        ".bc.............",
        "................");}
    /** a broad gold ring, an emerald set on top of it */
    static BufferedImage greed(){return draw(0x221802,"a=FFF2A8 g=F2C440 b=C89A20 c=8A6410 e=A8F8C8 E=3AE88A d=1F9A5A w=FFFFFF",
        "................",
        "......eEEd......",
        ".....eEwEEd.....",
        ".....eEEEdd.....",
        "......Eddd......",
        "....aaggggbb....",
        "...aag....gbb...",
        "..aag......gbc..",
        "..ag........bc..",
        "..ag........bc..",
        "..ag........bc..",
        "..abg......bcc..",
        "...abg....bcc...",
        "....abbbbbcc....",
        ".....bcccc......",
        "................");}
    /** a crown of three points, pearls on the tips, a ruby in the middle and a band of stones */
    static BufferedImage pride(){return draw(0x2A1A04,"a=FFE880 b=E8B83A c=A8780C r=E83A3A R=9A1A1A s=5AA0FF w=FFFFFF",
        "................",
        "................",
        "........w.......",
        "...w....a....w..",
        "...a...aab...b..",
        "...a...aab...b..",
        "...aa.aaabb.bb..",
        "...aabaarabbbc..",
        "...aaaarrRabbc..",
        "...aaaaaRabbbc..",
        "...abbbbbbbbcc..",
        "...asabbrbbsbc..",
        "...abbbbbbbbcc..",
        "...cccccccccc...",
        "................",
        "................");}
    /** a padlock in the shape of a heart, its shackle of silver, a keyhole in the middle */
    static BufferedImage lust(){return draw(0x2A0418,"a=FFB0DC b=F04A9A c=A01E60 w=FFFFFF k=3A0A26 s=E8E8F0 t=9A9AAC",
        "................",
        ".....ssssst.....",
        "....ss....tt....",
        "....s......t....",
        "..aaas....tbbb..",
        ".aawaabbbbbbbbc.",
        ".awaaabbbbbbbbc.",
        ".aaaabbkkbbbbcc.",
        ".aaabbbkkbbbbcc.",
        "..abbbbkkbbbcc..",
        "..aabbbbbbbbcc..",
        "...abbbbbbbcc...",
        "....abbbbbcc....",
        ".....abbbcc.....",
        "......bccc......",
        "................");}
    /** a hand mirror framed in green, an eye looking back out of the glass */
    static BufferedImage envy(){return draw(0x04140A,"g=7AF0A0 h=1F7A4A m=C4ECF4 n=8AC8D8 w=FFFFFF e=2AA85A p=041008",
        "................",
        ".....gggggh.....",
        "....gmmmmmmh....",
        "...gmwwmmmmnh...",
        "...gmwmmmmmnh...",
        "...gmmmeemmnh...",
        "...gmmeppemnh...",
        "...gmmmeemmnh...",
        "...gmmmmmmwnh...",
        "....gnnnnnnh....",
        ".....hhhhhh.....",
        ".......gh.......",
        ".......gh.......",
        ".......gh.......",
        "......gghh......",
        "................");}
    /** a fang on a cord, capped in gold, an ember burning through the crack in it */
    static BufferedImage wrath(){return draw(0x1A0604,"k=6A4426 m=FFD860 n=B8862A h=F8F0DC f=D4C4A4 o=FFA030 r=E8301A y=FFE880",
        "................",
        "......kkkk......",
        ".....k....k.....",
        ".....k....k.....",
        "......mmmmm.....",
        ".....mnnnnnn....",
        ".....hhhhhff....",
        ".....hhohhff....",
        ".....hhhoyffr...",
        "......hhhoyfr...",
        "......hhhhofr...",
        ".....hhhhffor...",
        "....hhhhffor....",
        "...hhhfffor.....",
        "...hfforr.......",
        "................");}
    /** a bell of blue silver, a crescent moon on its side and a gold clapper below */
    static BufferedImage sloth(){return draw(0x080A1A,"l=E8ECF8 a=D0DAFF b=8AA0E0 c=4A5AA0 w=FFFFFF m=FFF4B0 y=FFD860 z=B8862A",
        "................",
        ".......ll.......",
        "......l..l......",
        ".......ll.......",
        "......aabb......",
        ".....aaabbb.....",
        "....aawabbbb....",
        "....aaabmmbc....",
        "....aabmmbbc....",
        "....aabmmbbc....",
        "...aaabbmmbbc...",
        "...aaabbbbbcc...",
        "..aaabbbbbbbcc..",
        "..cccccccccccc..",
        ".......yz.......",
        "................");}

    public static void main(String[] args) throws Exception {
        Path item=Path.of(args[0]).resolve("textures/item");
        java.util.Map<String,BufferedImage> out=new java.util.LinkedHashMap<>();
        out.put("gluttony",gluttony());out.put("greed",greed());out.put("pride",pride());out.put("lust",lust());
        out.put("envy",envy());out.put("wrath",wrath());out.put("sloth",sloth());
        if(args.length>1){   // a preview, eight times the size
            var sheet=new BufferedImage(7*136+8,144,BufferedImage.TYPE_INT_ARGB);
            var g=sheet.createGraphics();g.setColor(new java.awt.Color(70,74,82));g.fillRect(0,0,sheet.getWidth(),sheet.getHeight());
            int i=0;for(var img:out.values())g.drawImage(img.getScaledInstance(128,128,java.awt.Image.SCALE_FAST),8+136*i++,8,null);
            ImageIO.write(sheet,"png",new File(args[1]));return;
        }
        for(var e:out.entrySet())ImageIO.write(e.getValue(),"png",item.resolve(e.getKey()+"_absolution.png").toFile());
        System.out.println("wrote "+out.size());
    }
}
