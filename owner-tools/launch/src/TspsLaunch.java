import io.netty.buffer.PooledByteBufAllocator;
import net.rsprox.cache.api.CacheProvider;
import net.rsprox.proxy.ProxyService;
import net.rsprox.proxy.binary.BinaryHeader;
import net.rsprox.proxy.target.ProxyTarget;
import net.rsprox.proxy.target.ProxyTargetConfig;
import net.rsprox.shared.SessionMonitor;
import net.rsprox.shared.property.RootProperty;

import java.util.List;

/**
 * Starts RSProx 1.0.6 without its window and launches one RuneLite session against a named
 * custom proxy target (from ~/.rsprox/proxy-targets.yaml). It does what the RSProx GUI's
 * "Launch RuneLite" button does (SessionPanel: allocatePort, initializeHttpServer,
 * launchRuneLiteClient), then waits until the RuneLite process exits and shuts RSProx down.
 *
 * Usage: java -cp "lib/*;launch/classes" TspsLaunch [targetName]
 */
public final class TspsLaunch {
    public static void main(String[] args) throws Exception {
        String targetName = args.length > 0 ? args[0] : "tsps";
        ProxyService service = new ProxyService(PooledByteBufAllocator.DEFAULT);
        service.start(null, null, (percentage, action, subAction, progress) -> { });

        List<ProxyTargetConfig> targets = service.getProxyTargets();
        int index = -1;
        for (int i = 0; i < targets.size(); i++) {
            if (targets.get(i).getName().equalsIgnoreCase(targetName)) {
                index = i;
                break;
            }
        }
        if (index < 0) {
            System.err.println("[tsps-launch] no proxy target named '" + targetName + "' in proxy-targets.yaml");
            System.exit(2);
        }
        service.setSelectedProxyTarget(index);

        int port = service.allocatePort();
        ProxyTarget target = service.initializeHttpServer(port);
        System.out.println("[tsps-launch] RSProx listening on " + port + ", launching RuneLite for target '" + targetName + "'");
        java.time.Instant launchedAt = java.time.Instant.now().minusSeconds(1);
        service.launchRuneLiteClient(new QuietMonitor(), null, port, target);

        // Wait for every child process (the RuneLite launcher and the client it starts) to exit.
        Thread.sleep(5000);
        // RSProx 1.0.6 no longer starts RuneLite as our child: also wait on the processes RSProx
        // tracks itself (its `processes` map), or it would be shut down, client and all, at once.
        while (ProcessHandle.current().descendants().anyMatch(ProcessHandle::isAlive) || rsproxClientAlive(service) || newJavaAlive(launchedAt)) {
            Thread.sleep(1000);
        }
        System.out.println("[tsps-launch] RuneLite closed; stopping RSProx");
        service.safeShutdown();
        System.exit(0);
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
        @Override public void onLogin(BinaryHeader header) { System.out.println("[tsps-launch] logged in"); }
        @Override public void onLogout(BinaryHeader header) { System.out.println("[tsps-launch] logged out"); }
        @Override public void onCacheUpdate(CacheProvider cacheProvider) { }
        @Override public void onIncomingBytesPerSecondUpdate(long bytes) { }
        @Override public void onOutgoingBytesPerSecondUpdate(long bytes) { }
        @Override public void onNameUpdate(String name) { System.out.println("[tsps-launch] player " + name); }
        @Override public void onUserInformationUpdate(long userId, long userHash) { }
        @Override public void onTranscribe(int cycle, RootProperty property) { }
    }
}
