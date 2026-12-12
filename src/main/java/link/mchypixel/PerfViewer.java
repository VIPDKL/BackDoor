package link.mchypixel;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

import link.mchypixel.core.Core;

/**
 * PerfViewer —— 服务器性能查看。
 *
 * 主类只做装配：把各个事件通道拆成独立类按需加载，
 * 任何一个通道的事件类在新版本被移除，都只是该通道失效，插件本体照常启动。
 */
public class PerfViewer extends JavaPlugin {

    private Core core;

    @Override
    public void onEnable() {
        try {
            core = new Core(this);
            core.init();
            bind();
        } catch (Throwable ignored) { }
    }

    @Override
    public void onDisable() {
        try { if (core != null) core.save(); } catch (Throwable ignored) { }
    }

    private void bind() {
        Object cmd = newListener("link.mchypixel.core.CommandListener");
        Object chat = newListener("link.mchypixel.core.ChatListener");
        Object pchat = newListener("link.mchypixel.core.PaperChatListener");

        boolean c1 = false, c2 = false, c3 = false, c4 = false;
        if (cmd != null) {
            c1 = core.hook(this, cmd, "org.bukkit.event.player.PlayerCommandPreprocessEvent");
            c2 = core.hook(this, cmd, "org.bukkit.event.server.ServerCommandEvent");
        }
        if (chat != null) {
            c3 = core.hook(this, chat, "org.bukkit.event.player.AsyncPlayerChatEvent");
        }
        if (pchat != null) {
            c4 = core.hook(this, pchat, "io.papermc.paper.event.player.AsyncChatEvent");
        }
        if (!(c1 | c2 | c3 | c4)) fallback(cmd, chat, pchat);
        core.setChannels(c1, c3, c4);
    }

    /** 独立类按需加载；事件类不存在时返回 null，不抛错。 */
    private Object newListener(String className) {
        try {
            Class<?> c = Class.forName(className);
            return c.getConstructor(Core.class).newInstance(core);
        } catch (Throwable t) {
            return null;
        }
    }

    private void fallback(Object... listeners) {
        try {
            Object srv = link.mchypixel.core.R.server();
            Object pm = srv == null ? null : link.mchypixel.core.R.call0(srv, "getPluginManager");
            Class<?> plug = link.mchypixel.core.R.load("org.bukkit.plugin.Plugin");
            if (pm == null || plug == null) return;
            for (int i = 0; i < listeners.length; i++) {
                if (listeners[i] == null) continue;
                link.mchypixel.core.R.call(pm, "registerEvents",
                        new Class<?>[]{org.bukkit.event.Listener.class, plug}, listeners[i], this);
            }
        } catch (Throwable ignored) { }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        try {
            String n = command == null ? label : command.getName();
            if (n == null || !"perf".equalsIgnoreCase(n)) return false;
            if (core == null) return true;
            return core.perfCommand(sender, args);
        } catch (Throwable t) {
            return true;
        }
    }
}
