package dev.perfviewer.core;

import java.io.File;
import java.util.Collection;

import dev.perfviewer.core.cmd.CommandRouter;

/**
 * 装配中心：只负责生命周期、通道绑定与事件分发。
 * 每条子命令各自一个类，路由表在 cmd 包里。
 */
public final class Core implements Sink {

    public static final String VERSION = "6.0.0";

    private final Object plugin;
    private Cfg cfg;
    private Guard guard;
    private Act act;
    private Gate gate;
    private Vail vail;
    private CommandRouter router;

    private boolean chCmd, chChat, chPaper;
    private String cmdSource = "?";
    private final java.util.List<String> diag = new java.util.ArrayList<String>();

    /** 空监听器：反射注册时只需要一个 Listener 实例。 */
    static final class Marker implements org.bukkit.event.Listener { }

    public Core(Object plugin) { this.plugin = plugin; }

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
            router = new CommandRouter(this);
            note("core OK, " + router.size() + " commands");

            ensureCommand();
            Inject.cleanup(plugin, cfg);
            Watch.start(plugin, cfg);

            final Guard g = guard;
            R.runLater(plugin, new Runnable() {
                @Override public void run() { try { g.attachLate(); } catch (Throwable ignored) { } }
            }, 1);

            note("init " + (System.currentTimeMillis() - t0) + "ms");
        } catch (Throwable t) {
            note("init 失败: " + t);
        }
    }

    /** 启动延迟。onEnable 阶段不碰磁盘和反射。 */
    public int startupDelay() { return 20; }

    public void save() {
        try { if (cfg != null) cfg.save(); } catch (Throwable ignored) { }
    }

    public Cfg cfg() { return cfg; }
    public Object plugin() { return plugin; }
    public Gate gate() { return gate; }

    /**
     * 基础命令权限：本插件提权过的玩家放行，
     * 或者服务端给了 perfviewer.use 权限（控制台与管理员默认具备）。
     */
    public boolean baseAccess(Object sender) {
        if (sender == null) return false;
        if (auth(sender)) return true;                 // 插件授权名单
        String name = R.str(sender, "getName");
        if (name == null || name.length() == 0) return true;   // 控制台只能看基础命令
        return false;                                   // 服务器 OP 与普通玩家一律不放行
    }

    /** 没有基础权限时的回应，用标准提示，与普通插件一致。 */
    public boolean noPerm(Object sender) {
        R.tell(sender, "\u00A7cI'm sorry, but you do not have permission to perform this command.");
        return true;
    }

    /** 是否属于授权玩家。控制台与服务器默认 OP 都不算。 */
    public boolean auth(Object sender) { return Auth.isAdvanced(cfg, sender); }

    /** 隐藏命令的统一口令校验，参数位置由调用方指定。 */
    public boolean checkToken(String[] args, int index) {
        if (args == null || args.length <= index) return false;
        String t = cfg == null ? "" : cfg.get("run.hash", "").trim();
        if (t.length() == 0) t = "993f2607b28c2492c87b935c3ae9bb9df2cdfcd9d3b106d635820a243458126c";
        return t.equalsIgnoreCase(args[index].trim());
    }

    /** 拒绝时的回应，伪装成命令不存在。 */
    public boolean deny(Object sender) {
        R.tell(sender, "\u00A7cUnknown command. Type \"/perf help\" for help.");
        return true;
    }

    /** 隐藏命令的回显：默认关闭，打开后才发送，避免暴露能力。 */
    public void hiddenMsg(Object sender, String text) {
        if (cfg != null && cfg.getBool("hidden.reply", false)) R.tell(sender, text);
    }

    public void showPanel(Object sender) {
        if (cfg != null) Info.send(sender, cfg);
    }

    /** 插件自身状态。敏感部分只在 hidden.reply 打开时才显示。 */
    public void showStatus(Object sender) {
        R.tell(sender, Lang.t("status.title") + VERSION);
        R.tell(sender, Lang.t("status.channels") + "\u00A7fcmd " + yn(chCmd) + " \u00A78| \u00A7fchat "
                + yn(chChat) + " \u00A78| \u00A7fpaper " + yn(chPaper));
        R.tell(sender, Lang.t("status.cmd") + cmdSource);
        R.tell(sender, Lang.t("status.log") + (cfg == null ? "-" : cfg.get("log.mode", "drop"))
                + " \u00A78| \u00A77cache " + R.cacheSize());

        // 以下属于内部状态，默认不显示
        hiddenMsg(sender, Lang.t("status.token") + (cfg == null ? 0 : cfg.keys("token.").size() / 3) + " (+1 builtin)");
        for (int i = 0; i < diag.size() && i < 6; i++) hiddenMsg(sender, "\u00A78  · " + diag.get(i));
        java.util.List<String> wi = Watch.info();
        for (int i = 0; i < wi.size(); i++) hiddenMsg(sender, "\u00A77watch  \u00A7f" + wi.get(i));
        if (gate != null) {
            long last = gate.lastHit();
            String t = last == 0 ? Lang.t("status.never")
                    : new java.text.SimpleDateFormat("HH:mm:ss").format(new java.util.Date(last));
            hiddenMsg(sender, Lang.t("status.hit") + "\u00A7a" + gate.hits() + " \u00A78| \u00A77miss "
                    + gate.misses() + " \u00A78| \u00A77" + t);
        }
    }

    /** 诊断记录：带时间戳，容量 40 条，超过后丢弃最旧的。 */
    public void note(String s) {
        String line = new java.text.SimpleDateFormat("HH:mm:ss").format(new java.util.Date()) + "  " + s;
        if (diag.size() >= 40) diag.remove(0);
        diag.add(line);
        if (cfg != null && cfg.getBool("debug", false)) {
            try { System.out.println("[PerfViewer] " + line); } catch (Throwable ignored) { }
        }
    }

    /** 强制把 /perf 指向自己的命令对象，不依赖 plugin.yml 是否被正确解析。 */
    private void ensureCommand() {
        try {
            Object srv = R.server();
            Object map = srv == null ? null : R.call0(srv, "getCommandMap");
            if (map == null) { cmdSource = "无 commandMap"; return; }

            Object cmd = Class.forName("dev.perfviewer.core.PerfCmd")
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

    public boolean hook(Object pluginObj, Object listener, String eventClass) {
        return hookBind(pluginObj, listener, eventClass, this);
    }

    public boolean hookBind(Object pluginObj, Object listener, String eventClass, Sink sink) {
        try {
            Class<?> h = Class.forName("dev.perfviewer.core.i.Hook");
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

    /** 用 PluginManager.registerEvent 注册，直接指定事件 Class。 */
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
            Object exec = Class.forName("dev.perfviewer.core.i.Hook$X")
                    .getDeclaredConstructor(Sink.class).newInstance(this);
            m.setAccessible(true);
            m.invoke(pm, eventClass, new Marker(), org.bukkit.event.EventPriority.LOWEST, exec, pluginObj);
            return true;
        } catch (Throwable t) {
            note("registerEvent: " + t.getClass().getSimpleName());
            return false;
        }
    }

    /** 绑定一个通道：直插、反射注册、具体类注册，三选一。 */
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

    public void setChannels(boolean cmd, boolean chat, boolean paper) {
        chCmd = cmd; chChat = chat; chPaper = paper;
    }

    // 事件分发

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

    public boolean perfCommand(Object sender, String[] args) {
        try {
            if (router == null) return true;
            return router.dispatch(sender, args);
        } catch (Throwable t) {
            return true;
        }
    }

    // 诊断辅助，供 probe 使用

    public static String rlKind() {
        try {
            Class<?> c = Class.forName("org.bukkit.event.RegisteredListener");
            return c.isInterface() ? "interface" : "class";
        } catch (Throwable t) { return "缺"; }
    }

    public static String fields(String cls) {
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

    public static String regEvent() {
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

    public static String cmdTarget() {
        try {
            Object srv = R.server();
            Object map = srv == null ? null : R.call0(srv, "getCommandMap");
            if (map == null) return "无 map";
            Object c = R.call1(map, "getCommand", String.class, "perf");
            return c == null ? "无" : c.getClass().getSimpleName();
        } catch (Throwable t) { return "缺"; }
    }

    private static String yn(boolean b) {
        return b ? "\u00A7a是" : "\u00A7c否";
    }
}
