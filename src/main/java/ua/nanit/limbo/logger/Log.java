/*
 * Copyright (C) 2020 Nan1t
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package ua.nanit.limbo.logger;

import lombok.NonNull;
import lombok.experimental.UtilityClass;
import org.jetbrains.annotations.Nullable;

import java.io.PrintStream;

@UtilityClass
public class Log {

    public enum Level {
        DEBUG,
        INFO,
        WARN,
        ERROR
    }

    public static Level minLevel = Level.INFO;

    private static final String DEBUG_PREFIX = "\u001B[32m[DEBUG ";
    private static final String INFO_PREFIX = "\u001B[34m[INFO ";
    private static final String WARNING_PREFIX = "\u001B[33m[WARN ";
    private static final String ERROR_PREFIX = "\u001B[31m[ERROR ";

    private static final PrintStream OUT = System.out;

    public static boolean canUse(final Level logLevel) {
        return logLevel.ordinal() >= minLevel.ordinal();
    }

    private static void prefix(final String prefix) {
        OUT.print(prefix);
        OUT.print(LogFormatter.formatTime(System.currentTimeMillis()));
        OUT.print("] ");
    }

    public static void info(@NonNull Object msg, @Nullable Object... args) {
        if (canUse(Level.INFO)) {
            prefix(INFO_PREFIX);
            printReset();
            OUT.printf(msg.toString(), args);
            printNewLine();
        }
    }

    public static void debug(@NonNull Object msg, @Nullable Object... args) {
        if (canUse(Level.DEBUG)) {
            prefix(DEBUG_PREFIX);
            printReset();
            OUT.printf(msg.toString(), args);
            printNewLine();
        }
    }

    public static void warning(@NonNull Object msg, @Nullable Object... args) {
        if (canUse(Level.WARN)) {
            prefix(WARNING_PREFIX);
            printReset();
            OUT.printf(msg.toString(), args);
            printNewLine();
        }
    }

    public static void warning(@NonNull Object msg, @NonNull Throwable t, @Nullable Object... args) {
        if (canUse(Level.WARN)) {
            prefix(WARNING_PREFIX);
            OUT.printf(msg.toString(), args);
            printReset();
            t.printStackTrace(System.err);
            printNewLine();
        }
    }

    public static void error(@NonNull Object msg, @Nullable Object... args) {
        if (canUse(Level.ERROR)) {
            prefix(ERROR_PREFIX);
            OUT.printf(msg.toString(), args);
            printReset();
            printNewLine();
        }
    }

    public static void error(@NonNull Object msg, @NonNull Throwable t, @Nullable Object... args) {
        if (canUse(Level.ERROR)) {
            prefix(ERROR_PREFIX);
            OUT.printf(msg.toString(), args);
            t.printStackTrace(System.err);
            printReset();
            printNewLine();
        }
    }

    public static void printReset() {
        OUT.print("\u001B[0m");
    }

    public static void printNewLine() {
        OUT.println();
    }
}
