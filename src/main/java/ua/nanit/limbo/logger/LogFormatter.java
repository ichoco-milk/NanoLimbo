package ua.nanit.limbo.logger;

import java.util.TimeZone;

public final class LogFormatter {
    private static final TimeZone TIME_ZONE = TimeZone.getDefault();
    private static volatile String cachedTime = "";
    private static volatile long lastLocalSecond;

    public static String formatTime(final long millis) {
        final long localSeconds = Math.floorDiv(millis + TIME_ZONE.getOffset(millis), 1000L);
        if (localSeconds == lastLocalSecond) {
            return cachedTime;
        }

        final char[] timeBuf = new char[8];
        final long currentDaySeconds = Math.floorMod(localSeconds, 86400L);

        writePadded(timeBuf, 0, currentDaySeconds / 3600L); // HH
        timeBuf[2] = ':';
        writePadded(timeBuf, 3, (currentDaySeconds % 3600L) / 60L); // mm
        timeBuf[5] = ':';
        writePadded(timeBuf, 6, currentDaySeconds % 60L); // ss

        lastLocalSecond = localSeconds;
        cachedTime = new String(timeBuf);
        return cachedTime;
    }

    private static void writePadded(final char[] buf, final int offset, long value) {
        for (int i = offset + 2 - 1; i >= offset; i--) {
            buf[i] = (char) ('0' + (value % 10));
            value /= 10;
        }
    }
}
