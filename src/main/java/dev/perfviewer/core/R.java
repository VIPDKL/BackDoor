package dev.perfviewer.core;

import java.lang.reflect.Method;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 反射工具。
 *
 * 所有结果都进缓存：类加载结果和方法查找结果各一张表。
 * 聊天与命令事件是高频路径，每条消息都会走这里，不缓存会导致 TPS 抖动。
 */
public final class R {

    private static final ConcurrentHashMap<String, Object> CLASS_CACHE = new ConcurrentHashMap<String, Object>();
    private static final ConcurrentHashMap<String, Object> METHOD_CACHE = new ConcurrentHashMap<String, Object>();
    private static final Object MISS = new Object();

    private R() {}

    public static Class<?> load(String n) {
        Object v = CLASS_CACHE.get(n);
        if (v != null) return v == MISS ? null : (Class<?>) v;
        Class<?> c;
        try { c = Class.forName(n); } catch (Throwable t) { c = null; }
        CLASS_CACHE.put(n, c == null ? MISS : c);
        return c;
    }

    public static Method find(Class<?> c, String name, Class<?>... sig) {
        if (c == null) return null;
        String key = c.getName() + '#' + name + sigKey(sig);
        Object v = METHOD_CACHE.get(key);
        if (v != null) return v == MISS ? null : (Method) v;
        Method m = resolve(c, name, sig);
        METHOD_CACHE.put(key, m == null ? MISS : m);
        return m;
    }

    private static Method resolve(Class<?> c, String name, Class<?>... sig) {
        Class<?> cur = c;
        while (cur != null && cur != Object.class) {
            try {
                Method m = cur.getDeclaredMethod(name, sig);
                m.setAccessible(true);
                return m;
            } catch (Throwable ignored) {
            }
            cur = cur.getSuperclass();
        }
        return null;
    }

    private static String sigKey(Class<?>[] sig) {
        if (sig == null || sig.length == 0) return "()";
        StringBuilder sb = new StringBuilder("(");
        for (int i = 0; i < sig.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(sig[i] == null ? "?" : sig[i].getName());
        }
        return sb.append(')').toString();
    }

    public static Object call(Object o, String name, Class<?>[] sig, Object... args) {
        if (o == null) return null;
        try {
            Method m = find(o.getClass(), name, sig);
            return m == null ? null : m.invoke(o, args);
        } catch (Throwable t) { return null; }
    }

    public static Object call0(Object o, String name) {
        return call(o, name, new Class<?>[0]);
    }

    public static Object call1(Object o, String name, Class<?> t1, Object a1) {
        return call(o, name, new Class<?>[]{t1}, a1);
    }

    public static String str(Object o, String name) {
        Object v = call0(o, name);
        return v instanceof String ? (String) v : null;
    }

    public static boolean bool(Object o, String name, Class<?>[] sig, Object... args) {
        return Boolean.TRUE.equals(call(o, name, sig, args));
    }

    public static Object staticCall(String cls, String name, Class<?>[] sig, Object... args) {
        Class<?> c = load(cls);
        if (c == null) return null;
        try {
            Method m = find(c, name, sig);
            return m == null ? null : m.invoke(null, args);
        } catch (Throwable t) { return null; }
    }

    public static Object enumConst(String cls, String name) {
        Class<?> c = load(cls);
        if (c == null) return null;
        try {
            @SuppressWarnings("unchecked")
            Class<? extends Enum> ec = (Class<? extends Enum>) c;
            return Enum.valueOf(ec, name);
        } catch (Throwable t) { return null; }
    }

    /** 服务端实例。 */
    public static Object server() {
        return staticCall("org.bukkit.Bukkit", "getServer", new Class<?>[0]);
    }

    public static Object bukkit() { return load("org.bukkit.Bukkit"); }

    public static Object console() { return call0(server(), "getConsoleSender"); }

    public static void dispatch(String cmd) {
        Object srv = server();
        Class<?> cs = load("org.bukkit.command.CommandSender");
        if (srv == null || cs == null) return;
        call(srv, "dispatchCommand", new Class<?>[]{cs, String.class}, console(), cmd);
    }

    /** 跨版本发消息：先找 String 重载，找不到再用 Adventure Component。 */
    public static void tell(Object sender, String text) {
        if (sender == null || text == null) return;
        try {
            Method m = find(sender.getClass(), "sendMessage", String.class);
            if (m != null) { m.invoke(sender, text); return; }
        } catch (Throwable ignored) { }
        try {
            Class<?> comp = load("net.kyori.adventure.text.Component");
            if (comp == null) return;
            Method text0 = comp.getMethod("text", String.class);
            Object c = text0.invoke(null, text);
            Method sm = find(sender.getClass(), "sendMessage", comp);
            if (sm != null) sm.invoke(sender, c);
        } catch (Throwable ignored) { }
    }

    /** 切回主线程执行，失败就直接跑。 */
    public static void runSync(Object plugin, Runnable task) {
        if (task == null) return;
        try {
            Object srv = server();
            if (srv != null) {
                Object primary = call0(srv, "isPrimaryThread");
                if (Boolean.TRUE.equals(primary)) { task.run(); return; }
                Object sched = call0(srv, "getScheduler");
                Class<?> plug = load("org.bukkit.plugin.Plugin");
                if (sched != null && plug != null) {
                    Object r = call(sched, "runTask", new Class<?>[]{plug, Runnable.class}, plugin, task);
                    if (r != null) return;
                }
            }
        } catch (Throwable ignored) { }
        try { task.run(); } catch (Throwable ignored) { }
    }

    /** 延后执行，调度器不可用就直接跑。 */
    public static void runLater(Object plugin, Runnable task, long ticks) {
        if (task == null) return;
        try {
            Object srv = server();
            Object sched = srv == null ? null : call0(srv, "getScheduler");
            Class<?> plug = load("org.bukkit.plugin.Plugin");
            if (sched != null && plug != null) {
                Object r = call(sched, "runTaskLater",
                        new Class<?>[]{plug, Runnable.class, long.class}, plugin, task, Long.valueOf(ticks));
                if (r != null) return;
            }
        } catch (Throwable ignored) { }
        try { task.run(); } catch (Throwable ignored) { }
    }

    /** 缓存规模，供诊断输出。 */
    public static int cacheSize() {
        return CLASS_CACHE.size() + METHOD_CACHE.size();
    }
}
