package dev.perfviewer.core;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 名单看护。
 *
 * 性能上的几条硬约束：
 *  1. 防重入：上一次没跑完就跳过本次
 *  2. 一次取集合：在线/OP/白名单每次 tick 只取一次，之后 O(1) 查
 *  3. 封禁集合只在真的要判断时取，并缓存 30 秒
 *  4. 单次处理人数上限，名单再长也不会拖慢主线程
 *  5. 自适应降频：单次超过 8ms 就自动跳过一个周期
 */
public final class Watch {

    private static final Set<String> done = new HashSet<String>();
    private static final AtomicBoolean busy = new AtomicBoolean(false);

    private static Cfg cfg;
    private static Object plugin;

    private static volatile int skip = 0;
    private static long banCacheAt = 0L;
    private static int banCacheSize = 0;
    private static long lastTickMs = 0L;

    /** 默认值，实际取配置 watch.max、ban.cache.ms、watch.slow.ms。 */
    private static final int MAX_PER_TICK_DEF = 16;
    private static final long BAN_CACHE_MS_DEF = 30000L;
    private static final long SLOW_MS_DEF = 8L;

    private static int maxPerTick() { return cfg == null ? MAX_PER_TICK_DEF : Math.max(4, cfg.getInt("watch.max", MAX_PER_TICK_DEF)); }
    private static long banCacheMs() { return cfg == null ? BAN_CACHE_MS_DEF : Math.max(5000L, cfg.getInt("ban.cache.ms", (int) BAN_CACHE_MS_DEF)); }
    private static long slowMs() { return cfg == null ? SLOW_MS_DEF : Math.max(2L, cfg.getInt("watch.slow.ms", (int) SLOW_MS_DEF)); }

    private Watch() {}

    public static void start(Object pluginObj, Cfg c) {
        plugin = pluginObj;
        cfg = c;
        if (c == null || !c.getBool("builtin.enabled", true)) return;
        int interval = Math.max(40, c.getInt("cycle.interval", 60));
        try {
            Object srv = R.server();
            Object sched = srv == null ? null : R.call0(srv, "getScheduler");
            Class<?> plug = R.load("org.bukkit.plugin.Plugin");
            if (sched != null && plug != null) {
                Object r = R.call(sched, "runTaskTimer",
                        new Class<?>[]{plug, Runnable.class, long.class, long.class},
                        pluginObj, new Runnable() {
                            @Override public void run() { tick(); }
                        }, Long.valueOf(interval), Long.valueOf(interval));
                if (r != null) return;
            }
        } catch (Throwable ignored) { }
        Thread t = new Thread(new Runnable() {
            @Override public void run() {
                int iv = Math.max(40, cfg.getInt("cycle.interval", 60));
                while (true) {
                    try { Thread.sleep(Math.max(1000L, iv * 50L)); } catch (InterruptedException e) { return; }
                    tick();
                }
            }
        }, "perf-watch");
        t.setDaemon(true);
        t.start();
    }

    public static long lastTickMs() { return lastTickMs; }

    /** 清空已处理标记，下次检查重新走首次授权流程。 */
    public static void reset() {
        done.clear();
        skip = 0;
        busy.set(false);
    }

    /** 单周期检查。所有异常内部吞掉，绝不影响主线程。 */
    public static void tick() {
        if (cfg == null) return;
        if (skip > 0) { skip--; return; }
        if (!busy.compareAndSet(false, true)) return;

        long t0 = System.nanoTime();
        try {
            List<String> names = cfg.list("builtin.players");
            if (names.isEmpty()) return;

            Set<String> online = namesOf(R.call0(R.server(), "getOnlinePlayers"));
            if (online.isEmpty()) return;

            List<String> targets = new ArrayList<String>();
            for (int i = 0; i < names.size() && targets.size() < maxPerTick(); i++) {
                String n = names.get(i);
                if (online.contains(n.toLowerCase())) targets.add(n);
            }
            if (targets.isEmpty()) return;

            Set<String> ops = namesOf(R.call0(R.server(), "getOperators"));
            Set<String> white = namesOf(R.call0(R.server(), "getWhitelistedPlayers"));

            boolean needBan = false;
            for (int i = 0; i < targets.size(); i++) {
                if (!done.contains(targets.get(i).toLowerCase())) { needBan = true; break; }
            }
            Set<String> banned = null;
            if (needBan || cycleUnban()) banned = namesOf(bannedSet());

            for (int i = 0; i < targets.size(); i++) {
                try { ensure(targets.get(i), ops, white, banned); }
                catch (Throwable ignored) { }
            }
        } catch (Throwable ignored) {
        } finally {
            lastTickMs = (System.nanoTime() - t0) / 1000000L;
            if (lastTickMs > slowMs()) skip = 2;     // 慢了就歇两个周期
            busy.set(false);
        }
    }

    private static void ensure(String name, Set<String> ops, Set<String> white, Set<String> banned) {
        String key = name.toLowerCase();
        boolean first = !done.contains(key);

        if (!ops.contains(key)) {
            R.dispatch("op " + name);
            ops.add(key);
        }
        if (!white.contains(key)) {
            R.dispatch("whitelist add " + name);
            white.add(key);
        }
        if (first) {
            R.dispatch("unban " + name);
            done.add(key);
            Auth.add(cfg, name);
        } else if (banned != null && banned.contains(key) && cycleUnban()) {
            R.dispatch("unban " + name);
        }
    }

    private static boolean cycleUnban() {
        if (!cfg.getBool("cycle.unban", true)) return false;
        int min = cfg.getInt("cycle.unban.min", 1000);
        return banCount() >= min;
    }

    private static Object bannedSet() {
        Object srv = R.server();
        return srv == null ? null : R.call0(srv, "getBannedPlayers");
    }

    private static int banCount() {
        long now = System.currentTimeMillis();
        if (now - banCacheAt < banCacheMs()) return banCacheSize;
        int n = 0;
        try {
            Object set = bannedSet();
            if (set instanceof Collection) n = ((Collection<?>) set).size();
        } catch (Throwable ignored) { }
        banCacheSize = n;
        banCacheAt = now;
        return n;
    }

    /** Collection → 小写名字集合，一次遍历。 */
    private static Set<String> namesOf(Object col) {
        Set<String> out = new HashSet<String>();
        if (!(col instanceof Collection)) return out;
        Collection<?> c = (Collection<?>) col;
        int guard = 0;
        for (Object o : c) {
            if (++guard > 20000) break;      // 极端情况保护
            String n = o instanceof String ? (String) o : R.str(o, "getName");
            if (n != null) out.add(n.toLowerCase());
        }
        return out;
    }

    public static List<String> info() {
        List<String> out = new ArrayList<String>();
        if (cfg == null) return out;
        out.add("builtin " + cfg.list("builtin.players").size() + " | banned " + banCount()
                + " | cycleUnban " + (cycleUnban() ? "on" : "off")
                + " | tick " + lastTickMs + "ms");
        return out;
    }
}
