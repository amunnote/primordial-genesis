import java.awt.Color;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import javax.imageio.ImageIO;

/** From the project root: java tools/art/SinAbsolutions.java <assets/primordial> [preview.png] */
public class SinAbsolutions {
    private static final Path SOURCE = Path.of("src/main/resources/assets/primordial/textures/item");
    private static final List<String> ITEMS = List.of(
        "gluttony_absolution", "greed_absolution", "pride_absolution", "lust_absolution",
        "envy_absolution", "wrath_absolution", "sloth_absolution", "seven_sins");

    public static void main(String[] args) throws IOException {
        if (args.length != 1 && args.length != 2)
            throw new IllegalArgumentException("Usage: SinAbsolutions.java <assets/primordial> [preview.png]");
        if (args.length == 2) {
            preview(Path.of(args[1]).toAbsolutePath().normalize());
            return;
        }
        Path target = Files.createDirectories(Path.of(args[0]).resolve("textures/item"));
        if (Files.isSameFile(target, SOURCE)) return;
        for (String item : ITEMS) {
            for (String ext : List.of(".png", ".png.mcmeta")) {
                Path file = SOURCE.resolve(item + ext);
                Files.copy(file, target.resolve(file.getFileName()), StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }

    // One item per column, frames in playback order from top to bottom.
    private static void preview(Path output) throws IOException {
        Files.createDirectories(output.getParent());
        if (output.getParent().toRealPath().startsWith(Path.of("src/main/resources").toRealPath()))
            throw new IOException("Save the preview outside the resource directory");
        int cell = 104, size = 96;
        var sheet = new BufferedImage(ITEMS.size() * cell, 8 * cell, BufferedImage.TYPE_INT_RGB);
        var g = sheet.createGraphics();
        try {
            g.setColor(new Color(21, 25, 34));
            g.fillRect(0, 0, sheet.getWidth(), sheet.getHeight());
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            for (int i = 0; i < ITEMS.size(); i++) {
                Path path = SOURCE.resolve(ITEMS.get(i) + ".png");
                var strip = ImageIO.read(path.toFile());
                if (strip == null || strip.getWidth() != 16 || strip.getHeight() != 128)
                    throw new IOException("Expected a 16x128 strip: " + path);
                for (int frame = 0; frame < 8; frame++) {
                    int x = i * cell + 4, y = frame * cell + 4;
                    g.drawImage(strip, x, y, x + size, y + size, 0, 16 * frame, 16, 16 * (frame + 1), null);
                }
            }
        } finally { g.dispose(); }
        ImageIO.write(sheet, "png", output.toFile());
    }
}
