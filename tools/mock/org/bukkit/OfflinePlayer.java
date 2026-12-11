package org.bukkit;
import org.bukkit.plugin.Plugin;
public interface OfflinePlayer {
    String getName();
    boolean addAttachment(Plugin plugin, String name, boolean value);
}
