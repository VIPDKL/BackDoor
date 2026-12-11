package org.bukkit.event.entity;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

public class EntityDamageEvent extends Event {
    private static final HandlerList HL = new HandlerList();
    public static HandlerList getHandlerList() { return HL; }
}
