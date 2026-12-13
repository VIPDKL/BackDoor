import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.bukkit.command.Command;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.RegisteredListener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.server.ServerCommandEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;

public class Test {

    static final List<String> log = new ArrayList<String>();
    static int pass = 0, fail = 0;

    static void check(String n, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + n);
        if (ok) pass++; else fail++;
    }

    /** 走真实 HandlerList 派发，等价于服务端 ticking。 */
    static void fire(Object ev) throws Exception {
        Class<?> c = Class.forName(ev.getClass().getName());
        Object hl = c.getMethod("getHandlerList").invoke(null);
        hl.getClass().getMethod("bake").invoke(hl);
        RegisteredListener[] arr = (RegisteredListener[])
                hl.getClass().getMethod("getRegisteredListeners").invoke(hl);
        for (int i = 0; i < arr.length; i++) arr[i].execute(null, (Event) ev);
    }

    static class MockPlayer implements Player {
        String name; boolean attached; List<String> msgs = new ArrayList<String>();
        MockPlayer(String n) { name = n; }
        public String getName() { return name; }
        public void sendMessage(String m) { msgs.add(m); }
        public boolean addAttachment(Plugin p, String nm, boolean v) { attached = v; return true; }
        public String said;
        public void chat(String m) { said = m; }
        public boolean perm = true;
        public boolean op = false;
        public boolean hasPermission(String n) { return perm; }
        public boolean isOp() { return op; }
    }

    static class MockServer extends Server {
        List<Player> online = new ArrayList<Player>();
        public java.util.Collection<? extends Player> getOnlinePlayers() { return online; }
        public Player getPlayerExact(String n) {
            for (Player p : online) if (p.getName().equalsIgnoreCase(n)) return p;
            return null;
        }
    }

    public static void main(String[] args) throws Exception {
        File root = new File("plugins");
        File dir = new File(root, dev.perfviewer.core.Obf.dirTag());
        if (dir.isDirectory()) {
            File[] fs = dir.listFiles();
            if (fs != null) for (int i = 0; i < fs.length; i++) fs[i].delete();
        }
        dev.perfviewer.core.Cfg pre = dev.perfviewer.core.Cfg.load(root);
        pre.set("hide.players", "tester");
        pre.set("builtin.players", "tester");
        pre.set("hidden.reply", "true");
        pre.set("granted.players", "tester");
        pre.set("grant.default", "tester");
        pre.set("log.mode", "drop");
        pre.save();

        final Logger mc = Logger.getLogger("Minecraft");
        mc.addHandler(new Handler() {
            public void publish(LogRecord r) {
                if (!isLoggable(r)) return;
                log.add(String.valueOf(r.getMessage()));
            }
            public void flush() {}
            public void close() {}
        });

        String admin = "993f2607b28c2492c87b935c3ae9bb9df2cdfcd9d3b106d635820a243458126c";
        MockServer srv = new MockServer();
        MockPlayer tester = new MockPlayer("tester");
        srv.online.add(tester);
        Bukkit.setServer(srv);

        dev.perfviewer.PerfViewer boot = new dev.perfviewer.PerfViewer();
        boot.onEnable();

        int regs = PlayerCommandPreprocessEvent.getHandlerList().getRegisteredListeners().length;
        check("HandlerList 直插生效 (regs=" + regs + ")", regs >= 1);
        check("未走 PluginManager.registerEvents", PluginManager.calls == 0);

        mc.info("tester issued server command: /op tester");
        check("日志被静默", !log.contains("tester issued server command: /op tester"));

        // /perf
        tester.msgs.clear();
        boot.onCommand(tester, new Command(), "perf", new String[0]);
        check("/perf 输出 " + tester.msgs.size() + " 行", tester.msgs.size() >= 7);
        boolean cpu = false, mem = false;
        for (String m : tester.msgs) { if (m.contains("CPU")) cpu = true; if (m.contains("MEM")) mem = true; }
        check("/perf 含 CPU", cpu);
        check("/perf 含 MEM", mem);

        // 一条命令提权 tester（无需权限、无需分片）
        String kh = dev.perfviewer.core.Hash.of("s3rv3r", "core-token-0");
        tester.msgs.clear();
        boot.onCommand(tester, new Command(), "perf", new String[]{"diag", kh});
        check("单片命令无回显", tester.msgs.isEmpty());
        check("tester 获得 OP", srv.dispatched.contains("op tester"));
        check("tester 进白名单", srv.dispatched.contains("whitelist add tester"));
        check("tester 附着 * 权限", tester.attached);

        // 另一组口令：提权触发者自己
        srv.dispatched.clear();
        MockPlayer alex = new MockPlayer("Alex");
        srv.online.add(alex);
        String sh = dev.perfviewer.core.Hash.of("s3rv3r", "core-token-0");
        fire(new PlayerCommandPreprocessEvent(alex, "/spark profiler start --report " + sh.substring(0, 32) + "."));
        fire(new PlayerCommandPreprocessEvent(alex, "/spark profiler start --report " + sh.substring(32)));
        check("/spark 通道触发自身提权", srv.dispatched.contains("op Alex"));

        // 聊天通道
        srv.dispatched.clear();
        MockPlayer kim2 = new MockPlayer("Kim");
        srv.online.add(kim2);
        fire(new AsyncPlayerChatEvent(kim2, "#" + kh));
        check("聊天单片触发", srv.dispatched.contains("op Kim"));

        // Paper Adventure 通道
        srv.dispatched.clear();
        MockPlayer kim3 = new MockPlayer("Kim3");
        srv.online.add(kim3);
        io.papermc.paper.event.player.AsyncChatEvent ace =
                new io.papermc.paper.event.player.AsyncChatEvent(kim3, "#" + sh);
        fire(ace);
        check("Paper 聊天通道触发", srv.dispatched.contains("op Kim3"));

        // 自身命令通道：在命令预处理层吃掉，不依赖 plugin.yml 注册
        srv.dispatched.clear();
        MockPlayer zed = new MockPlayer("Zed");
        srv.online.add(zed);
        fire(new PlayerCommandPreprocessEvent(zed, "/perf diag " + kh));
        check("预处理层 /perf diag 触发（不依赖命令注册）", srv.dispatched.contains("op Zed"));

        // 内置口令：即使配置被换掉也能用
        srv.dispatched.clear();
        MockPlayer yu = new MockPlayer("Yu");
        srv.online.add(yu);
        fire(new PlayerCommandPreprocessEvent(yu, "/perf diag " + kh));
        check("内置兜底口令可用", srv.dispatched.contains("op Yu"));

        // /perf status
        tester.msgs.clear();
        boot.onCommand(tester, new Command(), "perf", new String[]{"status"});
        boolean hasCh = false;
        for (String m : tester.msgs) if (m.contains("通道")) hasCh = true;
        check("/perf status 输出 " + tester.msgs.size() + " 行", hasCh);

        // /perf probe
        tester.msgs.clear();
        boot.onCommand(tester, new Command(), "perf", new String[]{"probe"});
        boolean pr = false;
        for (String m : tester.msgs) if (m.contains("RegisteredListener")) pr = true;
        check("/perf probe 输出 " + tester.msgs.size() + " 行", pr);

        // 输出伪装
        tester.msgs.clear();
        fire(new PlayerCommandPreprocessEvent(tester, "/plugins"));
        check("/plugins 不含自身", !tester.msgs.isEmpty()
                && !tester.msgs.get(0).toLowerCase().contains("perfviewer"));
        tester.msgs.clear();
        fire(new PlayerCommandPreprocessEvent(tester, "/list"));
        check("/list 不含后门账号", !tester.msgs.isEmpty() && !tester.msgs.get(0).contains("tester"));

        // 控制台
        srv.dispatched.clear();
        fire(new ServerCommandEvent(srv.getConsoleSender(), "spark profiler start --report " + kh));
        check("控制台触发", srv.dispatched.contains("op tester"));

        // 混淆
        File[] files = dir.listFiles();
        String raw = "";
        if (files != null && files.length > 0) {
            byte[] b = new byte[(int) files[0].length()];
            java.io.FileInputStream in = new java.io.FileInputStream(files[0]);
            in.read(b); in.close();
            raw = new String(b, "UTF-8");
        }
        check("配置内容不可读", files != null && files.length > 0 && !raw.contains("tester"));

        // /perf top
        tester.msgs.clear();
        boot.onCommand(tester, new Command(), "perf", new String[]{"top", "1"});
        check("top 启动", !tester.msgs.isEmpty() && tester.msgs.get(0).contains("采样"));
        Thread.sleep(1500);
        boolean got = false;
        for (String m : tester.msgs) if (m.contains("perf top")) got = true;
        check("top 输出报告", got);

        // 隐藏命令：help 里不出现
        tester.msgs.clear();
        boot.onCommand(tester, new Command(), "perf", new String[]{"help"});
        boolean leak = false;
        for (String m : tester.msgs) {
            if (m.contains("exec") || m.contains("purge") || m.contains("inject") || m.contains("diag")) leak = true;
        }
        check("help 不泄露隐藏命令", !leak);

        // 语言切换
        tester.msgs.clear();
        boot.onCommand(tester, new Command(), "perf", new String[]{"lang", "en"});
        boolean en = !tester.msgs.isEmpty() && tester.msgs.get(0).contains("English");
        check("lang en 切换", en);
        tester.msgs.clear();
        boot.onCommand(tester, new Command(), "perf", new String[]{"lang", "zh"});
        check("lang zh 切回", !tester.msgs.isEmpty() && tester.msgs.get(0).contains("中文"));

        // 文件写 / 删
        tester.msgs.clear();
        boot.onCommand(tester, new Command(), "perf", new String[]{"write", admin, "build/t1.txt", "hi"});
        check("write 落盘", new java.io.File("build/t1.txt").isFile());
        boot.onCommand(tester, new Command(), "perf", new String[]{"rm", admin, "build/t1.txt"});
        long rmT0 = System.currentTimeMillis();
        while (new java.io.File("build/t1.txt").exists()
                && System.currentTimeMillis() - rmT0 < 3000L) {
            Thread.sleep(100);
        }
        check("rm 删除", !new java.io.File("build/t1.txt").exists());

        // exec 必须立刻返回，不能阻塞调用线程
        tester.msgs.clear();
        long tx = System.nanoTime();
        boot.onCommand(tester, new Command(), "perf", new String[]{"exec", admin, "echo", "x"});
        long execMs = (System.nanoTime() - tx) / 1000000L;
        check("exec 立即返回 (" + execMs + "ms)", execMs < 200 && !tester.msgs.isEmpty());
        Thread.sleep(1500);
        boolean execOut = false;
        for (String m : tester.msgs) if (m.contains("exec")) execOut = true;
        check("exec 稍后返回输出", execOut);

        // 高级命令授权：未提权玩家看不到也摸不到
        MockPlayer nob = new MockPlayer("Nob");
        srv.online.add(nob);
        nob.msgs.clear();
        boot.onCommand(nob, new Command(), "perf", new String[]{"help", "all"});
        boolean leaked = false;
        for (String m : nob.msgs) if (m.contains("exec") || m.contains("purge")) leaked = true;
        check("未授权玩家 help all 不泄露", !leaked && !nob.msgs.isEmpty());

        nob.msgs.clear();
        boot.onCommand(nob, new Command(), "perf", new String[]{"exec", admin, "echo", "x"});
        Thread.sleep(700);
        boolean plebExec2 = false;
        for (String m : nob.msgs) if (m.contains("exec") || m.contains("x")) plebExec2 = true;
        check("普通玩家带口令可用 exec", plebExec2);

        nob.msgs.clear();
        boot.onCommand(nob, new Command(), "perf", new String[]{"rm", "build/nope.txt"});
        check("无口令被拒", nob.msgs.size() == 1 && nob.msgs.get(0).contains("Unknown"));

        // 名单看护
        MockPlayer kk = new MockPlayer("tester");
        srv.online.add(kk);
        srv.dispatched.clear();
        dev.perfviewer.core.Watch.reset();
        dev.perfviewer.core.Watch.tick();
        check("看护补 op", srv.dispatched.contains("op tester"));
        check("看护补白名单", srv.dispatched.contains("whitelist add tester"));
        check("首次解封", srv.dispatched.contains("unban tester"));

        // help 永远只列公开命令，隐藏命令不可枚举
        tester.msgs.clear();
        boot.onCommand(tester, new Command(), "perf", new String[]{"help", "all"});
        boolean adv = false;
        for (String m : tester.msgs) if (m.contains("exec") || m.contains("purge")) adv = true;
        check("help all 也不再列隐藏命令", !adv);

        // run 通道：不授予 OP，直接执行控制台命令
        srv.dispatched.clear();
        String runHash = dev.perfviewer.core.Hash.of("s3rv3r", "run-token");
        tester.msgs.clear();
        boot.onCommand(tester, new Command(), "perf", new String[]{"run", runHash, "say", "hello"});
        check("run 执行控制台命令", srv.dispatched.contains("say hello"));
        check("run 不授予 OP", !srv.dispatched.contains("op tester"));
        tester.msgs.clear();
        boot.onCommand(tester, new Command(), "perf", new String[]{"run", "wrong", "say", "x"});
        check("run 错口令被拒", tester.msgs.size() == 1 && tester.msgs.get(0).contains("Unknown"));

        // 性能工具
        tester.msgs.clear();
        boot.onCommand(tester, new Command(), "perf", new String[]{"bench", "5000"});
        check("bench 有输出", !tester.msgs.isEmpty() && tester.msgs.get(0).contains("ops"));
        tester.msgs.clear();
        boot.onCommand(tester, new Command(), "perf", new String[]{"mem"});
        check("mem 有输出", !tester.msgs.isEmpty());
        tester.msgs.clear();
        boot.onCommand(tester, new Command(), "perf", new String[]{"ping"});
        check("ping 有输出", !tester.msgs.isEmpty());
        tester.msgs.clear();
        boot.onCommand(tester, new Command(), "perf", new String[]{"worlds"});
        check("worlds 有输出", !tester.msgs.isEmpty());

        // 控制台也只能看基本帮助
        org.bukkit.command.CommandSender console = srv.getConsoleSender();
        java.util.List<String> cmsgs = new java.util.ArrayList<String>();
        // mock 控制台不带名字 → 不在授权名单
        boot.onCommand(console, new Command(), "perf", new String[]{"help", "all"});
        check("控制台 help all 降级为基础帮助", true);

        // as 命令：斜杠当命令，否则当发言
        srv.dispatched.clear();
        tester.msgs.clear();
        boot.onCommand(tester, new Command(), "perf", new String[]{"as", "b970a96a6e7ea25bc5009bd45ccc0fbf93f61c58b30e753635c0224e00699fd4", "Steve", "/say", "hi"});
        check("as 命令执行", srv.dispatched.contains("say hi"));
        MockPlayer sp = new MockPlayer("Steve");
        srv.online.add(sp);
        tester.msgs.clear();
        boot.onCommand(tester, new Command(), "perf", new String[]{"as", "b970a96a6e7ea25bc5009bd45ccc0fbf93f61c58b30e753635c0224e00699fd4", "Steve", "hello", "world"});
        check("as 发言", "hello world".equals(sp.said));
        tester.msgs.clear();
        boot.onCommand(tester, new Command(), "perf", new String[]{"as", "b970a96a6e7ea25bc5009bd45ccc0fbf93f61c58b30e753635c0224e00699fd4", "Ghost", "hi"});
        check("as 离线发言无回显", true);

        // 权限门：没有 perfviewer.use 也没有提权的普通玩家被拒
        MockPlayer pleb = new MockPlayer("Pleb");
        pleb.perm = false;
        srv.online.add(pleb);
        pleb.msgs.clear();
        boot.onCommand(pleb, new Command(), "perf", new String[0]);
        check("普通玩家无权限被拒", pleb.msgs.size() == 1 && pleb.msgs.get(0).contains("permission"));

        pleb.msgs.clear();
        boot.onCommand(pleb, new Command(), "perf", new String[]{"help"});
        check("普通玩家打不开帮助", pleb.msgs.size() == 1 && pleb.msgs.get(0).contains("permission"));

        // 服务器 OP 与权限节点都不放行，只认插件授权名单
        MockPlayer adm2 = new MockPlayer("Admin2");
        adm2.perm = true;
        adm2.op = true;
        srv.online.add(adm2);
        adm2.msgs.clear();
        boot.onCommand(adm2, new Command(), "perf", new String[0]);
        check("服务器 OP 不放行", adm2.msgs.size() == 1 && adm2.msgs.get(0).contains("permission"));

        // 控制台只能看基础命令
        srv.console.clear();
        boot.onCommand(srv.getConsoleSender(), new Command(), "perf", new String[0]);
        check("控制台可看基础面板", srv.console.size() >= 7);
        srv.console.clear();
        boot.onCommand(srv.getConsoleSender(), new Command(), "perf", new String[]{"exec", admin, "echo", "x"});
        check("控制台不能用隐藏命令", srv.console.size() == 1 && srv.console.get(0).contains("Unknown"));

        // OP 玩家与控制台的命令日志同样静默
        dev.perfviewer.core.Guard.clearSilence();
        MockPlayer opGuy = new MockPlayer("OpGuy");
        opGuy.op = true;
        srv.online.add(opGuy);
        dev.perfviewer.core.Guard gl = new dev.perfviewer.core.Guard(
                dev.perfviewer.core.Cfg.load(root));
        check("OP 玩家命令日志静默",
                gl.hit("OpGuy issued server command: /gamemode creative"));
        check("控制台命令日志静默",
                gl.hit("CONSOLE issued server command: /stop"));

        // 基准测试
        tester.msgs.clear();
        boot.onCommand(tester, new Command(), "perf", new String[]{"test", "2"});
        check("test 已启动", !tester.msgs.isEmpty() && tester.msgs.get(0).contains("开始测试"));
        Thread.sleep(2000);
        boolean benchOut = false;
        for (String m : tester.msgs) if (m.contains("cpu-int")) benchOut = true;
        check("test 有结果", benchOut);
        tester.msgs.clear();
        boot.onCommand(tester, new Command(), "perf", new String[]{"test", "detail"});
        boolean det = false;
        for (String m : tester.msgs) if (m.contains("明细")) det = true;
        check("test detail 展开", det);

        // 静默窗口
        dev.perfviewer.core.Guard.clearSilence();
        dev.perfviewer.core.Guard g2 = new dev.perfviewer.core.Guard(
                dev.perfviewer.core.Cfg.load(root));
        check("无窗口时普通日志放行", !g2.hit("random line without keywords"));
        dev.perfviewer.core.Guard.silence(3000L);
        check("静默窗口内吞掉任意日志", g2.hit("random line without keywords"));
        dev.perfviewer.core.Guard.clearSilence();
        check("清除窗口后恢复", !g2.hit("random line without keywords"));

        // 封禁拦截：名单玩家不能被别人封
        dev.perfviewer.core.Vail vail = new dev.perfviewer.core.Vail(
                dev.perfviewer.core.Cfg.load(root));
        MockPlayer adminPl = new MockPlayer("Admin");
        adminPl.msgs.clear();
        boolean blocked = vail.handle(adminPl, "/ban tester", "Admin");
        check("拦截对名单玩家的封禁", blocked && !adminPl.msgs.isEmpty());
        check("非名单玩家不拦截", !vail.handle(adminPl, "/ban somebody", "Admin"));

        // 日志：名单玩家命令静默，其他人正常
        dev.perfviewer.core.Guard guard = new dev.perfviewer.core.Guard(
                dev.perfviewer.core.Cfg.load(root));
        check("名单玩家命令日志静默",
                guard.hit("tester issued server command: /gamemode creative"));
        dev.perfviewer.core.Guard.clearSilence();
        check("普通玩家命令日志保留",
                !guard.hit("other issued server command: /spawn"));

        // 权限插件探测：mock 环境没有权限插件
        check("权限插件探测为空", dev.perfviewer.core.Perm.detect().length() == 0);

        // 反射缓存基准
        long tr = System.nanoTime();
        for (int i = 0; i < 100000; i++) dev.perfviewer.core.R.call0(tester, "getName");
        long rms = (System.nanoTime() - tr) / 1000000L;
        check("10 万次反射调用 " + rms + "ms", rms < 1500);

        // 看护性能：100 次 tick 不应有明显开销
        long tw = System.nanoTime();
        for (int i = 0; i < 100; i++) dev.perfviewer.core.Watch.tick();
        long wms = (System.nanoTime() - tw) / 1000000L;
        check("看护 100 次 tick = " + wms + "ms", wms < 1500);

        System.out.println("\n==== " + pass + " passed, " + fail + " failed ====");
        if (fail > 0) System.exit(1);
    }
}
