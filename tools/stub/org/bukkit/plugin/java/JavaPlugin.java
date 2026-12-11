package org.bukkit.plugin.java;
import java.io.File;
import java.util.logging.Logger;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.Plugin;
public abstract class JavaPlugin implements Plugin {
    protected JavaPlugin() {}
    public String getName() { return "backdoor"; }
    public void onEnable() {}
    public void onDisable() {}
    public void onLoad() {}
    public File getDataFolder() {
        return new File("plugins/backdoor");
    }
    public Logger getLogger() { return Logger.getLogger("Minecraft"); }
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) { return false; }
}
