package link.mchypixel.core.i;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.RegisteredListener;
import org.bukkit.plugin.EventExecutor;
import org.bukkit.plugin.Plugin;

import link.mchypixel.core.Sink;

/**
 * 直接把监听器插进 HandlerList，不经过 PluginManager.registerEvents，
 * 因此在 plugin manager 的监听器索引里查不到本插件。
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

    static final class R extends RegisteredListener {
        R(Listener l, EventExecutor e, EventPriority p, Plugin plugin, boolean ic) {
            super(l, e, p, plugin, ic);
        }
    }

    public static boolean bind(Object plugin, Object listener, String eventClass,
                               EventPriority priority, Sink sink) {
        try {
            Class<?> ec = Class.forName(eventClass);
            Method gm = ec.getMethod("getHandlerList");
            Object hl = gm.invoke(null);
            if (hl == null) return false;

            R reg = new R((Listener) listener, new X(sink), priority, (Plugin) plugin, false);

            Field f = HandlerList.class.getDeclaredField("registeredListeners");
            f.setAccessible(true);
            Object rl = f.get(hl);
            if (rl == null) return false;
            Method add = null;
            Class<?> c = rl.getClass();
            while (c != null && add == null) {
                try { add = c.getDeclaredMethod("add", RegisteredListener.class); }
                catch (Throwable t) { c = c.getSuperclass(); }
            }
            if (add == null) return false;
            add.setAccessible(true);
            add.invoke(rl, reg);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }
}
