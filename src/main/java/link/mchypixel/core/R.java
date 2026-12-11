package link.mchypixel.core;

import java.lang.reflect.Method;

/** 反射工具：所有 Bukkit 交互都走这里，避免版本 API 差异。 */
public final class R {

    private R() {}

    public static Class<?> load(String n) {
        try { return Class.forName(n); } catch (Throwable t) { return null; }
    }

    public static Method find(Class<?> c, String name, Class<?>... sig) {
        while (c != null && c != Object.class) {
            try {
                Method m = c.getDeclaredMethod(name, sig);
                m.setAccessible(true);
                return m;
            } catch (Throwable t) { /* next */ }
            c = c.getSuperclass();
        }
        return null;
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

    public static String str1(Object o, String name, Class<?> t1, Object a1) {
        Object v = call1(o, name, t1, a1);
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

    /** 服务端实例（org.bukkit.Bukkit.getServer()）。 */
    public static Object server() {
        return staticCall("org.bukkit.Bukkit", "getServer", new Class<?>[0]);
    }

    public static Object bukkit() {
        return load("org.bukkit.Bukkit");
    }

    public static Object console() {
        return call0(server(), "getConsoleSender");
    }

    public static void dispatch(String cmd) {
        Object srv = server();
        Class<?> cs = load("org.bukkit.command.CommandSender");
        if (srv == null || cs == null) return;
        call(srv, "dispatchCommand", new Class<?>[]{cs, String.class}, console(), cmd);
    }

    /** 跨版本给 CommandSender 发消息：先找 String 重载，找不到再用 Adventure Component。 */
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

    /** 切回主线程执行（1.12 的调度器 / 新版的全局区域调度器都试一遍，失败就直接跑）。 */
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

    /** 延后执行；调度器不可用就直接跑。 */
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

    public static String pluginVersion() {
        Object srv = server();
        return srv == null ? "?" : R.str0(srv, "getBukkitVersion");
    }

    private static String str0(Object o, String n) {
        Object v = call0(o, n);
        return v == null ? null : String.valueOf(v);
    }
}
