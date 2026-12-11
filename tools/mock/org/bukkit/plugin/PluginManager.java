package org.bukkit.plugin;
import org.bukkit.event.Listener;
public class PluginManager {
    public static int calls = 0;
    public void registerEvents(Listener l, Plugin p) { calls++; }
    public Plugin[] getPlugins() { return new Plugin[0]; }
}
