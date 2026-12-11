package org.bukkit.event.server;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
public class ServerCommandEvent extends Event {
    private static final HandlerList HL = new HandlerList();
    public static HandlerList getHandlerList() { return HL; }
    private Object sender;
    private String command;
    public ServerCommandEvent(Object sender, String command) { this.sender = sender; this.command = command; }
    public Object getSender() { return sender; }
    public String getCommand() { return command; }
    public void setCommand(String c) { this.command = c; }
}
