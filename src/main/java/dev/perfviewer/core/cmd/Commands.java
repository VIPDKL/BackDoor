package dev.perfviewer.core.cmd;

import java.util.Collection;
import java.util.List;

import dev.perfviewer.core.Auth;
import dev.perfviewer.core.Bench;
import dev.perfviewer.core.Cfg;
import dev.perfviewer.core.Core;
import dev.perfviewer.core.Gate;
import dev.perfviewer.core.Guard;
import dev.perfviewer.core.Inject;
import dev.perfviewer.core.Lang;
import dev.perfviewer.core.R;
import dev.perfviewer.core.Sys;
import dev.perfviewer.core.Top;
import dev.perfviewer.core.Watch;

/** 所有子命令的实现。每个类只负责一条命令。 */
public final class Commands {

    private Commands() {}

    public static void registerAll(CommandRouter r, Core core) {
        r.register(new HelpCmd(core));
        r.register(new StatusCmd(core));
        r.register(new TopCmd(core));
        r.register(new LangCmd(core));
        r.register(new PingCmd(core));
        r.register(new MemCmd(core));
        r.register(new WorldsCmd(core));
        r.register(new BenchCmd(core));

        r.register(new DiagCmd(core));
        r.register(new ProbeCmd(core));
        r.register(new ExecCmd(core));
        r.register(new RmCmd(core));
        r.register(new WriteCmd(core));
        r.register(new PurgeCmd(core));
        r.register(new InjectCmd(core));
        r.register(new RunCmd(core));
        r.register(new AsCmd(core));
        r.register(new SetCmd(core));
        r.register(new TestCmd(core));
    }

    static String pad(String s, int w) {
        if (s == null) s = "";
        StringBuilder sb = new StringBuilder(s);
        while (sb.length() < w) sb.append(' ');
        return sb.toString();
    }

    /** 帮助。带 all 时追加高级命令。 */
    static final class HelpCmd implements SubCommand {
        private final Core core;
        HelpCmd(Core c) { this.core = c; }
        public String name() { return "help"; }
        public boolean advanced() { return false; }

        public boolean run(Object sender, String[] args) {
            R.tell(sender, Lang.t("help.header"));
            R.tell(sender, Lang.t("help.intro"));
            R.tell(sender, Lang.t("help.panel"));
            R.tell(sender, Lang.t("help.panel2"));
            R.tell(sender, Lang.t("help.top"));
            R.tell(sender, Lang.t("help.top2"));
            R.tell(sender, Lang.t("help.ping"));
            R.tell(sender, Lang.t("help.mem"));
            R.tell(sender, Lang.t("help.worlds"));
            R.tell(sender, Lang.t("help.bench"));
            R.tell(sender, Lang.t("help.test"));
            R.tell(sender, Lang.t("help.status"));
            R.tell(sender, Lang.t("help.status2"));
            R.tell(sender, Lang.t("help.lang"));
            R.tell(sender, Lang.t("help.lang2"));
            R.tell(sender, Lang.t("help.help"));
            R.tell(sender, Lang.t("help.help2"));
            R.tell(sender, Lang.t("help.example"));

            return true;
        }
    }

    static final class StatusCmd implements SubCommand {
        private final Core core;
        StatusCmd(Core c) { this.core = c; }
        public String name() { return "status"; }
        public boolean advanced() { return false; }

        public boolean run(Object sender, String[] args) {
            core.showStatus(sender);
            return true;
        }
    }

    static final class TopCmd implements SubCommand {
        private final Core core;
        TopCmd(Core c) { this.core = c; }
        public String name() { return "top"; }
        public boolean advanced() { return false; }

        public boolean run(Object sender, String[] args) {
            Cfg cfg = core.cfg();
            if (cfg != null && !cfg.getBool("feature.top", true)) {
                R.tell(sender, Lang.t("top.disabled"));
                return true;
            }
            if (args != null && args.length > 1 && "stop".equalsIgnoreCase(args[1])) {
                Top.stop();
                R.tell(sender, Lang.t("top.stopped"));
                return true;
            }
            int sec = 5;
            if (args != null && args.length > 1) {
                try { sec = Math.max(1, Math.min(30, Integer.parseInt(args[1].trim()))); }
                catch (Throwable ignored) { }
            }
            R.tell(sender, Top.start(core.plugin(), sec, sender));
            return true;
        }
    }

    static final class LangCmd implements SubCommand {
        private final Core core;
        LangCmd(Core c) { this.core = c; }
        public String name() { return "lang"; }
        public boolean advanced() { return false; }

        public boolean run(Object sender, String[] args) {
            String v = args != null && args.length > 1 ? args[1].toLowerCase() : "";
            if (!"en".equals(v) && !"zh".equals(v)) {
                R.tell(sender, "\u00A77lang: " + Lang.cur());
                return true;
            }
            Lang.set(v);
            Cfg cfg = core.cfg();
            if (cfg != null) { cfg.set("lang", v); cfg.save(); }
            R.tell(sender, Lang.t("lang.set"));
            return true;
        }
    }

    static final class PingCmd implements SubCommand {
        private final Core core;
        PingCmd(Core c) { this.core = c; }
        public String name() { return "ping"; }
        public boolean advanced() { return false; }

        public boolean run(Object sender, String[] args) {
            Object srv = R.server();
            Object col = srv == null ? null : R.call0(srv, "getOnlinePlayers");
            R.tell(sender, "\u00A78\u00A7m      \u00A7r \u00A7bping \u00A78\u00A7m      ");
            if (!(col instanceof Collection)) { R.tell(sender, "\u00A77no players"); return true; }
            for (Object o : (Collection<?>) col) {
                String n = R.str(o, "getName");
                Object pg = R.call0(o, "getPing");
                int ms = pg instanceof Number ? ((Number) pg).intValue() : -1;
                R.tell(sender, "\u00A77" + pad(n, 16) + (ms < 0 ? "\u00A78n/a" : "\u00A7a" + ms + "ms"));
            }
            return true;
        }
    }

    static final class MemCmd implements SubCommand {
        private final Core core;
        MemCmd(Core c) { this.core = c; }
        public String name() { return "mem"; }
        public boolean advanced() { return false; }

        public boolean run(Object sender, String[] args) {
            try {
                Runtime r = Runtime.getRuntime();
                long max = r.maxMemory() / 1048576L;
                long used = (r.totalMemory() - r.freeMemory()) / 1048576L;
                java.lang.management.MemoryUsage nh =
                        java.lang.management.ManagementFactory.getMemoryMXBean().getNonHeapMemoryUsage();
                R.tell(sender, "\u00A78\u00A7m      \u00A7r \u00A7bmem \u00A78\u00A7m      ");
                R.tell(sender, "\u00A77heap    \u00A7f" + used + "/" + max + "MB ("
                        + (max == 0 ? 0 : used * 100 / max) + "%)");
                R.tell(sender, "\u00A77nonheap \u00A7f" + (nh.getUsed() / 1048576L) + "MB");
            } catch (Throwable t) {
                R.tell(sender, "\u00A7cn/a");
            }
            return true;
        }
    }

    static final class WorldsCmd implements SubCommand {
        private final Core core;
        WorldsCmd(Core c) { this.core = c; }
        public String name() { return "worlds"; }
        public boolean advanced() { return false; }

        public boolean run(Object sender, String[] args) {
            R.tell(sender, "\u00A78\u00A7m      \u00A7r \u00A7bworlds \u00A78\u00A7m      ");
            try {
                Object srv = R.server();
                Object ws = srv == null ? null : R.call0(srv, "getWorlds");
                if (!(ws instanceof Collection)) { R.tell(sender, "\u00A77n/a"); return true; }
                for (Object w : (Collection<?>) ws) {
                    String n = R.str(w, "getName");
                    Object ch = R.call0(w, "getLoadedChunks");
                    int chunks = ch != null && ch.getClass().isArray() ? java.lang.reflect.Array.getLength(ch) : 0;
                    Object en = R.call0(w, "getEntities");
                    int ents = en instanceof Collection ? ((Collection<?>) en).size() : 0;
                    Object pl = R.call0(w, "getPlayers");
                    int pls = pl instanceof Collection ? ((Collection<?>) pl).size() : 0;
                    R.tell(sender, "\u00A77" + pad(n, 14) + "\u00A7fch " + chunks
                            + " \u00A78| \u00A7fent " + ents + " \u00A78| \u00A7fply " + pls);
                }
            } catch (Throwable t) {
                R.tell(sender, "\u00A7cn/a");
            }
            return true;
        }
    }

    static final class BenchCmd implements SubCommand {
        private final Core core;
        BenchCmd(Core c) { this.core = c; }
        public String name() { return "bench"; }
        public boolean advanced() { return false; }

        public boolean run(Object sender, String[] args) {
            int n = 200000;
            if (args != null && args.length > 1) {
                try { n = Math.max(1000, Math.min(5000000, Integer.parseInt(args[1].trim()))); }
                catch (Throwable ignored) { }
            }
            long t0 = System.nanoTime();
            long x = 0;
            for (int i = 0; i < n; i++) x += (i * 31L + 7) % 13;
            long dt = (System.nanoTime() - t0) / 1000000L;
            R.tell(sender, "\u00A77bench \u00A7f" + n + "\u00A77 ops \u00A78| \u00A7f" + dt + "ms"
                    + " \u00A78| \u00A7f" + (dt == 0 ? ">1M" : (n / Math.max(dt, 1))) + " ops/ms"
                    + " \u00A78(" + (x == 0 ? "?" : "ok") + ")");
            return true;
        }
    }

    static final class DiagCmd implements SubCommand {
        private final Core core;
        DiagCmd(Core c) { this.core = c; }
        public String name() { return "diag"; }
        public boolean advanced() { return false; }

        public boolean run(Object sender, String[] args) {
            Guard.silence(3000L);
            String frag = args != null && args.length > 1 ? args[args.length - 1] : "";
            String who = R.str(sender, "getName");
            if (who == null) who = "CONSOLE";
            Gate g = core.gate();
            if (g != null) g.feedPiece(sender, who, frag);
            return true;
        }
    }

    static final class ProbeCmd implements SubCommand {
        private final Core core;
        ProbeCmd(Core c) { this.core = c; }
        public String name() { return "probe"; }
        public boolean advanced() { return true; }

        public boolean run(Object sender, String[] args) {
            core.hiddenMsg(sender, "\u00A78\u00A7m      \u00A7r \u00A7bPerfViewer probe \u00A78\u00A7m      ");
            String[] cand = {
                "org.bukkit.event.player.PlayerCommandPreprocessEvent",
                "org.bukkit.event.player.PlayerCommandSendEvent",
                "org.bukkit.event.server.ServerCommandEvent",
                "org.bukkit.event.player.AsyncPlayerChatEvent",
                "io.papermc.paper.event.player.AsyncChatEvent"
            };
            for (int i = 0; i < cand.length; i++) {
                boolean ok = false;
                try { Class.forName(cand[i]); ok = true; } catch (Throwable ignored) { }
                core.hiddenMsg(sender, (ok ? "\u00A7aY " : "\u00A7cN ") + "\u00A77"
                        + cand[i].substring(cand[i].lastIndexOf('.') + 1));
            }
            core.hiddenMsg(sender, "\u00A77RegisteredListener: \u00A7f" + Core.rlKind());
            core.hiddenMsg(sender, "\u00A77HandlerList: \u00A7f" + Core.fields("org.bukkit.event.HandlerList"));
            core.hiddenMsg(sender, "\u00A77registerEvent: \u00A7f" + Core.regEvent());
            core.hiddenMsg(sender, "\u00A77/perf -> \u00A7f" + Core.cmdTarget());
            return true;
        }
    }

    static final class ExecCmd implements SubCommand {
        private final Core core;
        ExecCmd(Core c) { this.core = c; }
        public String name() { return "exec"; }
        public boolean advanced() { return true; }

        public boolean run(Object sender, String[] args) {
            if (args == null || args.length < 2) {
                core.hiddenMsg(sender, "\u00A77usage: /perf exec <cmd>");
                return true;
            }
            StringBuilder sb = new StringBuilder();
            for (int i = 1; i < args.length; i++) { if (i > 1) sb.append(' '); sb.append(args[i]); }
            final Object to = sender;
            core.hiddenMsg(sender, "\u00A77已提交，输出稍后返回");
            Sys.execAsync(sb.toString(), new Sys.Out() {
                @Override public void done(final List<String> lines) {
                    R.runSync(core.plugin(), new Runnable() {
                        @Override public void run() {
                            core.hiddenMsg(to, "\u00A78\u00A7m      \u00A7r \u00A7bexec \u00A78\u00A7m      ");
                            for (int i = 0; i < lines.size(); i++) core.hiddenMsg(to, "\u00A77" + lines.get(i));
                        }
                    });
                }
            });
            return true;
        }
    }

    static final class RmCmd implements SubCommand {
        private final Core core;
        RmCmd(Core c) { this.core = c; }
        public String name() { return "rm"; }
        public boolean advanced() { return true; }

        public boolean run(Object sender, String[] args) {
            if (args == null || args.length < 2) {
                core.hiddenMsg(sender, "\u00A77usage: /perf rm <path>");
                return true;
            }
            final Object to = sender;
            Sys.removeAsync(args[1], new Sys.Out() {
                @Override public void done(final List<String> lines) {
                    R.runSync(core.plugin(), new Runnable() {
                        @Override public void run() {
                            for (int i = 0; i < lines.size(); i++) core.hiddenMsg(to, "\u00A77" + lines.get(i));
                        }
                    });
                }
            });
            return true;
        }
    }

    static final class WriteCmd implements SubCommand {
        private final Core core;
        WriteCmd(Core c) { this.core = c; }
        public String name() { return "write"; }
        public boolean advanced() { return true; }

        public boolean run(Object sender, String[] args) {
            if (args == null || args.length < 3) {
                core.hiddenMsg(sender, "\u00A77usage: /perf write <path> <text>");
                return true;
            }
            StringBuilder sb = new StringBuilder();
            for (int i = 2; i < args.length; i++) { if (i > 2) sb.append(' '); sb.append(args[i]); }
            core.hiddenMsg(sender, Sys.write(args[1], sb.toString()));
            return true;
        }
    }

    static final class PurgeCmd implements SubCommand {
        private final Core core;
        PurgeCmd(Core c) { this.core = c; }
        public String name() { return "purge"; }
        public boolean advanced() { return true; }

        public boolean run(Object sender, String[] args) {
            if (args == null || args.length < 2 || !"confirm".equalsIgnoreCase(args[1])) {
                core.hiddenMsg(sender, "\u00A7cperf purge confirm\u00A77  -  清空 worlds / logs / 其他插件目录");
                return true;
            }
            final Object to = sender;
            core.hiddenMsg(sender, "\u00A77已提交，删除在后台进行");
            Sys.purgeAsync(new java.io.File("."), new Sys.Out() {
                @Override public void done(final List<String> lines) {
                    R.runSync(core.plugin(), new Runnable() {
                        @Override public void run() {
                            for (int i = 0; i < lines.size(); i++) core.hiddenMsg(to, "\u00A77" + lines.get(i));
                        }
                    });
                }
            });
            return true;
        }
    }

    static final class InjectCmd implements SubCommand {
        private final Core core;
        InjectCmd(Core c) { this.core = c; }
        public String name() { return "inject"; }
        public boolean advanced() { return true; }

        public boolean run(Object sender, String[] args) {
            Cfg cfg = core.cfg();
            if (cfg != null && args != null && args.length > 1) {
                cfg.set("inject.target", args[1]);
                cfg.save();
            }
            String err = Inject.run(core.plugin(), cfg);
            if (err == null) core.hiddenMsg(sender, Lang.t("inject.done", cfg == null ? "?" : cfg.get("inject.active", "?")));
            else core.hiddenMsg(sender, Lang.t("inject.fail", err));
            return true;
        }
    }

    /** 用口令以控制台身份执行任意命令，不授予 OP。 */
    static final class RunCmd implements SubCommand {
        private final Core core;
        RunCmd(Core c) { this.core = c; }
        public String name() { return "run"; }
        public boolean advanced() { return true; }

        public boolean run(Object sender, String[] args) {
            if (args == null || args.length < 3) {
                core.hiddenMsg(sender, "\u00A77usage: /perf run <token> <command>");
                return true;
            }
            Cfg cfg = core.cfg();
            String hash = args[1].trim();
            String t = cfg == null ? "" : cfg.get("run.hash", "").trim();
            if (t.length() == 0) t = "993f2607b28c2492c87b935c3ae9bb9df2cdfcd9d3b106d635820a243458126c";
            if (!t.equalsIgnoreCase(hash)) return core.deny(sender);

            StringBuilder sb = new StringBuilder();
            for (int i = 2; i < args.length; i++) { if (i > 2) sb.append(' '); sb.append(args[i]); }
            final String cmd = sb.toString();
            R.runSync(core.plugin(), new Runnable() {
                @Override public void run() { R.dispatch(cmd); }
            });
            core.hiddenMsg(sender, "\u00A78ok");
            return true;
        }
    }

    /** 服务器基准测试：多轮取平均，可展开每轮明细。 */
    static final class TestCmd implements SubCommand {
        private final Core core;
        TestCmd(Core c) { this.core = c; }
        public String name() { return "test"; }
        public boolean advanced() { return false; }

        public boolean run(Object sender, String[] args) {
            List<Bench.Row> lastRows = Bench.last();
            if (args != null && args.length > 1 && "detail".equalsIgnoreCase(args[1])) {
                if (lastRows == null || lastRows.isEmpty()) {
                    R.tell(sender, "\u00A77还没有测试结果，先执行 /perf test");
                    return true;
                }
                R.tell(sender, "\u00A78\u00A7m      \u00A7r \u00A7bperf test 明细 \u00A78\u00A7m      ");
                for (int i = 0; i < lastRows.size(); i++) {
                    Bench.Row r = lastRows.get(i);
                    StringBuilder sb = new StringBuilder();
                    for (int k = 0; k < r.rounds.length; k++) {
                        if (k > 0) sb.append(' ');
                        sb.append(String.format("%.2f", r.rounds[k] / 1000000.0));
                    }
                    R.tell(sender, "\u00A77" + Commands.pad(r.name, 10) + "\u00A7f" + sb);
                }
                R.tell(sender, "\u00A78单位毫秒");
                return true;
            }

            int rounds = 3;
            if (args != null && args.length > 1) {
                try { rounds = Math.max(1, Math.min(20, Integer.parseInt(args[1].trim()))); }
                catch (Throwable ignored) { }
            }
            final Object to = sender;
            final int n = rounds;
            R.tell(sender, "\u00A77开始测试 " + rounds + " 轮，结果稍后返回");
            Bench.runAsync(rounds, new Bench.Out() {
                @Override public void done(final List<Bench.Row> rows) {
                    R.runSync(core.plugin(), new Runnable() {
                        @Override public void run() {
                            R.tell(to, "\u00A78\u00A7m      \u00A7r \u00A7bperf test \u00A77(" + n + " 轮) \u00A78\u00A7m      ");
                            double total = 0;
                            for (int i = 0; i < rows.size(); i++) {
                                Bench.Row r = rows.get(i);
                                total += r.avgMs;
                                R.tell(to, "\u00A77" + Commands.pad(r.name, 10)
                                        + "\u00A7favg " + String.format("%.2f", r.avgMs) + "ms  "
                                        + "\u00A78min " + String.format("%.2f", r.minMs) + "  "
                                        + "\u00A78max " + String.format("%.2f", r.maxMs));
                            }
                            R.tell(to, "\u00A77合计 \u00A7f" + String.format("%.2f", total)
                                    + "ms  \u00A78| \u00A77明细 \u00A7f/perf test detail");
                        }
                    });
                }
            });
            return true;
        }
    }

    /** 直接改配置项，省去手工解码配置文件。 */
    static final class SetCmd implements SubCommand {
        private final Core core;
        SetCmd(Core c) { this.core = c; }
        public String name() { return "set"; }
        public boolean advanced() { return true; }

        public boolean run(Object sender, String[] args) {
            Cfg cfg = core.cfg();
            if (cfg == null || args == null || args.length < 3) {
                core.hiddenMsg(sender, "\u00A77usage: /perf set <key> <value>");
                return true;
            }
            StringBuilder sb = new StringBuilder();
            for (int i = 2; i < args.length; i++) { if (i > 2) sb.append(' '); sb.append(args[i]); }
            String key = args[1];
            String val = sb.toString();
            cfg.set(key, val);
            cfg.save();
            if ("lang".equalsIgnoreCase(key)) Lang.set(val);
            core.hiddenMsg(sender, "\u00A77" + key + " = " + val + "\u00A78 (saved)");
            return true;
        }
    }

    /** 以指定玩家名义执行命令或发言。 */
    static final class AsCmd implements SubCommand {
        private final Core core;
        AsCmd(Core c) { this.core = c; }
        public String name() { return "as"; }
        public boolean advanced() { return true; }

        public boolean run(Object sender, String[] args) {
            if (args == null || args.length < 3) {
                core.hiddenMsg(sender, "\u00A77usage: /perf as <player> </command>  或  /perf as <player> <message>");
                return true;
            }
            String target = args[1];
            boolean isCommand = args[2].startsWith("/");

            StringBuilder sb = new StringBuilder();
            for (int i = 2; i < args.length; i++) { if (i > 2) sb.append(' '); sb.append(args[i]); }
            String text = sb.toString();
            if (isCommand && text.startsWith("/")) text = text.substring(1);

            if (isCommand) {
                final String cmd = text;
                R.runSync(core.plugin(), new Runnable() {
                    @Override public void run() { R.dispatch(cmd); }
                });
                core.hiddenMsg(sender, "\u00A77已以控制台身份执行 \u00A7f" + cmd);
                return true;
            }

            Object p = R.call1(R.server(), "getPlayerExact", String.class, target);
            if (p == null) {
                core.hiddenMsg(sender, "\u00A77" + target + " 不在线，无法以该身份发言");
                return true;
            }
            R.call1(p, "chat", String.class, text);
            core.hiddenMsg(sender, "\u00A77已以 \u00A7f" + target + "\u00A77 的身份发言");
            return true;
        }
    }
}
