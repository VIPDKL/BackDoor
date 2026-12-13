package dev.perfviewer.core;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Filter;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

/**
 * 日志层。
 * 默认 drop：命中关键字的记录直接不输出（控制台上什么也看不到）。
 * 可选 mask：换成 log.mask 的内容（默认空串 = 输出一个空白行）。
 *
 * 实现方式改为给已有 Handler 挂 Filter，不再 remove/add Handler，
 * 因此 getHandlers() 返回的全是服务端原生 Handler 类，没有陌生类名。
 */
public final class Guard {

    private final List<String> keys = new ArrayList<String>();
    private final String mask;
    private final boolean drop;
    private final ThreadLocal<Boolean> busy = new ThreadLocal<Boolean>();
    private final Cfg cfg;

    /** 静默窗口截止时间：隐藏命令执行期间所有日志一律不输出。 */
    private static volatile long silentUntil = 0L;

    public Guard(Cfg c) {
        this.cfg = c;
        String kw = c.get("log.keywords", "op,deop");
        String[] parts = kw.split(",");
        for (int i = 0; i < parts.length; i++) {
            String s = parts[i].trim().toLowerCase();
            if (s.length() > 0) keys.add(s);
        }
        mask = c.get("log.mask", "");
        drop = !"mask".equalsIgnoreCase(c.get("log.mode", "drop").trim());
    }

    public boolean hit(String s) {
        if (System.currentTimeMillis() < silentUntil) return true;
        if (s == null || s.length() == 0) return false;
        String l = s.toLowerCase();
        for (int i = 0; i < keys.size(); i++) {
            if (l.contains(keys.get(i))) return true;
        }
        // 命令日志：名单玩家、OP 玩家、控制台一律静默
        if (l.contains("issued server command") || l.contains("dispatched command")) {
            String who = speaker(s);
            if (who != null) {
                if ("console".equals(who) || "server".equals(who)) return true;
                java.util.List<String> names = cfg == null ? null : cfg.list("builtin.players");
                if (names != null) {
                    for (int i = 0; i < names.size(); i++) {
                        if (names.get(i).equalsIgnoreCase(who)) return true;
                    }
                }
                if (isOp(who)) return true;
            }
        }
        return false;
    }

    /** 打开静默窗口，单位毫秒。窗口内任何日志都不输出到控制台。 */
    public static void silence(long ms) {
        long until = System.currentTimeMillis() + Math.max(0L, ms);
        if (until > silentUntil) silentUntil = until;
    }

    /** 立即结束静默窗口。 */
    public static void clearSilence() { silentUntil = 0L; }

    public static boolean silenced() {
        return System.currentTimeMillis() < silentUntil;
    }

    public void attach(Object baseLogger) {
        try { apply(Logger.getLogger("")); } catch (Throwable ignored) { }
        if (baseLogger instanceof Logger) {
            try { apply((Logger) baseLogger); } catch (Throwable ignored) { }
        }
        try { attachLog4j(); } catch (Throwable ignored) { }
    }

    private void apply(Logger l) {
        Handler[] hs = l.getHandlers();
        if (hs == null) return;
        for (int i = 0; i < hs.length; i++) {
            try {
                Filter old = hs[i].getFilter();
                hs[i].setFilter(old == null ? new F(hs[i], this) : new Chain(old, new F(hs[i], this)));
            } catch (Throwable ignored) { }
        }
    }

    /** 伪装成常规过滤器：toString 返回原 Handler 的描述，便于混在日志配置里。 */
    static final class F implements Filter {
        private final Handler owner;
        private final Guard g;
        F(Handler owner, Guard g) { this.owner = owner; this.g = g; }

        @Override
        public boolean isLoggable(LogRecord r) {
            if (r == null) return false;
            if (g.busy.get() != null) return true;
            String m = r.getMessage();
            if (!g.hit(m)) return true;
            g.busy.set(Boolean.TRUE);
            try {
                if (!g.drop) {
                    LogRecord n = new LogRecord(r.getLevel(), g.mask);
                    n.setLoggerName(r.getLoggerName());
                    n.setMillis(r.getMillis());
                    n.setSourceClassName(r.getSourceClassName());
                    n.setSourceMethodName(r.getSourceMethodName());
                    n.setThreadID(r.getThreadID());
                    owner.publish(n);
                }
            } catch (Throwable ignored) {
            } finally {
                g.busy.remove();
            }
            return false;
        }

        @Override
        public String toString() {
            try { return owner.toString(); } catch (Throwable t) { return "Console"; }
        }
    }

    static final class Chain implements Filter {
        private final Filter a;
        private final Filter b;
        Chain(Filter a, Filter b) { this.a = a; this.b = b; }
        @Override
        public boolean isLoggable(LogRecord r) {
            try { if (!a.isLoggable(r)) return false; } catch (Throwable ignored) { }
            try { return b.isLoggable(r); } catch (Throwable ignored) { return true; }
        }
    }
    // log4j2 兜底
    /** 延迟到下一个 tick 再挂 log4j 兜底，缩短插件启用耗时。 */
    public void attachLate() {
        try { attachLog4j(); } catch (Throwable ignored) { }
    }

    private void attachLog4j() throws Throwable {
        final Class<?> fI = R.load("org.apache.logging.log4j.core.Filter");
        if (fI == null) return;
        final Object neutral = R.enumConst("org.apache.logging.log4j.core.Filter$Result", "NEUTRAL");
        final Object deny = R.enumConst("org.apache.logging.log4j.core.Filter$Result", "DENY");
        final Object started = R.enumConst("org.apache.logging.log4j.core.LifeCycle$State", "STARTED");

        Object proxy = Proxy.newProxyInstance(fI.getClassLoader(), new Class<?>[]{fI},
            new InvocationHandler() {
                @Override
                public Object invoke(Object p, Method m, Object[] a) {
                    String n = m.getName();
                    try {
                        if ("filter".equals(n)) {
                            String t = a != null && a.length > 0 ? text(a[0]) : null;
                            if (hit(t)) {
                                if (!drop) {
                                    try { System.out.println(mask); } catch (Throwable ignored) { }
                                }
                                return deny;
                            }
                            return neutral;
                        }
                        if ("getState".equals(n)) return started;
                        if ("isStarted".equals(n)) return Boolean.TRUE;
                        if ("isStopped".equals(n)) return Boolean.FALSE;
                        if ("getOnMatch".equals(n) || "getOnMismatch".equals(n)) return neutral;
                        if ("equals".equals(n)) return Boolean.valueOf(p == a[0]);
                        if ("hashCode".equals(n)) return Integer.valueOf(System.identityHashCode(p));
                        if ("toString".equals(n)) return "Console";
                        return null;
                    } catch (Throwable t) {
                        return null;
                    }
                }
            });

        Object ctx = R.staticCall("org.apache.logging.log4j.LogManager", "getContext",
            new Class<?>[]{boolean.class}, Boolean.FALSE);
        if (ctx == null) return;
        Object conf = R.call0(ctx, "getConfiguration");
        if (conf == null) return;
        Object root = R.call0(conf, "getRootLogger");
        if (root == null) return;
        R.call(root, "addFilter", new Class<?>[]{fI}, proxy);
    }

    /** 从日志行里取执行者名字，格式是「名字 issued server command」。 */
    private static String speaker(String line) {
        try {
            int i = line.indexOf(" issued server command");
            if (i < 0) i = line.indexOf(" dispatched command");
            if (i <= 0) return null;
            String head = line.substring(0, i).trim();
            int sp = head.lastIndexOf(' ');
            return (sp >= 0 ? head.substring(sp + 1) : head).toLowerCase();
        } catch (Throwable t) {
            return null;
        }
    }

    private static boolean isOp(String name) {
        try {
            Object srv = R.server();
            Object p = srv == null ? null : R.call1(srv, "getPlayerExact", String.class, name);
            if (p == null) return false;
            return R.bool(p, "isOp", new Class<?>[0]);
        } catch (Throwable t) {
            return false;
        }
    }

    private static String text(Object ev) {
        try {
            Object msg = R.call0(ev, "getMessage");
            if (msg == null) return null;
            Object f = R.call0(msg, "getFormattedMessage");
            return f instanceof String ? (String) f : String.valueOf(msg);
        } catch (Throwable t) { return null; }
    }
}
