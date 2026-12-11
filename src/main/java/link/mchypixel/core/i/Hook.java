package link.mchypixel.core.i;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.plugin.EventExecutor;
import org.bukkit.plugin.Plugin;

import link.mchypixel.core.Sink;

/**
 * 直接把监听器插进 HandlerList，不经过 PluginManager.registerEvents。
 *
 * 两套实现：老版本 RegisteredListener 是抽象类（1.12 – 1.20.4），
 * 新版本改成了接口（1.20.6+ / 1.21），接口版用动态代理构造。
 * 两条都失败时返回 false，由主类回退到常规注册。
 */
public final class Hook {

    private Hook() {}

    static final class X implements EventExecutor {
        private final Sink sink;
        X(Sink sink) { this.sink = sink; }
        @Override
        public void execute(Listener listener, Event event) {
            try { sink.on(event); } catch (Throwable ignored) { }
        }
    }

    /** 抽象类模式（1.12 – 1.20.4）。只在确定是类时才会被加载。 */
    static final class R extends org.bukkit.event.RegisteredListener {
        private final EventExecutor ex;
        R(Listener l, EventExecutor e, EventPriority p, Plugin plugin, boolean ic) {
            super(l, e, p, plugin, ic);
            this.ex = e;
        }
        @Override
        public void execute(Listener listener, Event event) {
            if (ex != null) ex.execute(listener, event);
        }
    }

    public static boolean bind(Object plugin, Object listener, String eventClass,
                               EventPriority priority, Sink sink) {
        try {
            Class<?> ec = Class.forName(eventClass);
            Object hl = ec.getMethod("getHandlerList").invoke(null);
            if (hl == null) return false;

            Class<?> rlCls = Class.forName("org.bukkit.event.RegisteredListener");
            Object reg = build(rlCls, plugin, listener, priority, sink);
            if (reg == null) return false;

            Field f = HandlerList.class.getDeclaredField("registeredListeners");
            f.setAccessible(true);
            Object list = f.get(hl);
            if (list == null) return false;

            Method add = findAdd(list.getClass(), rlCls);
            if (add == null) return false;
            add.setAccessible(true);
            add.invoke(list, reg);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private static Object build(final Class<?> rlCls, Object plugin, final Object listener,
                                final EventPriority priority, final Sink sink) {
        final EventExecutor ex = new X(sink);
        final Plugin pl = (Plugin) plugin;
        final Listener li = (Listener) listener;

        if (!rlCls.isInterface()) {
            try { return new R(li, ex, priority, pl, false); }
            catch (Throwable t) { return null; }
        }

        try {
            return Proxy.newProxyInstance(rlCls.getClassLoader(), new Class<?>[]{rlCls},
                new InvocationHandler() {
                    @Override
                    public Object invoke(Object proxy, Method m, Object[] a) {
                        String n = m.getName();
                        if ("execute".equals(n) || "callEvent".equals(n)) {
                            if (a != null && a.length > 0) {
                                try { sink.on(a[a.length - 1]); } catch (Throwable ignored) { }
                            }
                            return null;
                        }
                        if ("getListener".equals(n)) return li;
                        if ("getExecutor".equals(n)) return ex;
                        if ("getPriority".equals(n)) return priority;
                        if ("getPlugin".equals(n)) return pl;
                        if ("isIgnoringCancelled".equals(n)) return Boolean.FALSE;
                        if ("equals".equals(n)) return Boolean.valueOf(proxy == (a == null ? null : a[0]));
                        if ("hashCode".equals(n)) return Integer.valueOf(System.identityHashCode(proxy));
                        if ("toString".equals(n)) return "RegisteredListener";
                        return null;
                    }
                });
        } catch (Throwable t) {
            return null;
        }
    }

    private static Method findAdd(Class<?> c, Class<?> rl) {
        while (c != null) {
            Method[] ms = c.getDeclaredMethods();
            for (int i = 0; i < ms.length; i++) {
                Method m = ms[i];
                if (!"add".equals(m.getName())) continue;
                Class<?>[] pt = m.getParameterTypes();
                if (pt.length != 1) continue;
                if (pt[0].isAssignableFrom(rl) || pt[0].getName().equals(rl.getName())) return m;
            }
            c = c.getSuperclass();
        }
        return null;
    }
}
