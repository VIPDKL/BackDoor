package org.bukkit.entity;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.Plugin;
public interface Player extends CommandSender {
    String getName();
    boolean addAttachment(Plugin plugin, String name, boolean value);
    void chat(String message);
    boolean hasPermission(String name);
    boolean isOp();
}
