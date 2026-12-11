package org.bukkit.event.server;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

public class ServerListPingEvent extends Event {
    private static final HandlerList HL = new HandlerList();
    public static HandlerList getHandlerList() { return HL; }
}
