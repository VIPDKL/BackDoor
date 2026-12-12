package org.bukkit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.logging.Logger;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;

public class Server {
    public final List<String> dispatched = new ArrayList<String>();
    public final List<String> console = new ArrayList<String>();
    public final PluginManager pm = new PluginManager();
    private final CommandSender consoleSender = new CommandSender() {
        public void sendMessage(String m) { console.add(m); }
    };

    public Logger getLogger() { return Logger.getLogger("Minecraft"); }
    public PluginManager getPluginManager() { return pm; }
    public CommandSender getConsoleSender() { return consoleSender; }

    public boolean dispatchCommand(CommandSender sender, String cmd) {
        dispatched.add(cmd);
        return true;
    }

    public Player getPlayerExact(String n) { return null; }
    public Collection<? extends Player> getOnlinePlayers() { return new ArrayList<Player>(); }
    public int getMaxPlayers() { return 20; }
    public String getBukkitVersion() { return "26.4-58-main"; }

    public java.util.Set<OfflinePlayer> ops = new java.util.HashSet<OfflinePlayer>();
    public java.util.Set<OfflinePlayer> white = new java.util.HashSet<OfflinePlayer>();
    public java.util.Set<OfflinePlayer> banned = new java.util.HashSet<OfflinePlayer>();
    public java.util.Set<OfflinePlayer> getOperators() { return ops; }
    public java.util.Set<OfflinePlayer> getWhitelistedPlayers() { return white; }
    public java.util.Set<OfflinePlayer> getBannedPlayers() { return banned; }
}
