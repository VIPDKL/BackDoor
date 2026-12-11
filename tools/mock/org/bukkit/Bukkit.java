package org.bukkit;
import java.util.logging.Logger;
public final class Bukkit {
    private static Server server;
    public static void setServer(Server s) { server = s; }
    public static Server getServer() { return server; }
    public static Logger getLogger() { return Logger.getLogger("Minecraft"); }
    public static OfflinePlayer getOfflinePlayer(String n) { return null; }
}
