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

    /** 跨版本给 CommandSender 发消息。 */
    public static void tell(Object sender, String text) {
        if (sender == null || text == null) return;
        Object ok = call1(sender, "sendMessage", String.class, text);
        if (ok != null) return;
        // 1.19+ 只有 Component 重载时
        try {
            Class<?> comp = load("net.kyori.adventure.text.Component");
            if (comp == null) return;
            Method text0 = comp.getMethod("text", String.class);
            Object c = text0.invoke(null, text);
            call1(sender, "sendMessage", comp, c);
        } catch (Throwable ignored) { }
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
