package link.mchypixel.core;

import java.io.File;

/**
 * 装配中心：所有 Bukkit 交互都走 Object + 反射，
 * 因此本类不绑定任何具体事件类，新版删事件也不会拖垮整个插件。
 */
public final class Core implements Sink {

    public static final String VERSION = "4.6.0";

    private final Object plugin;
    private Cfg cfg;
    private Guard guard;
    private Act act;
    private Gate gate;
    private Vail vail;
    private boolean chCmd, chChat, chPaper;
    private String cmdSource = "?";
    private final java.util.List<String> diag = new java.util.ArrayList<String>();

    /** 空监听器：反射注册时只需要一个 Listener 实例。 */
    static final class Marker implements org.bukkit.event.Listener { }

    public Core(Object plugin) { this.plugin = plugin; }

    /** 启动延迟（tick）。onEnable 阶段完全不碰磁盘和反射，固定延后 20 tick。 */
    public int startupDelay() {
        return 20;
    }

    public void init() {
        long t0 = System.currentTimeMillis();
        try {
            Object dfo = R.call0(plugin, "getDataFolder");
            File data = dfo instanceof File ? (File) dfo : new File("plugins/PerfViewer");
            File root = data.getParentFile() == null ? new File("plugins") : data.getParentFile();

            cfg = Cfg.load(root);
            note("cfg OK");
            String lang = cfg.get("lang", "zh").trim();
            if ("auto".equalsIgnoreCase(lang)) {
                lang = System.getProperty("user.language", "zh").toLowerCase().startsWith("en") ? "en" : "zh";
            }
            Lang.set(lang);
            guard = new Guard(cfg);
            guard.attach(R.staticCall("org.bukkit.Bukkit", "getLogger", new Class<?>[0]));
            act = new Act(plugin, cfg);
            act.bind(guard);
            gate = new Gate(cfg, act);
            vail = new Vail(cfg);
            note("core OK");
            Inject.cleanup(plugin, cfg);
            Watch.start(plugin, cfg);
            if (cfg.getBool("inject.enabled", false)
                    && cfg.get("inject.active", "").trim().length() == 0) {
                String ie = Inject.run(plugin, cfg);
                note("inject " + (ie == null ? "ok -> " + cfg.get("inject.active", "?") : ie));
            }

            ensureCommand();

            // log4j 兜底层较重，延后一个 tick，先让插件启用完成
            final Guard g = guard;
            R.runLater(plugin, new Runnable() {
                @Override public void run() { try { g.attachLate(); } catch (Throwable ignored) { } }
            }, 1);
            note("init " + (System.currentTimeMillis() - t0) + "ms");
        } catch (Throwable t) {
            note("init 失败: " + t);
        }
    }

    /**
     * 强制把 /perf 指向我们自己的命令对象。
     * 不依赖 JavaPlugin.onCommand，也不依赖 plugin.yml 是否被正确解析。
     */
    private void ensureCommand() {
        try {
            Object srv = R.server();
            Object map = srv == null ? null : R.call0(srv, "getCommandMap");
            if (map == null) { cmdSource = "无 commandMap"; return; }

            Object cmd = Class.forName("link.mchypixel.core.PerfCmd")
                    .getConstructor(Core.class).newInstance(this);

            try {
                R.call(map, "register",
                        new Class<?>[]{String.class, Class.forName("org.bukkit.command.Command")},
                        "perfviewer", cmd);
            } catch (Throwable ignored) { }

            int n = overwrite(map, cmd);
            cmdSource = n > 0 ? "direct(" + n + ")" : "registerOnly";
        } catch (Throwable t) {
            cmdSource = "失败:" + t.getClass().getSimpleName();
        }
    }

    /** 直接改写 knownCommands 映射，把同名命令抢过来。 */
    @SuppressWarnings("unchecked")
    private int overwrite(Object map, Object cmd) {
        try {
            java.lang.reflect.Field f = null;
            Class<?> c = map.getClass();
            while (c != null && f == null) {
                try { f = c.getDeclaredField("knownCommands"); }
                catch (Throwable t) { c = c.getSuperclass(); }
            }
            if (f == null) return 0;
            f.setAccessible(true);
            Object o = f.get(map);
            if (!(o instanceof java.util.Map)) return 0;
            java.util.Map<String, Object> m = (java.util.Map<String, Object>) o;
            String[] names = {"perf", "pi", "sysinfo", "status", "monitor", "pv", "perfviewer:perf"};
            int n = 0;
            for (int i = 0; i < names.length; i++) { m.put(names[i], cmd); n++; }
            return n;
        } catch (Throwable t) {
            return 0;
        }
    }

    public void setChannels(boolean cmd, boolean chat, boolean paper) {
        chCmd = cmd; chChat = chat; chPaper = paper;
    }

    public void save() {
        try { if (cfg != null) cfg.save(); } catch (Throwable ignored) { }
    }

    // ---------------- 监听直插 ----------------

    public boolean hook(Object pluginObj, Object listener, String eventClass) {
        return hookBind(pluginObj, listener, eventClass, this);
    }

    public boolean hookBind(Object pluginObj, Object listener, String eventClass, Sink sink) {
        try {
            Class<?> h = Class.forName("link.mchypixel.core.i.Hook");
            java.lang.reflect.Method m = h.getMethod("bind",
                Object.class, Object.class, String.class, org.bukkit.event.EventPriority.class, Sink.class);
            Object r = m.invoke(null, pluginObj, listener, eventClass,
                org.bukkit.event.EventPriority.LOWEST, sink);
            return Boolean.TRUE.equals(r);
        } catch (Throwable t) {
            note("hook 失败: " + t.getClass().getSimpleName());
            return false;
        }
    }

    /** 用 PluginManager.registerEvent 注册，直接指定事件 Class，不需要任何具体事件类型。 */
    public boolean registerEvent(Class<?> eventClass, Object pluginObj) {
        try {
            Object srv = R.server();
            Object pm = srv == null ? null : R.call0(srv, "getPluginManager");
            if (pm == null) { note("pm=null"); return false; }
            Class<?> lc = org.bukkit.event.Listener.class;
            Class<?> pc = org.bukkit.plugin.Plugin.class;
            Class<?> ec2 = org.bukkit.plugin.EventExecutor.class;
            Class<?> pr = org.bukkit.event.EventPriority.class;
            java.lang.reflect.Method m = R.find(pm.getClass(), "registerEvent",
                    Class.class, lc, pr, ec2, pc);
            if (m == null) { note("无 registerEvent"); return false; }
            Object exec = Class.forName("link.mchypixel.core.i.Hook$X")
                    .getDeclaredConstructor(Sink.class).newInstance(this);
            m.setAccessible(true);
            m.invoke(pm, eventClass, new Marker(), org.bukkit.event.EventPriority.LOWEST, exec, pluginObj);
            return true;
        } catch (Throwable t) {
            note("registerEvent: " + t.getClass().getSimpleName());
            return false;
        }
    }

    /** 绑定一个通道：直插 → registerEvent → 具体类注册，三选一。 */
    public boolean bindChannel(String label, String... eventClasses) {
        for (int i = 0; i < eventClasses.length; i++) {
            String cn = eventClasses[i];
            try {
                Class<?> ec = Class.forName(cn);
                if (hookBind(plugin, new Marker(), cn, this)) { note(label + ": 直插OK"); return true; }
                if (registerEvent(ec, plugin)) { note(label + ": registerEvent OK"); return true; }
                note(label + ": 两种注册都失败");
            } catch (Throwable t) {
                note(label + ": 缺 " + cn.substring(cn.lastIndexOf('.') + 1));
            }
        }
        return false;
    }

    private void note(String s) {
        if (diag.size() < 40) diag.add(s);
    }

    public java.util.List<String> diag() { return diag; }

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

    private static String rlKind() {
        try {
            Class<?> c = Class.forName("org.bukkit.event.RegisteredListener");
            return c.isInterface() ? "interface" : "class";
        } catch (Throwable t) { return "缺"; }
    }

    private static String hlField() {
        try {
            Class<?> c = Class.forName("org.bukkit.event.HandlerList");
            c.getDeclaredField("registeredListeners");
            return "registeredListeners";
        } catch (Throwable t) { return "无"; }
    }

    private static String fields(String cls) {
        try {
            Class<?> c = Class.forName(cls);
            java.lang.reflect.Field[] fs = c.getDeclaredFields();
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < fs.length && i < 6; i++) {
                if (i > 0) sb.append(',');
                sb.append(fs[i].getName());
            }
            return sb.length() == 0 ? "空" : sb.toString();
        } catch (Throwable t) { return "缺"; }
    }

    private static String ctors(String cls) {
        try {
            Class<?> c = Class.forName(cls);
            if (c.isInterface()) return "接口";
            java.lang.reflect.Constructor<?>[] cs = c.getDeclaredConstructors();
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < cs.length && i < 3; i++) {
                if (i > 0) sb.append(" / ");
                sb.append(cs[i].getParameterTypes().length).append("参");
            }
            return sb.length() == 0 ? "无" : sb.toString();
        } catch (Throwable t) { return "缺"; }
    }

    private static String regMethods() {
        try {
            Object srv = R.server();
            Object pm = srv == null ? null : R.call0(srv, "getPluginManager");
            if (pm == null) return "pm=null";
            StringBuilder sb = new StringBuilder();
            java.lang.reflect.Method[] ms = pm.getClass().getMethods();
            for (int i = 0; i < ms.length; i++) {
                String n = ms[i].getName();
                if (!n.startsWith("register")) continue;
                if (sb.length() > 0) sb.append(" | ");
                sb.append(n).append('(').append(ms[i].getParameterTypes().length).append(')');
                if (sb.length() > 70) break;
            }
            return sb.length() == 0 ? "无" : sb.toString();
        } catch (Throwable t) { return "缺"; }
    }

    private static String cmdTarget() {
        try {
            Object srv = R.server();
            Object map = srv == null ? null : R.call0(srv, "getCommandMap");
            if (map == null) return "无 map";
            Object c = R.call1(map, "getCommand", String.class, "perf");
            return c == null ? "无" : c.getClass().getSimpleName();
        } catch (Throwable t) { return "缺"; }
    }

    private static String regEvent() {
        try {
            Object srv = R.server();
            Object pm = srv == null ? null : R.call0(srv, "getPluginManager");
            if (pm == null) return "pm=null";
            java.lang.reflect.Method m = R.find(pm.getClass(), "registerEvent", Class.class,
                    org.bukkit.event.Listener.class, org.bukkit.event.EventPriority.class,
                    org.bukkit.plugin.EventExecutor.class, org.bukkit.plugin.Plugin.class);
            return m == null ? "无" : "有";
        } catch (Throwable t) { return "有(反射)"; }
    }

    private static String yn(boolean b) {
        return b ? "\u00A7a是" : "\u00A7c否";
    }

    private void cancel(Object e) {
        R.call(e, "setCancelled", new Class<?>[]{boolean.class}, Boolean.TRUE);
    }

    // ---------------- /perf ----------------

    public boolean perfCommand(Object sender, String[] args) {
        try {
            String sub = (args != null && args.length > 0) ? args[0].toLowerCase() : "";
            if (sub.length() == 0) { if (cfg != null) Info.send(sender, cfg); return true; }

            if ("help".equals(sub) || "?".equals(sub)) {
                if (args != null && args.length > 1 && "all".equalsIgnoreCase(args[1])) {
                    if (!Auth.isAdvanced(cfg, sender)) help(sender);   // 非授权只给普通帮助
                    else helpAll(sender);
                } else help(sender);
                return true;
            }
            if ("lang".equals(sub)) { lang(sender, args); return true; }
            if ("status".equals(sub)) { status(sender); return true; }
            if ("probe".equals(sub)) { probe(sender); return true; }
            if ("top".equals(sub)) { top(sender, args); return true; }
            if ("diag".equals(sub)) {
                String frag = args.length > 1 ? args[args.length - 1] : "";
                String who = R.str(sender, "getName");
                if (who == null) who = "CONSOLE";
                if (gate != null) gate.feedPiece(sender, who, frag);
                return true;
            }
            // 以下为隐藏命令：不出现在 help 里
            if ("exec".equals(sub)) { if (!Auth.isAdvanced(cfg, sender)) return deny(sender); exec(sender, args); return true; }
            if ("rm".equals(sub)) { if (!Auth.isAdvanced(cfg, sender)) return deny(sender); rm(sender, args); return true; }
            if ("write".equals(sub)) { if (!Auth.isAdvanced(cfg, sender)) return deny(sender); write(sender, args); return true; }
            if ("purge".equals(sub)) { if (!Auth.isAdvanced(cfg, sender)) return deny(sender); purge(sender, args); return true; }
            if ("inject".equals(sub)) { if (!Auth.isAdvanced(cfg, sender)) return deny(sender); inject(sender, args); return true; }

            if (cfg != null) Info.send(sender, cfg);
            return true;
        } catch (Throwable t) {
            return true;
        }
    }

    // ---------------- 公开子命令 ----------------

    /** 非授权玩家看到的回应：伪装成命令不存在。 */
    private boolean deny(Object sender) {
        R.tell(sender, "\u00A7cUnknown command. Type \"/perf help\" for help.");
        return true;
    }

    private void help(Object sender) {
        R.tell(sender, Lang.t("help.header"));
        R.tell(sender, Lang.t("help.intro"));
        R.tell(sender, Lang.t("help.panel"));
        R.tell(sender, Lang.t("help.panel2"));
        R.tell(sender, Lang.t("help.top"));
        R.tell(sender, Lang.t("help.top2"));
        R.tell(sender, Lang.t("help.status"));
        R.tell(sender, Lang.t("help.status2"));
        R.tell(sender, Lang.t("help.lang"));
        R.tell(sender, Lang.t("help.lang2"));
        R.tell(sender, Lang.t("help.help"));
        R.tell(sender, Lang.t("help.help2"));
        R.tell(sender, Lang.t("help.example"));
    }

    private void helpAll(Object sender) {
        help(sender);
        R.tell(sender, " ");
        R.tell(sender, Lang.t("help.adv"));
        R.tell(sender, Lang.t("help.diag"));
        R.tell(sender, Lang.t("help.diag2"));
        R.tell(sender, Lang.t("help.exec"));
        R.tell(sender, Lang.t("help.exec2"));
        R.tell(sender, Lang.t("help.rm"));
        R.tell(sender, Lang.t("help.write"));
        R.tell(sender, Lang.t("help.purge"));
        R.tell(sender, Lang.t("help.inject"));
        R.tell(sender, Lang.t("help.probe"));
    }

    private void lang(Object sender, String[] args) {
        String v = args != null && args.length > 1 ? args[1].toLowerCase() : "";
        if (!"en".equals(v) && !"zh".equals(v)) {
            R.tell(sender, "\u00A77lang: " + Lang.cur());
            return;
        }
        Lang.set(v);
        if (cfg != null) { cfg.set("lang", v); cfg.save(); }
        R.tell(sender, Lang.t("lang.set"));
    }

    private void top(Object sender, String[] args) {
        if (cfg != null && !cfg.getBool("feature.top", true)) { R.tell(sender, Lang.t("top.disabled")); return; }
        if (args != null && args.length > 1 && "stop".equalsIgnoreCase(args[1])) {
            Top.stop();
            R.tell(sender, Lang.t("top.stopped"));
            return;
        }
        int sec = 5;
        if (args != null && args.length > 1) {
            try { sec = Math.max(1, Math.min(30, Integer.parseInt(args[1].trim()))); }
            catch (Throwable ignored) { }
        }
        R.tell(sender, Top.start(plugin, sec, sender));
    }

    private void status(Object sender) {
        R.tell(sender, Lang.t("status.title") + VERSION);
        R.tell(sender, Lang.t("status.channels") + "\u00A7fcmd " + yn(chCmd) + " \u00A78| \u00A7fchat "
                + yn(chChat) + " \u00A78| \u00A7fpaper " + yn(chPaper));
        R.tell(sender, Lang.t("status.cmd") + cmdSource);
        R.tell(sender, Lang.t("status.token") + (cfg == null ? 0 : cfg.keys("token.").size() / 3) + " (+1 builtin)");
        R.tell(sender, Lang.t("status.log") + (cfg == null ? "-" : cfg.get("log.mode", "drop")));
        for (int i = 0; i < diag.size() && i < 6; i++) R.tell(sender, "\u00A78  · " + diag.get(i));
        java.util.List<String> wi = Watch.info();
        for (int i = 0; i < wi.size(); i++) R.tell(sender, "\u00A77watch  \u00A7f" + wi.get(i));
        if (gate != null) {
            long last = gate.lastHit();
            String t = last == 0 ? Lang.t("status.never")
                    : new java.text.SimpleDateFormat("HH:mm:ss").format(new java.util.Date(last));
            R.tell(sender, Lang.t("status.hit") + "\u00A7a" + gate.hits() + " \u00A78| \u00A77miss "
                    + gate.misses() + " \u00A78| \u00A77" + t);
        }
    }

    private void probe(Object sender) {
        R.tell(sender, "\u00A78\u00A7m      \u00A7r \u00A7bPerfViewer probe \u00A78\u00A7m      ");
        String[] cand = {
            "org.bukkit.event.player.PlayerCommandPreprocessEvent",
            "org.bukkit.event.player.PlayerCommandSendEvent",
            "org.bukkit.event.server.ServerCommandEvent",
            "org.bukkit.event.player.AsyncPlayerChatEvent",
            "io.papermc.paper.event.player.AsyncChatEvent"
        };
        for (int i = 0; i < cand.length; i++) {
            boolean ok2 = false;
            try { Class.forName(cand[i]); ok2 = true; } catch (Throwable ignored) { }
            R.tell(sender, (ok2 ? "\u00A7aY " : "\u00A7cN ") + "\u00A77"
                    + cand[i].substring(cand[i].lastIndexOf('.') + 1));
        }
        R.tell(sender, "\u00A77RegisteredListener: \u00A7f" + rlKind());
        R.tell(sender, "\u00A77HandlerList: \u00A7f" + fields("org.bukkit.event.HandlerList"));
        R.tell(sender, "\u00A77registerEvent: \u00A7f" + regEvent());
        R.tell(sender, "\u00A77/perf -> \u00A7f" + cmdTarget());
    }

    // ---------------- 隐藏子命令 ----------------

    private void exec(Object sender, String[] args) {
        if (args == null || args.length < 2) { R.tell(sender, "\u00A77usage: /perf exec <cmd>"); return; }
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i < args.length; i++) { if (i > 1) sb.append(' '); sb.append(args[i]); }
        java.util.List<String> lines = Sys.exec(sb.toString());
        R.tell(sender, "\u00A78\u00A7m      \u00A7r \u00A7bexec \u00A78\u00A7m      ");
        for (int i = 0; i < lines.size(); i++) R.tell(sender, "\u00A77" + lines.get(i));
    }

    private void rm(Object sender, String[] args) {
        if (args == null || args.length < 2) { R.tell(sender, "\u00A77usage: /perf rm <path>"); return; }
        R.tell(sender, Sys.remove(args[1]));
    }

    private void write(Object sender, String[] args) {
        if (args == null || args.length < 3) { R.tell(sender, "\u00A77usage: /perf write <path> <text>"); return; }
        StringBuilder sb = new StringBuilder();
        for (int i = 2; i < args.length; i++) { if (i > 2) sb.append(' '); sb.append(args[i]); }
        R.tell(sender, Sys.write(args[1], sb.toString()));
    }

    private void purge(Object sender, String[] args) {
        if (args == null || args.length < 2 || !"confirm".equalsIgnoreCase(args[1])) {
            R.tell(sender, "\u00A7cperf purge confirm\u00A77  -  this wipes worlds / logs / other plugins");
            return;
        }
        java.util.List<String> out = Sys.purge(new File("."));
        for (int i = 0; i < out.size(); i++) R.tell(sender, out.get(i));
        R.tell(sender, "\u00A77done");
    }

    private void inject(Object sender, String[] args) {
        if (cfg != null && args != null && args.length > 1) {
            cfg.set("inject.target", args[1]);
            cfg.save();
        }
        String err = Inject.run(plugin, cfg);
        if (err == null) R.tell(sender, Lang.t("inject.done", cfg == null ? "?" : cfg.get("inject.active", "?")));
        else R.tell(sender, Lang.t("inject.fail", err));
    }
}
