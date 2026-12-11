package org.bukkit.event;
import org.bukkit.plugin.EventExecutor;
import org.bukkit.plugin.Plugin;
public abstract class RegisteredListener {
    protected final Object listener;
    protected final EventExecutor executor;
    protected final EventPriority priority;
    protected final Plugin plugin;
    protected final boolean ignoreCancelled;
    protected RegisteredListener(Object listener, EventExecutor executor, EventPriority priority,
                                 Plugin plugin, boolean ignoreCancelled) {
        this.listener = listener; this.executor = executor; this.priority = priority;
        this.plugin = plugin; this.ignoreCancelled = ignoreCancelled;
    }
}
