import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/** Builds selected native art or normalizes an alternate candidate for review. */
public final class DownsampleItemTextures {
    private static final int MASTER_SIZE = 1024;

    private record Bounds(int left, int top, int right, int bottom) {
        int width() { return right - left + 1; }
        int height() { return bottom - top + 1; }
    }

    private DownsampleItemTextures() {}

    public static void main(String[] args) throws Exception {
        Path root = Path.of("").toAbsolutePath();
        if (args.length == 4 && args[0].equals("--import")) {
            String form = formDirectory(args[1]);
            importMaster(root, form, args[2], Path.of(args[3]));
            return;
        }
        if (args.length != 1 || !(args[0].equals("--write") || args[0].equals("--check"))) {
            throw new IllegalArgumentException("usage: --write | --check | --import <kind> <id> <candidate.png>");
        }
        String python = System.getenv().getOrDefault("BOG_ART_PYTHON", "python3");
        int result = new ProcessBuilder(python, "-B", "tools/ore_body_art.py", args[0])
                .directory(root.toFile()).inheritIO().start().waitFor();
        if (result != 0) System.exit(result);
    }

    private static String formDirectory(String name) {
        return switch (name) {
            case "small_chunks", "ore_chunks", "crushed_feeds", "concentrates" -> name;
            default -> throw new IllegalArgumentException("unknown form " + name);
        };
    }

    private static void importMaster(Path root, String directory, String id, Path candidatePath) throws IOException {
        BufferedImage candidate = read(candidatePath);
        if (!candidate.getColorModel().hasAlpha()) {
            throw new IOException("candidate has no real alpha channel: " + candidatePath);
        }
        Bounds bounds = visibleBounds(candidate, 48);
        BufferedImage master = new BufferedImage(MASTER_SIZE, MASTER_SIZE, BufferedImage.TYPE_INT_ARGB);
        double scale = Math.min(896.0 / bounds.width(), 896.0 / bounds.height());
        int width = Math.max(1, (int) Math.round(bounds.width() * scale));
        int height = Math.max(1, (int) Math.round(bounds.height() * scale));
        int x = (MASTER_SIZE - width) / 2;
        int y = (MASTER_SIZE - height) / 2;
        Graphics2D graphics = master.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        graphics.drawImage(candidate, x, y, x + width, y + height,
                bounds.left(), bounds.top(), bounds.right() + 1, bounds.bottom() + 1, null);
        graphics.dispose();
        Path output = root.resolve("art/item-masters").resolve(directory).resolve(id + ".png");
        Files.createDirectories(output.getParent());
        ImageIO.write(master, "png", output.toFile());
        System.out.println("imported " + output);
    }

    private static Bounds visibleBounds(BufferedImage image, int alphaThreshold) throws IOException {
        int left = image.getWidth(), top = image.getHeight(), right = -1, bottom = -1;
        for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++) {
            if ((image.getRGB(x, y) >>> 24) >= alphaThreshold) {
                left = Math.min(left, x); top = Math.min(top, y); right = Math.max(right, x); bottom = Math.max(bottom, y);
            }
        }
        if (right < left) throw new IOException("image has no visible alpha content");
        return new Bounds(left, top, right, bottom);
    }

    private static BufferedImage read(Path path) throws IOException {
        if (!Files.isRegularFile(path)) throw new IOException("missing image " + path);
        BufferedImage image = ImageIO.read(path.toFile());
        if (image == null) throw new IOException("unsupported image " + path);
        return image;
    }

}
