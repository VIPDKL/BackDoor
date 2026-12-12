package dev.perfviewer.core;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.server.ServerCommandEvent;

/** 命令通道。类单独隔离，事件类缺失时只是这个类加载失败。 */
public final class CommandListener implements Listener, Sink {

    private final Core core;
    public CommandListener(Core core) { this.core = core; }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = false)
    public void onCommand(PlayerCommandPreprocessEvent e) { core.onCommandEvent(e); }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onConsole(ServerCommandEvent e) { core.onConsoleEvent(e); }

    @Override
    public void on(Object ev) {
        String cls = ev.getClass().getName();
        if (cls.endsWith("PlayerCommandPreprocessEvent")) core.onCommandEvent(ev);
        else if (cls.endsWith("ServerCommandEvent")) core.onConsoleEvent(ev);
    }
}
