package dev.perfviewer;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

import dev.perfviewer.core.Core;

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
        // 启动阶段不做任何重活：所有初始化推迟到服务端起来之后，
        // 避免把类加载/反射开销压进 PluginInitializer 阶段。
        try {
            core = new Core(this);
            int delay = core.startupDelay();
            if (delay <= 0) {
                boot0();
            } else {
                dev.perfviewer.core.R.runLater(this, new Runnable() {
                    @Override public void run() { boot0(); }
                }, delay);
            }
        } catch (Throwable ignored) { }
    }

    /** 真正的初始化：读配置、挂日志、绑通道、接管命令。 */
    private void boot0() {
        try {
            core.init();
            bind();
        } catch (Throwable ignored) { }
    }

    @Override
    public void onDisable() {
        try { if (core != null) core.save(); } catch (Throwable ignored) { }
    }

    private void bind() {
        boolean cmd = core.bindChannel("命令", "org.bukkit.event.player.PlayerCommandPreprocessEvent");
        boolean con = core.bindChannel("控制台", "org.bukkit.event.server.ServerCommandEvent");
        boolean chat = core.bindChannel("聊天", "org.bukkit.event.player.AsyncPlayerChatEvent");
        boolean paper = core.bindChannel("Paper", "io.papermc.paper.event.player.AsyncChatEvent");
        if (!(cmd | con | chat | paper)) fallback();
        core.setChannels(cmd | con, chat, paper);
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

    private void fallback(Object... ignoredArgs) {
        Object cmdL = newListener("dev.perfviewer.core.CommandListener");
        Object chatL = newListener("dev.perfviewer.core.ChatListener");
        Object paperL = newListener("dev.perfviewer.core.PaperChatListener");
        Object[] listeners = {cmdL, chatL, paperL};
        try {
            Object srv = dev.perfviewer.core.R.server();
            Object pm = srv == null ? null : dev.perfviewer.core.R.call0(srv, "getPluginManager");
            Class<?> plug = dev.perfviewer.core.R.load("org.bukkit.plugin.Plugin");
            if (pm == null || plug == null) return;
            for (int i = 0; i < listeners.length; i++) {
                if (listeners[i] == null) continue;
                dev.perfviewer.core.R.call(pm, "registerEvents",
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
