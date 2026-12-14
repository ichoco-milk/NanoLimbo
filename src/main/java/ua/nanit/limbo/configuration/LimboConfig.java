package ua.nanit.limbo.configuration;

import lombok.Getter;
import ua.nanit.limbo.text.Text;
import ua.nanit.limbo.logger.Log;
import ua.nanit.limbo.server.TransportType;
import ua.nanit.limbo.server.data.BossBar;
import ua.nanit.limbo.server.data.InfoForwarding;
import ua.nanit.limbo.server.data.PingData;
import ua.nanit.limbo.server.data.Title;
import ua.nanit.limbo.util.MapColorUtils;
import ua.nanit.limbo.world.DimensionType;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;

@Getter
public final class LimboConfig {
    private static final String EXTERNAL_FILE_PREFIX = "@";
    private static final Pattern MINI_MESSAGE_TAG = Pattern.compile("<(/?[a-z_]+|#[0-9a-fA-F]{6})(:[^<>]*)?>");

    private SocketAddress address;
    private int maxPlayers;
    private PingData pingData;

    private DimensionType dimensionType;
    private int gameMode;
    private boolean secureProfile;

    private boolean useBrandName;
    private boolean useJoinMessage;
    private boolean useBossBar;
    private boolean useTitle;
    private boolean usePlayerList;
    private boolean useHeaderAndFooter;

    private Text brandName;
    private Text joinMessage;
    private BossBar bossBar;
    private Title title;

    private boolean useActionBar;
    private Text actionBar;

    private String playerListUsername;
    private Text playerListHeader;
    private Text playerListFooter;

    private boolean useMap;
    private int mapId;
    private BufferedImage mapImage;
    private boolean mapLookDown;
    private float mapPitch;

    private InfoForwarding infoForwarding;
    private long readTimeout;
    private Log.Level debugLevel;
    private boolean logPlayersIp;

    private TransportType transportType;
    private int bossGroupSize;
    private int workerGroupSize;

    private boolean useTrafficLimits;
    private int maxPacketSize;
    private double interval;
    private double maxPacketRate;
    private double maxPacketBytesRate;

    public void load(final Path path) {
        final ConfigSection config = loadSection(path);
        final Path root = path.toAbsolutePath().getParent();

        maxPlayers = config.getInt("maxPlayers", 100);
        dimensionType = config.getEnum("dimension", DimensionType.END);
        gameMode = config.getInt("gameMode", 3);
        secureProfile = config.getBoolean("secureProfile", false);
        readTimeout = config.getLong("readTimeout", 30000);
        logPlayersIp = config.getBoolean("logPlayersIp", true);
        debugLevel = config.getEnum("minLogLevel", Log.Level.INFO);

        address = loadAddress(config.getSection("bind"));
        pingData = loadPingData(config.getSection("ping"));

        final ConfigSection playerList = config.getSection("playerList");
        usePlayerList = playerList.getBoolean("enable");
        playerListUsername = playerList.getString("username", "NanoLimbo");

        final ConfigSection headerAndFooter = config.getSection("headerAndFooter");
        useHeaderAndFooter = headerAndFooter.getBoolean("enable");
        if (useHeaderAndFooter) {
            playerListHeader = getComponent(headerAndFooter, "header");
            playerListFooter = getComponent(headerAndFooter, "footer");
        }

        final ConfigSection brand = config.getSection("brandName");
        useBrandName = brand.getBoolean("enable");
        if (useBrandName) {
            brandName = getComponent(brand, "content");
        }

        final ConfigSection join = config.getSection("joinMessage");
        useJoinMessage = join.getBoolean("enable");
        if (useJoinMessage) {
            joinMessage = getComponent(join, "text");
        }

        final ConfigSection bossBarSection = config.getSection("bossBar");
        useBossBar = bossBarSection.getBoolean("enable");
        if (useBossBar) {
            bossBar = loadBossBar(bossBarSection);
        }

        final ConfigSection actionBarSection = config.getSection("actionBar");
        useActionBar = actionBarSection.getBoolean("enable", false);
        if (useActionBar) {
            actionBar = getComponent(actionBarSection, "text");
        }

        final ConfigSection titleSection = config.getSection("title");
        useTitle = titleSection.getBoolean("enable");
        if (useTitle) {
            title = loadTitle(titleSection);
        }

        final ConfigSection mapSection = config.getSection("map");
        useMap = mapSection.getBoolean("enable", false);
        if (useMap) {
            mapId = mapSection.getInt("mapId", 0);
            mapImage = loadMapImage(mapSection, root);
            mapLookDown = mapSection.getBoolean("lookDown", true);
            mapPitch = Math.max(-90F, Math.min(90F, mapSection.getFloat("pitch", 90F)));
            useMap = mapImage != null;
        }

        infoForwarding = loadInfoForwarding(config.getSection("infoForwarding"), root);

        final ConfigSection netty = config.getSection("netty");
        transportType = netty.getEnum("transportType", TransportType.EPOLL);
        final ConfigSection threads = netty.getSection("threads");
        bossGroupSize = threads.getInt("bossGroup", 1);
        workerGroupSize = threads.getInt("workerGroup", 4);

        final ConfigSection traffic = config.getSection("traffic");
        useTrafficLimits = traffic.getBoolean("enable", false);
        maxPacketSize = traffic.getInt("maxPacketSize", -1);
        interval = traffic.getDouble("interval", -1.0);
        maxPacketRate = traffic.getDouble("maxPacketRate", -1.0);
        maxPacketBytesRate = traffic.getDouble("maxPacketBytesRate", -1.0);
    }

    /**
     * Drops data only needed to build the cached packets
     */
    public void releaseStartupData() {
        mapImage = null;
    }

    private ConfigSection loadSection(final Path path) {
        try {
            if (!Files.exists(path)) {
                copyDefault(path);
            }
            final byte[] bytes = Files.readAllBytes(path);
            return new IniParser().parse(bytes);
        } catch (IOException e) {
            Log.error("Error on load " + path + " using default config", e);
            return ConfigSection.EMPTY;
        }
    }

    private void copyDefault(final Path path) throws IOException {
        try (InputStream stream = getClass().getResourceAsStream("/settings.ini")) {
            if (stream == null) {
                throw new IOException("Cannot find settings resource file");
            }
            Files.copy(stream, path);
        }
    }

    private static SocketAddress loadAddress(final ConfigSection bind) {
        final String ip = bind.getString("ip", "");
        final int port = bind.getInt("port", 65535);
        return ip.isEmpty() ? new InetSocketAddress(port) : new InetSocketAddress(ip, port);
    }

    private static PingData loadPingData(final ConfigSection ping) {
        final PingData data = new PingData();
        data.setDescription(getComponent(ping, "description"));
        data.setVersion(getComponent(ping, "version"));
        data.setProtocol(ping.getInt("protocol", -1));
        return data;
    }

    private static BossBar loadBossBar(final ConfigSection section) {
        final BossBar bar = new BossBar();
        bar.setText(getComponent(section, "text"));
        bar.setHealth(section.getFloat("health", 1.0F));
        if (bar.getHealth() < 0 || bar.getHealth() > 1) {
            throw new IllegalArgumentException("BossBar health value must be between 0.0 and 1.0");
        }
        bar.setColor(section.getEnum("color", BossBar.Color.BLUE));
        bar.setDivision(section.getEnum("division", BossBar.Division.SOLID));
        return bar;
    }

    private static Title loadTitle(final ConfigSection section) {
        final Title t = new Title();
        t.setTitle(getComponent(section, "title"));
        t.setSubtitle(getComponent(section, "subtitle"));
        t.setFadeIn(section.getInt("fadeIn", 10));
        t.setStay(section.getInt("stay", 100));
        t.setFadeOut(section.getInt("fadeOut", 10));
        return t;
    }

    private static BufferedImage loadMapImage(final ConfigSection section, final Path root) {
        final Path path = root.resolve(section.getString("image", "map.png"));
        try {
            final BufferedImage image = ImageIO.read(path.toFile());
            if (image == null) {
                Log.error("Unsupported map image format: %s. Map disabled", path.toAbsolutePath());
                return null;
            }
            return MapColorUtils.fitToMap(image, 128, section.getBoolean("smooth", false));
        } catch (IOException e) {
            Log.error("Cannot read map image " + path.toAbsolutePath() + ". Map disabled", e);
            return null;
        }
    }

    private static InfoForwarding loadInfoForwarding(final ConfigSection section, final Path root) {
        final InfoForwarding forwarding = new InfoForwarding();
        forwarding.setType(section.getEnum("type", InfoForwarding.Type.NONE));

        if (forwarding.isModern()) {
            forwarding.setSecretKey(resolveSecret(section.getString("secret", ""), root));
        } else if (forwarding.isBungeeGuard()) {
            forwarding.setTokens(resolveTokens(section, root));
        }
        return forwarding;
    }

    private static byte[] resolveSecret(final String raw, final Path root) {
        if (!raw.startsWith(EXTERNAL_FILE_PREFIX)) {
            return raw.getBytes(StandardCharsets.UTF_8);
        }
        final Path path = root.resolve(raw.substring(EXTERNAL_FILE_PREFIX.length()));
        try {
            return Files.readString(path, StandardCharsets.UTF_8).trim().getBytes(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalArgumentException("Cannot read external secret file: " + path.toAbsolutePath(), e);
        }
    }

    private static List<String> resolveTokens(final ConfigSection section, final Path root) {
        final Object value = section.get("tokens");

        if (value instanceof List<?> entries) {
            final List<String> resolved = new ArrayList<>(entries.size());
            for (final Object entry : entries) {
                if (!(entry instanceof String token)) continue;
                if (token.startsWith(EXTERNAL_FILE_PREFIX)) {
                    resolved.addAll(readLines(token, root));
                } else {
                    resolved.add(token);
                }
            }
            return resolved;
        }

        if (value instanceof String token && token.startsWith(EXTERNAL_FILE_PREFIX)) {
            return readLines(token, root);
        }
        return new ArrayList<>();
    }

    private static List<String> readLines(final String entry, final Path root) {
        final Path path = root.resolve(entry.substring(EXTERNAL_FILE_PREFIX.length()));
        try {
            final List<String> lines = new ArrayList<>();
            for (final String line : Files.readAllLines(path, StandardCharsets.UTF_8)) {
                final String trimmed = line.trim();
                if (!trimmed.isEmpty() && !trimmed.startsWith("#")) {
                    lines.add(trimmed);
                }
            }
            return lines;
        } catch (IOException e) {
            throw new IllegalArgumentException("Cannot read external tokens file: " + path.toAbsolutePath(), e);
        }
    }

    private static Text getComponent(final ConfigSection section, final String key) {
        final Object value = section.get(key);
        if (value == null) {
            return Text.empty();
        }
        final String text = value.toString();
        if (MINI_MESSAGE_TAG.matcher(text).find()) {
            Log.warning("Config value '%s' looks like MiniMessage, which is no longer supported. "
                    + "Use legacy codes instead, e.g. &a&lText or &#RRGGBB", key);
        }
        return Text.legacy(text);
    }
}
