package io.papermc.paper.event.player;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/** 编译期假实现；真实服务端由 Paper 提供，缺失时该通道自动跳过。 */
public class AsyncChatEvent extends Event {
    private static final HandlerList HL = new HandlerList();
    private Object player;
    private Object message;
    private boolean cancelled;

    public AsyncChatEvent() {}
    public AsyncChatEvent(Object player, Object message) { this.player = player; this.message = message; }

    public static HandlerList getHandlerList() { return HL; }
    public Object getPlayer() { return player; }
    public Object message() { return message; }
    public boolean isCancelled() { return cancelled; }
    public void setCancelled(boolean c) { this.cancelled = c; }
}
