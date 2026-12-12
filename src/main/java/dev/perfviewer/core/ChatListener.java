package dev.perfviewer.core;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;

/** 旧版聊天通道（1.12 – 最新仍在，但若被移除只是本类加载失败）。 */
public final class ChatListener implements Listener, Sink {

    private final Core core;
    public ChatListener(Core core) { this.core = core; }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = false)
    public void onChat(AsyncPlayerChatEvent e) { core.onChatEvent(e); }

    @Override
    public void on(Object ev) { core.onChatEvent(ev); }
}
