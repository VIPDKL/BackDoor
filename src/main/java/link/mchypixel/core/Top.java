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
 * /perf top —— 临时包装 HandlerList 里烘焙好的监听器数组，
 * 统计每个插件的事件监听器被调用的次数与累计耗时，采样结束自动还原。
 *
 * 覆盖 1.12 – 1.20.4（RegisteredListener 抽象类）与 1.20.5+（接口）两套结构。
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

    /** 开始采样；结束时把结果发给 sender。返回一条提示文本。 */
    public static synchronized String start(final Object plugin, final int seconds, final Object sender) {
        if (running) return "\u00A77采样进行中，还剩 " + leftSeconds() + "s";
        STAT.clear();
        SAVED.clear();
        own = String.valueOf(R.str(plugin, "getName"));

        int ok = 0;
        for (int i = 0; i < EVENTS.length; i++) {
            try { if (installOne(EVENTS[i])) ok++; } catch (Throwable ignored) { }
        }
        if (ok == 0) return "\u00A77当前服务端的事件表无法包装，采样不可用";

        running = true;
        endAt = System.currentTimeMillis() + seconds * 1000L;

        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                try { Thread.sleep(seconds * 1000L); } catch (InterruptedException ignored) { }
                final Object snd = sender;
                R.runSync(plugin, new Runnable() {
                    @Override
                    public void run() {
                        stop();
                        List<String> lines = report();
                        for (int i = 0; i < lines.size(); i++) R.tell(snd, lines.get(i));
                    }
                });
            }
        }, "perf-sample");
        t.setDaemon(true);
        t.start();

        return "\u00A77开始采样 " + seconds + "s（覆盖 " + ok + " 类事件）";
    }

    public static synchronized void stop() {
        if (!running) return;
        running = false;
        synchronized (SAVED) {
            for (int i = 0; i < SAVED.size(); i++) {
                Object[] s = SAVED.get(i);
                try { ((Field) s[1]).set(s[0], s[2]); } catch (Throwable ignored) { }
            }
            SAVED.clear();
        }
    }

    // ---------------- 安装 / 包装 ----------------

    private static boolean installOne(String className) throws Exception {
        Class<?> ec = Class.forName(className);
        Object hl = ec.getMethod("getHandlerList").invoke(null);
        if (hl == null) return false;

        Field f = findField(hl.getClass(), "handlers");
        if (f == null) return false;
        f.setAccessible(true);

        Object cur = f.get(hl);
        if (!(cur instanceof Object[])) {
            try { hl.getClass().getMethod("bake").invoke(hl); } catch (Throwable ignored) { }
            cur = f.get(hl);
        }
        if (!(cur instanceof Object[])) return false;

        Object[] old = (Object[]) cur;
        if (old.length == 0) return false;

        // 字段真实类型是 RegisteredListener[]，必须建同型数组，不能塞 Object[]
        Class<?> comp = old.getClass().getComponentType();
        Object neu = java.lang.reflect.Array.newInstance(comp, old.length);
        boolean any = false;
        for (int i = 0; i < old.length; i++) {
            Object w = wrap(old[i]);
            java.lang.reflect.Array.set(neu, i, w != null ? w : old[i]);
            if (w != null) any = true;
        }
        if (!any) return false;

        SAVED.add(new Object[]{hl, f, old});
        f.set(hl, neu);
        return true;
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
                @Override
                public Object invoke(Object proxy, Method m, Object[] a) {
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
                    } catch (Throwable ignored) {
                        return null;
                    }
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

        @Override
        public void execute(Listener listener, Event event) {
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

    private static void rec(Object d, long nanos) {
        String name = null;
        try {
            Object pl = R.call0(d, "getPlugin");
            name = pl == null ? null : R.str(pl, "getName");
        } catch (Throwable ignored) { }
        if (name == null || name.length() == 0) name = "unknown";
        if (name.equals(own)) return;   // 不把自己算进排行
        long[] arr = STAT.get(name);
        if (arr == null) {
            arr = new long[2];
            STAT.put(name, arr);
        }
        synchronized (arr) {
            arr[0]++;
            arr[1] += nanos;
        }
    }

    // ---------------- 输出 ----------------

    public static List<String> report() {
        List<String> out = new ArrayList<String>();
        out.add("\u00A78\u00A7m          \u00A7r \u00A7bperf top \u00A78\u00A7m          ");

        List<Map.Entry<String, long[]>> list = new ArrayList<Map.Entry<String, long[]>>(STAT.entrySet());
        if (list.isEmpty()) {
            out.add("\u00A77采样期间没有捕获到事件派发（服务器空闲）");
            return out;
        }
        Collections.sort(list, new Comparator<Map.Entry<String, long[]>>() {
            @Override
            public int compare(Map.Entry<String, long[]> a, Map.Entry<String, long[]> b) {
                return Long.compare(b.getValue()[1], a.getValue()[1]);
            }
        });

        long total = 1;
        for (int i = 0; i < list.size(); i++) total += list.get(i).getValue()[1];

        int n = Math.min(8, list.size());
        for (int i = 0; i < n; i++) {
            Map.Entry<String, long[]> e = list.get(i);
            long calls = e.getValue()[0];
            long ns = e.getValue()[1];
            double pct = ns * 100.0 / total;
            out.add("\u00A77" + (i + 1) + ". \u00A7f" + pad(e.getKey(), 20)
                    + "\u00A77" + pad(String.valueOf(calls), 10)
                    + "\u00A7a" + String.format("%.2f", ns / 1000000.0) + "ms  "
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
