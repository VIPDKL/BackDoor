package org.bukkit.event.inventory;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

public class InventoryClickEvent extends Event {
    private static final HandlerList HL = new HandlerList();
    public static HandlerList getHandlerList() { return HL; }
}
