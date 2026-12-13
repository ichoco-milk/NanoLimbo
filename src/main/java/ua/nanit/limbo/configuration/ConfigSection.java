package ua.nanit.limbo.configuration;

import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;

@RequiredArgsConstructor
public class ConfigSection {
    public static final ConfigSection EMPTY = new ConfigSection(Map.of());

    private final @NonNull Map<String, Object> map;

    public @Nullable Object get(String key) {
        return map.get(key);
    }

    public @Nullable String getString(final String key) {
        final Object value = get(key);
        return value instanceof String str ? str : null;
    }

    public @NotNull String getString(final String key, final @NotNull String defaultValue) {
        final Object value = get(key);
        return value instanceof String str ? str : defaultValue;
    }

    public boolean getBoolean(final String key) {
        return getBoolean(key, false);
    }

    public boolean getBoolean(final @NotNull String key, final boolean defaultValue) {
        return get(key) instanceof Boolean bool ? bool : defaultValue;
    }

    public int getInt(final @NotNull String key, final int defaultValue) {
        return get(key) instanceof Number number ? number.intValue() : defaultValue;
    }

    public double getDouble(final @NotNull String key, final double defaultValue) {
        return get(key) instanceof Number number ? number.doubleValue() : defaultValue;
    }

    public float getFloat(final @NotNull String key, final float defaultValue) {
        return get(key) instanceof Number number ? number.floatValue() : defaultValue;
    }

    public long getLong(final @NotNull String key, final long defaultValue) {
        return get(key) instanceof Number number ? number.longValue() : defaultValue;
    }

    @SuppressWarnings("unchecked")
    public @NotNull <T> List<T> getList(final @NotNull String key, final Class<T> clazz) {
        final Object value = get(key);

        if (!(value instanceof Collection<?> collection)) {
            return Collections.emptyList();
        }

        collection.removeIf(next -> next == null || !next.getClass().equals(clazz));
        return (List<T>) collection;
    }

    public @NotNull List<String> getStringList(final @NotNull String key) {
        return getList(key, String.class);
    }

    @SuppressWarnings("unchecked")
    public @NotNull ConfigSection getSection(final @NotNull String key) {
        final Object value = map.get(key);
        if (value instanceof Map) {
            return new ConfigSection((Map<String, Object>) value);
        }
        if (value instanceof ConfigSection section) {
            return section;
        }
        return EMPTY;
    }

    public @NotNull <T extends Enum<T>> T getEnum(final @NotNull String key, final @NotNull T defaultValue) {
        // getDeclaringClass: constants with a body (e.g. TransportType) are anonymous subclasses
        final T object = getEnum(key, defaultValue.getDeclaringClass());
        return object != null ? object : defaultValue;
    }

    public @Nullable <T extends Enum<T>> T getEnum(final @NotNull String key, final @NotNull Class<T> enumType) {
        final Object value = map.get(key);
        if (value == null) return null;
        if (enumType.isInstance(value)) return enumType.cast(value);

        final String name = value.toString()
                .toUpperCase(Locale.ROOT)
                .replace(' ', '_')
                .replace('-', '_');

        for (T enumConstant : enumType.getEnumConstants()) {
            if (enumConstant.name().equals(name)) {
                return enumConstant;
            }
        }
        return null;
    }
}
