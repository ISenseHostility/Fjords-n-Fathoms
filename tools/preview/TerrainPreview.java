import com.fjordsandfathoms.atlas.Chart;
import com.fjordsandfathoms.client.MapPainter;
import com.fjordsandfathoms.terrain.Material;
import com.fjordsandfathoms.terrain.Skerries;
import com.fjordsandfathoms.terrain.Strata;
import com.fjordsandfathoms.terrain.Terrain;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * Draws the dimension without starting the game: a map from above, or a view from one spot.
 * See tools/preview/run.sh for how to start it.
 */
public final class TerrainPreview {
    private static final int SEA = Skerries.SEA_LEVEL;

    public static void main(String[] args) throws Exception {
        Skerries land = new Skerries(Long.parseLong(args[2]));
        strata = new Strata(land);
        int x = Integer.parseInt(args[3]);
        int z = Integer.parseInt(args[4]);
        int size = Integer.parseInt(args[5]);
        BufferedImage image = args[0].equals("atlas") ? atlas(Long.parseLong(args[2]), x, z, size) : args[0].equals("map") ? map(land, x, z, size)
                : view(land, x, z, size, Math.toRadians(Double.parseDouble(args[6])));
        ImageIO.write(image, "png", new File(args[1]));
    }

    /** One column of blocks, remembered while a ray passes over it. */
    private static final Material[] BLOCKS = new Material[Strata.HEIGHT];
    private static Strata strata;

    /** Color of the block at one height. Water lets some of the ground shine through. */
    private static int color(Skerries land, int x, int y, int z, double light) {
        double height = land.column(x, z).height();
        if (height <= SEA) {
            double shallow = Math.exp(-(SEA - height) / 46);
            double calm = 0.8 + 0.2 * light;
            return pack((14 + 60 * shallow) * calm, (34 + 130 * shallow) * calm, (74 + 110 * shallow) * calm);
        }
        Material material = BLOCKS[Math.max(0, Math.min(land.height(x, z) - 1, y) - Skerries.MIN_Y)];
        int paint = material.color();
        double grain = 0.94 + 0.12 * ((x * 73856093 ^ y * 19349663 ^ z * 83492791) >>> 5 & 15) / 15.0;
        return pack((paint >> 16) * light * grain, (paint >> 8 & 255) * light * grain, (paint & 255) * light * grain);
    }

    private static double light(Skerries land, int x, int z) {
        double dx = land.column(x + 1, z).height() - land.column(x - 1, z).height();
        double dz = land.column(x, z + 1).height() - land.column(x, z - 1).height();
        return 0.62 + 0.55 * Math.max(-0.4, (-dx * 0.6 - dz * 0.35 + 1.44) / Math.sqrt(dx * dx + dz * dz + 4));
    }

    private static int pack(double r, double g, double b) {
        return byteOf(r) << 16 | byteOf(g) << 8 | byteOf(b);
    }

    private static int byteOf(double value) {
        return (int) Math.max(0, Math.min(255, value));
    }

    /** The way the atlas draws it, with everything within some distance of the middle seen. */
    private static BufferedImage atlas(long seed, int x, int z, int seen) {
        Chart chart = new Chart();
        for (int i = -seen; i <= seen; i++) {
            for (int j = -seen; j <= seen; j++) {
                if (i * i + j * j < seen * seen) {
                    chart.see((x >> 4) + i, (z >> 4) + j);
                }
            }
        }
        int across = 5;
        BufferedImage image = new BufferedImage(across * MapPainter.SIZE, across * MapPainter.SIZE, BufferedImage.TYPE_INT_RGB);
        java.awt.Graphics graphics = image.getGraphics();
        graphics.setColor(new java.awt.Color(0xD9C299));
        graphics.fillRect(0, 0, image.getWidth(), image.getHeight());
        long time = System.nanoTime();
        for (int i = 0; i < across; i++) {
            for (int j = 0; j < across; j++) {
                int regionX = Math.floorDiv(x, 512) + i - across / 2;
                int regionZ = Math.floorDiv(z, 512) + j - across / 2;
                int[] pixels = MapPainter.reveal(MapPainter.paint(Terrain.of(seed), regionX, regionZ), chart, regionX, regionZ);
                BufferedImage tile = new BufferedImage(MapPainter.SIZE, MapPainter.SIZE, BufferedImage.TYPE_INT_ARGB);
                tile.setRGB(0, 0, MapPainter.SIZE, MapPainter.SIZE, pixels, 0, MapPainter.SIZE);
                graphics.drawImage(tile, i * MapPainter.SIZE, j * MapPainter.SIZE, null);
            }
        }
        System.out.println((System.nanoTime() - time) / 1000000 / across / across + " ms for each region");
        return image;
    }

    private static BufferedImage map(Skerries land, int x, int z, int size) {
        int pixels = 1000;
        BufferedImage image = new BufferedImage(pixels, pixels, BufferedImage.TYPE_INT_RGB);
        double step = (double) size / pixels;
        for (int j = 0; j < pixels; j++) {
            for (int i = 0; i < pixels; i++) {
                int worldX = (int) (x + (i - pixels / 2) * step);
                int worldZ = (int) (z + (j - pixels / 2) * step);
                strata.fill(worldX, worldZ, BLOCKS);
                image.setRGB(i, j, color(land, worldX, Skerries.MAX_Y, worldZ, light(land, worldX, worldZ)));
            }
        }
        return image;
    }

    /** Walks one ray for each column of the picture and draws whatever sticks out above what was drawn before it. */
    private static BufferedImage view(Skerries land, int x, int z, int eye, double heading) {
        int width = 1100;
        int height = 620;
        int far = 620;
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        for (int i = 0; i < width; i++) {
            double turn = Math.atan((i - width / 2.0) / (width / 2.0) * 0.8);
            for (int j = 0; j < height; j++) {
                double down = (double) j / height;
                image.setRGB(i, j, pack(120 + 110 * down, 158 + 70 * down, 214 + 20 * down));
            }
            int lowest = height;
            for (double distance = 2; distance < far; distance += distance < 160 ? 0.5 : 1) {
                int worldX = (int) Math.floor(x + Math.cos(heading + turn) * distance);
                int worldZ = (int) Math.floor(z + Math.sin(heading + turn) * distance);
                double top = Math.max(SEA, Math.ceil(land.column(worldX, worldZ).height()));
                int y = (int) (height * 0.52 - (top - eye) / (distance * Math.cos(turn)) * (width / 2.0) / 0.8);
                if (y < lowest) {
                    double light = light(land, worldX, worldZ);
                    double fog = Math.min(1, Math.pow(distance / far, 2.2));
                    strata.fill(worldX, worldZ, BLOCKS);
                    for (int j = Math.max(0, y); j < lowest; j++) {
                        int blockY = (int) Math.floor(eye + (height * 0.52 - j) * distance * Math.cos(turn) * 0.8 / (width / 2.0));
                        int c = color(land, worldX, blockY, worldZ, blockY >= top - 1 ? light : light * 0.82);
                        image.setRGB(i, j, pack((c >> 16 & 255) * (1 - fog) + 214 * fog, (c >> 8 & 255) * (1 - fog) + 212 * fog,
                                (c & 255) * (1 - fog) + 224 * fog));
                    }
                    lowest = Math.max(0, y);
                }
            }
        }
        return image;
    }
}
