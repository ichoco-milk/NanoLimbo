package ua.nanit.limbo.text;

import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

/**
 * A text color: one of the 16 named legacy colors or any RGB color (1.16+ clients).
 */
public record TextColor(int rgb, @Nullable String name, char legacyCode) {

    public static final TextColor BLACK = named(0x000000, "black", '0');
    public static final TextColor DARK_BLUE = named(0x0000AA, "dark_blue", '1');
    public static final TextColor DARK_GREEN = named(0x00AA00, "dark_green", '2');
    public static final TextColor DARK_AQUA = named(0x00AAAA, "dark_aqua", '3');
    public static final TextColor DARK_RED = named(0xAA0000, "dark_red", '4');
    public static final TextColor DARK_PURPLE = named(0xAA00AA, "dark_purple", '5');
    public static final TextColor GOLD = named(0xFFAA00, "gold", '6');
    public static final TextColor GRAY = named(0xAAAAAA, "gray", '7');
    public static final TextColor DARK_GRAY = named(0x555555, "dark_gray", '8');
    public static final TextColor BLUE = named(0x5555FF, "blue", '9');
    public static final TextColor GREEN = named(0x55FF55, "green", 'a');
    public static final TextColor AQUA = named(0x55FFFF, "aqua", 'b');
    public static final TextColor RED = named(0xFF5555, "red", 'c');
    public static final TextColor LIGHT_PURPLE = named(0xFF55FF, "light_purple", 'd');
    public static final TextColor YELLOW = named(0xFFFF55, "yellow", 'e');
    public static final TextColor WHITE = named(0xFFFFFF, "white", 'f');

    private static final TextColor[] NAMED = {
            BLACK, DARK_BLUE, DARK_GREEN, DARK_AQUA, DARK_RED, DARK_PURPLE, GOLD, GRAY,
            DARK_GRAY, BLUE, GREEN, AQUA, RED, LIGHT_PURPLE, YELLOW, WHITE
    };

    private static TextColor named(int rgb, String name, char code) {
        return new TextColor(rgb, name, code);
    }

    @NonNull
    public static TextColor rgb(int rgb) {
        int value = rgb & 0xFFFFFF;
        for (TextColor color : NAMED) {
            if (color.rgb == value) {
                return color;
            }
        }
        return new TextColor(value, null, '\0');
    }

    /**
     * Named color for a legacy code (0-9, a-f), or null if it isn't a color code
     */
    @Nullable
    public static TextColor byLegacyCode(char code) {
        char lower = Character.toLowerCase(code);
        for (TextColor color : NAMED) {
            if (color.legacyCode == lower) {
                return color;
            }
        }
        return null;
    }

    public boolean isNamed() {
        return name != null;
    }

    /**
     * Value for the "color" field: the name, or "#RRGGBB" for RGB colors
     */
    @NonNull
    public String serialized() {
        return name != null ? name : String.format("#%06X", rgb);
    }

    /**
     * The closest named color, for clients without RGB support (before 1.16)
     */
    @NonNull
    public TextColor nearestNamed() {
        if (isNamed()) {
            return this;
        }
        float[] hsv = hsv(rgb);
        TextColor best = WHITE;
        float bestDistance = Float.MAX_VALUE;
        for (TextColor color : NAMED) {
            float distance = distance(hsv, hsv(color.rgb));
            if (distance < bestDistance) {
                bestDistance = distance;
                best = color;
            }
        }
        return best;
    }

    // Same metric Adventure uses: hue weighted 3x and wrapping around the color wheel
    private static float distance(float[] a, float[] b) {
        float hue = Math.abs(a[0] - b[0]);
        float hueDistance = 3 * Math.min(hue, 1F - hue);
        float saturation = a[1] - b[1];
        float value = a[2] - b[2];
        return hueDistance * hueDistance + saturation * saturation + value * value;
    }

    private static float[] hsv(int rgb) {
        float r = ((rgb >> 16) & 0xFF) / 255F;
        float g = ((rgb >> 8) & 0xFF) / 255F;
        float b = (rgb & 0xFF) / 255F;
        float max = Math.max(r, Math.max(g, b));
        float min = Math.min(r, Math.min(g, b));
        float delta = max - min;

        float hue;
        if (delta == 0) {
            hue = 0;
        } else if (max == r) {
            hue = ((g - b) / delta) % 6;
        } else if (max == g) {
            hue = (b - r) / delta + 2;
        } else {
            hue = (r - g) / delta + 4;
        }
        hue /= 6;
        if (hue < 0) {
            hue += 1;
        }
        float saturation = max == 0 ? 0 : delta / max;
        return new float[]{hue, saturation, max};
    }
}
