package ua.nanit.limbo.util;

import lombok.NonNull;
import lombok.experimental.UtilityClass;
import ua.nanit.limbo.protocol.registry.Version;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

/**
 * Converts images to Minecraft map color indexes.
 * Each base color has 4 shades, so the map byte is {@code base * 4 + shade}.
 */
@UtilityClass
public class MapColorUtils {

    private static final int[] SHADES = {180, 220, 255, 135};

    // Base colors, index = base color id. Index 0 is transparent.
    private static final int[] BASE_COLORS = {
            0x000000, 0x7FB238, 0xF7E9A3, 0xC7C7C7, 0xFF0000, 0xA0A0FF, 0xA7A7A7, 0x007C00,
            0xFFFFFF, 0xA4A8B8, 0x976D4D, 0x707070, 0x4040FF, 0x8F7748, 0xFFFCF5, 0xD87F33,
            0xB24CD8, 0x6699D8, 0xE5E533, 0x7FCC19, 0xF27FA5, 0x4C4C4C, 0x999999, 0x4C7F99,
            0x7F3FB2, 0x334CB2, 0x664C33, 0x667F33, 0x993333, 0x191919, 0xFAEE4D, 0x5CDBD5,
            0x4A80FF, 0x00D93A, 0x815631, 0x700200,
            // 1.12+
            0xD1B1A1, 0x9F5224, 0x95576C, 0x706C8A, 0xBA8524, 0x677535, 0xA04D4E, 0x392923,
            0x876B62, 0x575C5C, 0x7A4958, 0x4C3E5C, 0x4C3223, 0x4C522A, 0x8E3C2E, 0x251610,
            // 1.16+
            0xBD3031, 0x943F61, 0x5C191D, 0x167E86, 0x3A8E8C, 0x562C3E, 0x14B485,
            // 1.17+
            0x646464, 0xD8AF93, 0x7FA796
    };

    /**
     * Number of base colors the given client version knows
     */
    public static int baseColorCount(@NonNull Version version) {
        if (version.moreOrEqual(Version.V1_17)) return 62;
        if (version.moreOrEqual(Version.V1_16)) return 59;
        if (version.moreOrEqual(Version.V1_12)) return 52;
        return 36;
    }

    /**
     * Scales the image to fit a map (keeping aspect ratio, centered, transparent padding)
     */
    @NonNull
    public static BufferedImage fitToMap(@NonNull BufferedImage source, int size, boolean smooth) {
        BufferedImage result = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        double ratio = Math.min((double) size / source.getWidth(), (double) size / source.getHeight());
        int width = Math.max(1, (int) Math.round(source.getWidth() * ratio));
        int height = Math.max(1, (int) Math.round(source.getHeight() * ratio));
        int x = (size - width) / 2;
        int y = (size - height) / 2;

        Graphics2D graphics = result.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, smooth
                    ? RenderingHints.VALUE_INTERPOLATION_BICUBIC
                    : RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            graphics.drawImage(source, x, y, width, height, null);
        } finally {
            graphics.dispose();
        }
        return result;
    }

    /**
     * Converts a size x size image to map colors using the palette of the given base color count
     */
    @NonNull
    public static byte[] toMapColors(@NonNull BufferedImage image, int baseColors) {
        int width = image.getWidth();
        int height = image.getHeight();
        byte[] colors = new byte[width * height];

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int argb = image.getRGB(x, y);
                colors[y * width + x] = ((argb >>> 24) < 128) ? 0 : (byte) nearest(argb, baseColors);
            }
        }
        return colors;
    }

    private static int nearest(int rgb, int baseColors) {
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;

        int best = 0;
        double bestDistance = Double.MAX_VALUE;

        for (int base = 1; base < baseColors; base++) {
            int color = BASE_COLORS[base];
            for (int shade = 0; shade < SHADES.length; shade++) {
                int m = SHADES[shade];
                int cr = ((color >> 16) & 0xFF) * m / 255;
                int cg = ((color >> 8) & 0xFF) * m / 255;
                int cb = (color & 0xFF) * m / 255;

                double distance = distance(r, g, b, cr, cg, cb);
                if (distance < bestDistance) {
                    bestDistance = distance;
                    best = base * 4 + shade;
                }
            }
        }
        return best;
    }

    // "Redmean" weighted RGB distance, closer to human perception than plain euclidean
    private static double distance(int r1, int g1, int b1, int r2, int g2, int b2) {
        double rMean = (r1 + r2) / 2.0;
        int dr = r1 - r2;
        int dg = g1 - g2;
        int db = b1 - b2;
        return (2 + rMean / 256) * dr * dr + 4 * dg * dg + (2 + (255 - rMean) / 256) * db * db;
    }
}
