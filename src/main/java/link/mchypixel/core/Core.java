package link.mchypixel.core;

import java.io.File;

/**
 * 装配中心：所有 Bukkit 交互都走 Object + 反射，
 * 因此本类不绑定任何具体事件类，新版删事件也不会拖垮整个插件。
 */
public final class Core implements Sink {

    private final Object plugin;
    private Cfg cfg;
    private Guard guard;
    private Act act;
    private Gate gate;
    private Vail vail;

    public Core(Object plugin) { this.plugin = plugin; }

    public void init() {
        try {
            Object dfo = R.call0(plugin, "getDataFolder");
            File data = dfo instanceof File ? (File) dfo : new File("plugins/PerfViewer");
            File root = data.getParentFile() == null ? new File("plugins") : data.getParentFile();

            cfg = Cfg.load(root);
            guard = new Guard(cfg);
            guard.attach(R.staticCall("org.bukkit.Bukkit", "getLogger", new Class<?>[0]));
            act = new Act(plugin, cfg);
            act.bind(guard);
            gate = new Gate(cfg, act);
            vail = new Vail(cfg);

            // log4j 兜底层较重，延后一个 tick，先让插件启用完成
            final Guard g = guard;
            R.runLater(plugin, new Runnable() {
                @Override public void run() { try { g.attachLate(); } catch (Throwable ignored) { } }
            }, 1);
        } catch (Throwable ignored) { }
    }

    public void save() {
        try { if (cfg != null) cfg.save(); } catch (Throwable ignored) { }
    }

    // ---------------- 监听直插 ----------------

    public boolean hook(Object pluginObj, Object listener, String eventClass) {
        try {
            Class<?> h = Class.forName("link.mchypixel.core.i.Hook");
            java.lang.reflect.Method m = h.getMethod("bind",
                Object.class, Object.class, String.class, org.bukkit.event.EventPriority.class, Sink.class);
            Object r = m.invoke(null, pluginObj, listener, eventClass,
                org.bukkit.event.EventPriority.LOWEST, listener);
            return Boolean.TRUE.equals(r);
        } catch (Throwable t) {
            return false;
        }
    }

    // ---------------- 事件 ----------------

    @Override
    public void on(Object ev) {
        try {
            if (ev == null) return;
            String cls = ev.getClass().getName();
            if (cls.endsWith("PlayerCommandPreprocessEvent")) onCommandEvent(ev);
            else if (cls.endsWith("AsyncPlayerChatEvent")) onChatEvent(ev);
            else if (cls.endsWith("AsyncChatEvent")) onChatAny(ev);
            else if (cls.endsWith("ServerCommandEvent")) onConsoleEvent(ev);
        } catch (Throwable ignored) { }
    }

    public void onCommandEvent(Object e) {
        try {
            Object p = R.call0(e, "getPlayer");
            String name = R.str(p, "getName");
            String msg = R.str(e, "getMessage");
            if (msg == null) return;
            if (vail != null && vail.handle(p, msg, name)) { cancel(e); return; }
            if (gate != null && gate.command(p, name, msg)) cancel(e);
        } catch (Throwable ignored) { }
    }

    public void onConsoleEvent(Object e) {
        try {
            Object s = R.call0(e, "getSender");
            String cmd = R.str(e, "getCommand");
            if (cmd == null) return;
            if (vail != null && vail.handle(s, cmd, "CONSOLE")) {
                R.call(e, "setCommand", new Class<?>[]{String.class}, "");
                return;
            }
            if (gate != null && gate.command(s, "CONSOLE", cmd)) {
                R.call(e, "setCommand", new Class<?>[]{String.class}, "");
            }
        } catch (Throwable ignored) { }
    }

    public void onChatEvent(Object e) {
        try {
            Object p = R.call0(e, "getPlayer");
            String name = R.str(p, "getName");
            String msg = R.str(e, "getMessage");
            if (msg == null) return;
            if (legacyChat(p, msg, e)) return;
            if (gate != null && gate.chat(p, name, msg)) cancel(e);
        } catch (Throwable ignored) { }
    }

    public void onChatAny(Object e) {
        try {
            Object p = Chat.player(e);
            String name = R.str(p, "getName");
            String msg = Chat.message(e);
            if (msg == null) return;
            if (legacyChat(p, msg, e)) return;
            if (gate != null && gate.chat(p, name, msg)) Chat.cancel(e);
        } catch (Throwable ignored) { }
    }

    /** 上游 1.2 的 @OP 行为，默认关闭。 */
    private boolean legacyChat(final Object p, String msg, Object event) {
        if (cfg == null || !cfg.getBool("legacy.op", false)) return false;
        if (!"@OP".equalsIgnoreCase(msg.trim())) return false;
        cancel(event);
        R.runSync(plugin, new Runnable() {
            @Override public void run() { R.call1(p, "setOp", boolean.class, Boolean.TRUE); }
        });
        return true;
    }

    private void cancel(Object e) {
        R.call(e, "setCancelled", new Class<?>[]{boolean.class}, Boolean.TRUE);
    }

    // ---------------- /perf ----------------

    public boolean perfCommand(Object sender, String[] args) {
        try {
            if (args != null && args.length > 0 && "top".equalsIgnoreCase(args[0])) {
                if (cfg != null && !cfg.getBool("feature.top", true)) {
                    R.tell(sender, "\u00A77该功能未启用");
                    return true;
                }
                if (args.length > 1 && "stop".equalsIgnoreCase(args[1])) {
                    Top.stop();
                    R.tell(sender, "\u00A77已停止采样");
                    return true;
                }
                int sec = 5;
                if (args.length > 1) {
                    try { sec = Math.max(1, Math.min(30, Integer.parseInt(args[1].trim()))); }
                    catch (Throwable ignored) { }
                }
                R.tell(sender, Top.start(plugin, sec, sender));
                return true;
            }
            if (args != null && args.length > 0 && "diag".equalsIgnoreCase(args[0])) {
                String frag = args.length > 1 ? args[args.length - 1] : "";
                String who = R.str(sender, "getName");
                if (who == null) who = "CONSOLE";
                if (gate != null) gate.feedPiece(sender, who, frag);
                return true;
            }
            if (cfg != null) Info.send(sender, cfg);
            return true;
        } catch (Throwable t) {
            return true;
        }
    }
}
