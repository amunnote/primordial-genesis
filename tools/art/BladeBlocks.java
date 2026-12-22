import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Random;
import javax.imageio.ImageIO;

/**
 * The giant swords' two blocks, 16x16: old blade iron (pale steel, brushed along the blade, nicked and rust-flecked) and
 * faded gilding (dull gold worn through to dark metal). Run from the repository's root:
 * java tools/art/BladeBlocks.java src/main/resources/assets/primordial/textures/block
 */
public class BladeBlocks {
    public static void main(String[] args) throws Exception {
        var out=new File(args[0]);
        int[] steel={0xFF8E979F,0xFFA3ABB2,0xFFB6BDC3,0xFFC8CED2,0xFFD9DDE0},rust={0xFF8A6A55,0xFF75594A};
        var image=new BufferedImage(16,16,BufferedImage.TYPE_INT_ARGB);var r=new Random(7);
        var column=new int[16];for(int x=0;x<16;x++)column[x]=1+r.nextInt(3);
        for(int x=0;x<16;x++)for(int y=0;y<16;y++)image.setRGB(x,y,steel[Math.max(0,Math.min(4,column[x]+(r.nextInt(6)==0?1:0)-(r.nextInt(7)==0?1:0)))]);
        for(int[] n:new int[][]{{3,2,3},{11,6,4},{6,11,3}})for(int k=0;k<n[2];k++){image.setRGB(n[0]+k,n[1]+k,steel[0]);image.setRGB(n[0]+k,n[1]+k+1,steel[4]);}
        for(int[] p:new int[][]{{1,8},{2,8},{1,9},{13,1},{13,2},{14,2},{9,14},{10,14},{4,6}})image.setRGB(p[0],p[1],rust[(p[0]+p[1])%2]);
        ImageIO.write(image,"png",new File(out,"old_blade_iron.png"));

        int[] gold={0xFF8C6A2E,0xFFA98338,0xFFC29B47,0xFFD6B35E,0xFFE6CC80},dark={0xFF4A4440,0xFF5C534A};
        image=new BufferedImage(16,16,BufferedImage.TYPE_INT_ARGB);r=new Random(11);
        for(int x=0;x<16;x++)for(int y=0;y<16;y++){
            boolean rim=x==0||y==0||x==15||y==15;
            image.setRGB(x,y,gold[rim?(x==0||y==0?3:0):Math.max(0,Math.min(4,2+(r.nextInt(4)==0?1:0)-(r.nextInt(4)==0?1:0)))]);
        }
        for(int[] p:new int[][]{{4,4},{5,4},{4,5},{5,5},{6,5},{10,9},{11,9},{11,10},{12,10},{11,11},{3,12},{4,12},{12,3},{8,13}})image.setRGB(p[0],p[1],dark[(p[0]*3+p[1])%2]);
        ImageIO.write(image,"png",new File(out,"faded_gilding.png"));
    }
}
