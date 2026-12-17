import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.netty.buffer.PooledByteBufAllocator;
import net.rsprox.cache.api.CacheProvider;
import net.rsprox.proxy.ProxyService;
import net.rsprox.proxy.binary.BinaryHeader;
import net.rsprox.proxy.target.ProxyTarget;
import net.rsprox.proxy.target.ProxyTargetConfig;
import net.rsprox.shared.SessionMonitor;
import net.rsprox.shared.property.RootProperty;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Starts RuneLite (through RSProx 1.0.6, without its window) against a friend's tsps server
 * somewhere else on the internet. Starts no server of its own.
 *
 * The host comes from server-host.txt and the server's public login key from gateway-modulus.txt,
 * both beside the start script. RSProx wants a jav_config and a world list over http; this serves
 * the two files in config/ to RSProx on 127.0.0.1 (this PC only) with the host filled in, so the
 * only thing fetched from the server is the game itself, on one port.
 *
 * Usage: java -cp "rsprox/lib/*;launch/classes" FriendLaunch [--check]
 *   --check  read the settings, serve the two files, print them and stop (opens nothing).
 */
public final class FriendLaunch {
    private static final String TARGET = "tsps";
    private static final int DEFAULT_GAME_PORT = 43595;
    private static final String PLACEHOLDER = "PUT-THE-HOST-HERE";
    private static final Pattern HOST = Pattern.compile("^[A-Za-z0-9.-]+$");
    private static final Pattern HEX = Pattern.compile("^[0-9a-fA-F]{200,600}$");

    public static void main(String[] args) throws Exception {
        boolean check = args.length > 0 && args[0].equals("--check");
        Path base = Path.of(System.getProperty("tsps.dir", "")).toAbsolutePath();

        String address = firstLine(base.resolve("server-host.txt"));
        if (address == null || address.equalsIgnoreCase(PLACEHOLDER)) {
            fail("server-host.txt has no host yet. Open it in Notepad and put the address you were given on its own line.");
        }
        String host = address;
        int gamePort = DEFAULT_GAME_PORT;
        int colon = address.lastIndexOf(':');
        if (colon > 0) {
            host = address.substring(0, colon);
            try {
                gamePort = Integer.parseInt(address.substring(colon + 1));
            } catch (NumberFormatException e) {
                fail("server-host.txt: \"" + address + "\" should be a host, or host:port.");
            }
        }
        if (!HOST.matcher(host).matches() || gamePort < 1 || gamePort > 65535) {
            fail("server-host.txt: \"" + address + "\" should be a host name or IP address (no http://, no spaces), or host:port.");
        }
        String modulus = firstLine(base.resolve("gateway-modulus.txt"));
        if (modulus == null || !HEX.matcher(modulus).matches()) {
            fail("gateway-modulus.txt is missing or damaged. Ask for the bundle again.");
        }

        byte[] worldList = worldListFor(Files.readAllBytes(base.resolve("config/worldlist.ws")), host);
        String javConfigTemplate = Files.readString(base.resolve("config/jav_config.ws"), StandardCharsets.ISO_8859_1);

        // Only this PC can reach it: RSProx reads the two files from here.
        HttpServer http = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 8);
        int httpPort = http.getAddress().getPort();
        String origin = "http://127.0.0.1:" + httpPort;
        byte[] javConfig = javConfigFor(javConfigTemplate, host, origin + "/gateway/worldlist.ws").getBytes(StandardCharsets.ISO_8859_1);
        http.createContext("/gateway/jav_config.ws", exchange -> respond(exchange, "text/plain; charset=iso-8859-1", javConfig));
        http.createContext("/gateway/worldlist.ws", exchange -> respond(exchange, "application/octet-stream", worldList));
        http.start();

        Path rsproxHome = Path.of(System.getProperty("user.home"), ".rsprox");
        Files.createDirectories(rsproxHome);
        String yaml = "config:\n"
            + "  - name: " + TARGET + "\n"
            + "    jav_config_url: " + origin + "/gateway/jav_config.ws\n"
            + "    revision: 243.1\n"
            + "    game_server_port: " + gamePort + "\n"
            + "    modulus: " + modulus + "\n";
        Files.writeString(rsproxHome.resolve("proxy-targets.yaml"), yaml, StandardCharsets.US_ASCII);
        System.out.println("[friend-launch] server " + host + ", game port " + gamePort);
        System.out.println("[friend-launch] RuneLite's files for this server are kept in " + System.getProperty("user.home"));

        if (check) {
            HttpClient client = HttpClient.newHttpClient();
            for (String path : new String[] {"/gateway/jav_config.ws", "/gateway/worldlist.ws"}) {
                HttpResponse<byte[]> response = client.send(
                    HttpRequest.newBuilder(URI.create(origin + path)).build(), HttpResponse.BodyHandlers.ofByteArray());
                System.out.println("[check] " + path + " -> " + response.statusCode() + ", " + response.body().length + " bytes");
                if (path.endsWith("jav_config.ws")) System.out.println(new String(response.body(), StandardCharsets.ISO_8859_1));
                else System.out.println("[check] world list hex " + hex(response.body()));
            }
            System.out.println("[check] proxy-targets.yaml:\n" + yaml.replace(modulus, modulus.substring(0, 8) + "..."));
            http.stop(0);
            System.exit(0);
        }

        ProxyService service = new ProxyService(PooledByteBufAllocator.DEFAULT);
        service.start(null, null, (percentage, action, subAction, progress) -> { });
        List<ProxyTargetConfig> targets = service.getProxyTargets();
        int index = -1;
        for (int i = 0; i < targets.size(); i++) {
            if (targets.get(i).getName().equalsIgnoreCase(TARGET)) {
                index = i;
                break;
            }
        }
        if (index < 0) fail("RSProx did not load its target (proxy-targets.yaml).");
        service.setSelectedProxyTarget(index);

        int port = service.allocatePort();
        ProxyTarget target = service.initializeHttpServer(port);
        System.out.println("[friend-launch] starting RuneLite (the first start downloads RuneLite and the game files: a few minutes)");
        java.time.Instant launchedAt = java.time.Instant.now().minusSeconds(1);
        service.launchRuneLiteClient(new QuietMonitor(), null, port, target);

        // Wait for every child process (the RuneLite launcher and the client it starts) to exit.
        Thread.sleep(5000);
        // RSProx 1.0.6 no longer starts RuneLite as our child: also wait on the processes RSProx
        // tracks itself (its `processes` map), or it would be shut down, client and all, at once.
        while (ProcessHandle.current().descendants().anyMatch(ProcessHandle::isAlive) || rsproxClientAlive(service) || newJavaAlive(launchedAt)) {
            Thread.sleep(1000);
        }
        System.out.println("[friend-launch] RuneLite closed");
        http.stop(0);
        service.safeShutdown();
        System.exit(0);
    }

    /** The first line that isn't blank or a # comment, trimmed; null when there is none. */
    static String firstLine(Path file) throws IOException {
        if (!Files.exists(file)) return null;
        for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            String text = line.replace("﻿", "").trim();
            if (!text.isEmpty() && !text.startsWith("#")) return text;
        }
        return null;
    }

    /** The jav_config with its codebase and world list (param 17) pointed at the server and this PC. */
    static String javConfigFor(String template, String host, String worldListUrl) {
        StringBuilder out = new StringBuilder();
        for (String line : template.split("\n", -1)) {
            String text = line.endsWith("\r") ? line.substring(0, line.length() - 1) : line;
            if (text.startsWith("codebase=")) text = "codebase=http://" + host + "/";
            else if (text.startsWith("param=17=")) text = "param=17=" + worldListUrl;
            out.append(text).append('\n');
        }
        out.setLength(out.length() - 1);
        return out.toString();
    }

    /**
     * The world list with every world's host replaced: `u32 length, u16 count`, then per world
     * `u16 id, u32 flags, host\0, activity\0, u8 location, u16 population`.
     */
    static byte[] worldListFor(byte[] template, String host) throws IOException {
        ByteBuffer in = ByteBuffer.wrap(template);
        in.getInt();
        int count = in.getShort() & 0xFFFF;
        ByteArrayOutputStream worlds = new ByteArrayOutputStream();
        for (int i = 0; i < count; i++) {
            byte[] head = new byte[6];
            in.get(head);
            worlds.write(head);
            readString(in);
            worlds.write(host.getBytes(StandardCharsets.ISO_8859_1));
            worlds.write(0);
            worlds.write(readString(in));
            worlds.write(0);
            byte[] tail = new byte[3];
            in.get(tail);
            worlds.write(tail);
        }
        ByteBuffer out = ByteBuffer.allocate(6 + worlds.size());
        out.putInt(2 + worlds.size());
        out.putShort((short) count);
        out.put(worlds.toByteArray());
        return out.array();
    }

    private static byte[] readString(ByteBuffer in) {
        ByteArrayOutputStream text = new ByteArrayOutputStream();
        for (byte b = in.get(); b != 0; b = in.get()) text.write(b);
        return text.toByteArray();
    }

    private static void respond(HttpExchange exchange, String type, byte[] body) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", type);
        exchange.sendResponseHeaders(200, body.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(body);
        }
    }

    private static String hex(byte[] bytes) {
        StringBuilder out = new StringBuilder();
        for (byte b : bytes) out.append(String.format("%02x", b));
        return out.toString();
    }

    private static void fail(String message) {
        System.err.println();
        System.err.println("[friend-launch] " + message);
        System.exit(2);
    }

    /**
     * Whether a Java process started since the launch (RuneLite's launcher or client) is alive. RSProx 1.0.6
     * starts RuneLite outside our process tree, and Java can't read other processes' command lines on
     * Windows, so any java.exe/javaw.exe newer than the launch counts (the gateway and server are older).
     */
    private static boolean newJavaAlive(java.time.Instant since) {
        long self = ProcessHandle.current().pid();
        return ProcessHandle.allProcesses().anyMatch(p -> p.pid() != self && p.isAlive()
            && p.info().command().map(c -> { String n = c.toLowerCase(); return n.endsWith("java.exe") || n.endsWith("javaw.exe"); }).orElse(false)
            && p.info().startInstant().map(t -> t.isAfter(since)).orElse(false));
    }

    /** Whether a process RSProx launched (its private `processes` map: port to the client's handles) is alive. */
    private static boolean rsproxClientAlive(ProxyService service) {
        try {
            java.lang.reflect.Field field = ProxyService.class.getDeclaredField("processes");
            field.setAccessible(true);
            java.util.Map<?, ?> map = (java.util.Map<?, ?>) field.get(service);
            for (Object handles : map.values()) {
                for (Object handle : (java.util.List<?>) handles) {
                    if (handle instanceof ProcessHandle h && h.isAlive()) return true;
                }
            }
            return false;
        } catch (ReflectiveOperationException e) {
            return service.hasAliveProcesses();
        }
    }

    private static final class QuietMonitor implements SessionMonitor<BinaryHeader> {
        @Override public SessionMonitor<BinaryHeader> forSession(BinaryHeader header) { return this; }
        @Override public void onLogin(BinaryHeader header) { System.out.println("[friend-launch] logged in"); }
        @Override public void onLogout(BinaryHeader header) { System.out.println("[friend-launch] logged out"); }
        @Override public void onCacheUpdate(CacheProvider cacheProvider) { }
        @Override public void onIncomingBytesPerSecondUpdate(long bytes) { }
        @Override public void onOutgoingBytesPerSecondUpdate(long bytes) { }
        @Override public void onNameUpdate(String name) { System.out.println("[friend-launch] player " + name); }
        @Override public void onUserInformationUpdate(long userId, long userHash) { }
        @Override public void onTranscribe(int cycle, RootProperty property) { }
    }
}
