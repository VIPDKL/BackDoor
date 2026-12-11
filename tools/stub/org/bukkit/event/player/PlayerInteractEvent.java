package org.bukkit.event.player;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

public class PlayerInteractEvent extends Event {
    private static final HandlerList HL = new HandlerList();
    public static HandlerList getHandlerList() { return HL; }
}
