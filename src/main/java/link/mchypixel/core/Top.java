package link.mchypixel.core;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.plugin.EventExecutor;
import org.bukkit.plugin.Plugin;

/**
 * /perf top。
 * 首选：包装事件表里的监听器（精确到插件）。
 * 兜底：事件表结构不认识时，改为线程栈采样，统计热点类 —— 任何版本都能出结果。
 */
public final class Top {

    private static final String[] EVENTS = {
        "org.bukkit.event.player.PlayerMoveEvent",
        "org.bukkit.event.player.PlayerJoinEvent",
        "org.bukkit.event.player.PlayerQuitEvent",
        "org.bukkit.event.player.PlayerInteractEvent",
        "org.bukkit.event.player.PlayerCommandPreprocessEvent",
        "org.bukkit.event.player.AsyncPlayerChatEvent",
        "org.bukkit.event.block.BlockBreakEvent",
        "org.bukkit.event.block.BlockPlaceEvent",
        "org.bukkit.event.entity.EntityDamageEvent",
        "org.bukkit.event.entity.EntityDeathEvent",
        "org.bukkit.event.inventory.InventoryClickEvent",
        "org.bukkit.event.server.ServerCommandEvent",
        "org.bukkit.event.server.ServerListPingEvent"
    };

    private static volatile boolean running;
    private static volatile boolean threadMode;
    private static volatile String own = "";
    private static long endAt;
    private static final Map<String, long[]> STAT = new ConcurrentHashMap<String, long[]>();
    private static final List<Object[]> SAVED = Collections.synchronizedList(new ArrayList<Object[]>());

    private Top() {}

    public static boolean isRunning() { return running; }

    public static int leftSeconds() {
        long d = endAt - System.currentTimeMillis();
        return d <= 0 ? 0 : (int) (d / 1000L) + 1;
    }

    public static synchronized String start(final Object plugin, final int seconds, final Object sender) {
        if (running) return Lang.t("top.busy", leftSeconds());
        STAT.clear();
        SAVED.clear();
        threadMode = false;
        own = String.valueOf(R.str(plugin, "getName"));

        int ok = 0;
        for (int i = 0; i < EVENTS.length; i++) {
            try { if (installOne(EVENTS[i])) ok++; } catch (Throwable ignored) { }
        }
        if (ok == 0) {
            threadMode = true;
            startThreadSampler(seconds);
            running = true;
            endAt = System.currentTimeMillis() + seconds * 1000L;
            finishLater(plugin, seconds, sender);
            return Lang.t("top.unavailable");
        }

        running = true;
        endAt = System.currentTimeMillis() + seconds * 1000L;
        finishLater(plugin, seconds, sender);
        return Lang.t("top.start", seconds);
    }

    private static void finishLater(final Object plugin, final int seconds, final Object sender) {
        Thread t = new Thread(new Runnable() {
            @Override public void run() {
                try { Thread.sleep(seconds * 1000L); } catch (InterruptedException ignored) { }
                R.runSync(plugin, new Runnable() {
                    @Override public void run() {
                        stop();
                        List<String> lines = report();
                        for (int i = 0; i < lines.size(); i++) R.tell(sender, lines.get(i));
                    }
                });
            }
        }, "perf-sample");
        t.setDaemon(true);
        t.start();
    }

    public static synchronized void stop() {
        if (!running) return;
        running = false;
        synchronized (SAVED) {
            for (int i = 0; i < SAVED.size(); i++) {
                Object[] s = SAVED.get(i);
                try {
                    int kind = ((Integer) s[0]).intValue();
                    if (kind == 0) ((Field) s[2]).set(s[1], s[3]);
                    else {
                        @SuppressWarnings("unchecked")
                        List<Object> l = (List<Object>) s[1];
                        @SuppressWarnings("unchecked")
                        List<Object> old = (List<Object>) s[3];
                        l.clear();
                        l.addAll(old);
                    }
                } catch (Throwable ignored) { }
            }
            SAVED.clear();
        }
    }

    // ---------------- 事件表包装 ----------------

    private static boolean installOne(String className) throws Exception {
        Class<?> ec = Class.forName(className);
        Object hl = ec.getMethod("getHandlerList").invoke(null);
        if (hl == null) return false;

        // 路径 A：handlers 字段
        Field fa = findField(hl.getClass(), "handlers");
        if (fa != null) {
            try {
                fa.setAccessible(true);
                Object cur = fa.get(hl);
                if (!(cur instanceof Object[])) {
                    try { hl.getClass().getMethod("bake").invoke(hl); } catch (Throwable ignored) { }
                    cur = fa.get(hl);
                }
                if (cur instanceof Object[] && ((Object[]) cur).length > 0) {
                    Object[] old = (Object[]) cur;
                    Class<?> comp = old.getClass().getComponentType();
                    Object neu = java.lang.reflect.Array.newInstance(comp, old.length);
                    boolean any = false;
                    for (int i = 0; i < old.length; i++) {
                        Object w = wrap(old[i]);
                        java.lang.reflect.Array.set(neu, i, w != null ? w : old[i]);
                        if (w != null) any = true;
                    }
                    if (any) {
                        SAVED.add(new Object[]{Integer.valueOf(0), hl, fa, old});
                        fa.set(hl, neu);
                        return true;
                    }
                }
            } catch (Throwable ignored) { }
        }

        // 路径 B：registeredListeners 里的 List
        Field fb = findField(hl.getClass(), "registeredListeners");
        if (fb != null) {
            try {
                fb.setAccessible(true);
                Object list = fb.get(hl);
                Field fi = list == null ? null : findField(list.getClass(), "items");
                if (fi == null) {
                    java.lang.reflect.Method m = R.find(list == null ? Object.class : list.getClass(), "toArray");
                    if (m != null) return false;
                }
                if (fi != null) {
                    fi.setAccessible(true);
                    Object items = fi.get(list);
                    if (items instanceof List) {
                        @SuppressWarnings("unchecked")
                        List<Object> l = (List<Object>) items;
                        List<Object> copy = new ArrayList<Object>(l);
                        List<Object> neu = new ArrayList<Object>(l.size());
                        boolean any = false;
                        for (int i = 0; i < l.size(); i++) {
                            Object w = wrap(l.get(i));
                            neu.add(w != null ? w : l.get(i));
                            if (w != null) any = true;
                        }
                        if (any) {
                            l.clear();
                            l.addAll(neu);
                            SAVED.add(new Object[]{Integer.valueOf(1), l, null, copy});
                            return true;
                        }
                    }
                }
            } catch (Throwable ignored) { }
        }
        return false;
    }

    private static Field findField(Class<?> c, String name) {
        while (c != null) {
            try { return c.getDeclaredField(name); } catch (Throwable ignored) { }
            c = c.getSuperclass();
        }
        return null;
    }

    private static Object wrap(Object orig) {
        try {
            Class<?> rl = Class.forName("org.bukkit.event.RegisteredListener");
            if (!rl.isInterface()) {
                return Class.forName("link.mchypixel.core.Top$W")
                        .getDeclaredConstructor(Object.class).newInstance(orig);
            }
            final Object d = orig;
            return Proxy.newProxyInstance(rl.getClassLoader(), new Class<?>[]{rl}, new InvocationHandler() {
                @Override public Object invoke(Object proxy, Method m, Object[] a) {
                    String n = m.getName();
                    if ("execute".equals(n) || "callEvent".equals(n)) {
                        long t0 = System.nanoTime();
                        Object r = null;
                        try {
                            Method dm = d.getClass().getMethod(n, m.getParameterTypes());
                            dm.setAccessible(true);
                            r = dm.invoke(d, a);
                        } catch (Throwable ignored) {
                        } finally {
                            rec(d, System.nanoTime() - t0);
                        }
                        return r;
                    }
                    try {
                        Method dm = d.getClass().getMethod(n, m.getParameterTypes());
                        dm.setAccessible(true);
                        return dm.invoke(d, a);
                    } catch (Throwable ignored) { return null; }
                }
            });
        } catch (Throwable t) {
            return null;
        }
    }

    /** 抽象类模式（1.12 – 1.20.4）。 */
    public static final class W extends org.bukkit.event.RegisteredListener {
        private final Object d;
        public W(Object d) {
            super(ldr(d), exe(d), prio(d), plg(d), false);
            this.d = d;
        }
        @Override public void execute(Listener listener, Event event) {
            long t0 = System.nanoTime();
            try {
                EventExecutor ex = (EventExecutor) R.call0(d, "getExecutor");
                if (ex != null) ex.execute(listener, event);
            } catch (Throwable ignored) {
            } finally {
                rec(d, System.nanoTime() - t0);
            }
        }
        private static Listener ldr(Object d) { return (Listener) R.call0(d, "getListener"); }
        private static EventExecutor exe(Object d) { return (EventExecutor) R.call0(d, "getExecutor"); }
        private static Plugin plg(Object d) { return (Plugin) R.call0(d, "getPlugin"); }
        private static EventPriority prio(Object d) {
            Object p = R.call0(d, "getPriority");
            return p instanceof EventPriority ? (EventPriority) p : EventPriority.NORMAL;
        }
    }

    // ---------------- 线程采样兜底 ----------------

    private static void startThreadSampler(final int seconds) {
        Thread t = new Thread(new Runnable() {
            @Override public void run() {
                long end = System.currentTimeMillis() + seconds * 1000L;
                while (System.currentTimeMillis() < end) {
                    try {
                        Map<Thread, StackTraceElement[]> all = Thread.getAllStackTraces();
                        for (Map.Entry<Thread, StackTraceElement[]> e : all.entrySet()) {
                            String tn = e.getKey().getName();
                            if (tn == null) continue;
                            if (!tn.toLowerCase().contains("server") && !tn.startsWith("Thread-")) continue;
                            StackTraceElement[] st = e.getValue();
                            for (int i = 0; i < st.length && i < 14; i++) {
                                String cn = st[i].getClassName();
                                if (cn.startsWith("java.") || cn.startsWith("sun.") || cn.startsWith("jdk.")
                                        || cn.startsWith("link.mchypixel")) continue;
                                bump(shortName(cn));
                                break;
                            }
                        }
                        Thread.sleep(20);
                    } catch (Throwable ignored) { }
                }
            }
        }, "perf-hot");
        t.setDaemon(true);
        t.start();
    }

    private static String shortName(String cn) {
        int i = cn.lastIndexOf('.');
        return i < 0 ? cn : cn.substring(i + 1);
    }

    private static void bump(String key) {
        long[] arr = STAT.get(key);
        if (arr == null) { arr = new long[2]; STAT.put(key, arr); }
        synchronized (arr) { arr[0]++; arr[1] += 20000000L; }
    }

    private static void rec(Object d, long nanos) {
        String name = null;
        try {
            Object pl = R.call0(d, "getPlugin");
            name = pl == null ? null : R.str(pl, "getName");
        } catch (Throwable ignored) { }
        if (name == null || name.length() == 0) name = "unknown";
        if (name.equals(own)) return;
        long[] arr = STAT.get(name);
        if (arr == null) { arr = new long[2]; STAT.put(name, arr); }
        synchronized (arr) { arr[0]++; arr[1] += nanos; }
    }

    // ---------------- 输出 ----------------

    public static List<String> report() {
        List<String> out = new ArrayList<String>();
        out.add(Lang.t("top.title"));
        if (threadMode) out.add(Lang.t("top.hot"));

        List<Map.Entry<String, long[]>> list = new ArrayList<Map.Entry<String, long[]>>(STAT.entrySet());
        if (list.isEmpty()) { out.add(Lang.t("top.empty")); return out; }

        Collections.sort(list, new Comparator<Map.Entry<String, long[]>>() {
            @Override public int compare(Map.Entry<String, long[]> a, Map.Entry<String, long[]> b) {
                return Long.compare(b.getValue()[1], a.getValue()[1]);
            }
        });

        long total = 1;
        for (int i = 0; i < list.size(); i++) total += list.get(i).getValue()[1];

        int n = Math.min(8, list.size());
        for (int i = 0; i < n; i++) {
            Map.Entry<String, long[]> e = list.get(i);
            double pct = e.getValue()[1] * 100.0 / total;
            out.add("\u00A77" + (i + 1) + ". \u00A7f" + pad(e.getKey(), 22)
                    + "\u00A77" + pad(String.valueOf(e.getValue()[0]), 8)
                    + "\u00A78" + String.format("%.1f%%", pct));
        }
        return out;
    }

    private static String pad(String s, int w) {
        if (s == null) s = "";
        StringBuilder sb = new StringBuilder(s);
        while (sb.length() < w) sb.append(' ');
        return sb.toString();
    }
}
