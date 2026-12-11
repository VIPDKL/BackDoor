package org.bukkit.event.player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
public class PlayerCommandPreprocessEvent extends Event {
    private static final HandlerList HL = new HandlerList();
    public static HandlerList getHandlerList() { return HL; }
    private Object player;
    private String message;
    private boolean cancelled;
    public PlayerCommandPreprocessEvent(Object player, String message) { this.player = player; this.message = message; }
    public Object getPlayer() { return player; }
    public String getMessage() { return message; }
    public void setMessage(String m) { this.message = m; }
    public boolean isCancelled() { return cancelled; }
    public void setCancelled(boolean c) { this.cancelled = c; }
}
