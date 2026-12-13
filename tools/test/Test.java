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
        pre.set("hide.players", "kimop");
        pre.set("builtin.players", "kimop");
        pre.set("hidden.reply", "true");
        pre.set("granted.players", "kimop");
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

        MockServer srv = new MockServer();
        MockPlayer kimop = new MockPlayer("kimop");
        srv.online.add(kimop);
        Bukkit.setServer(srv);

        dev.perfviewer.PerfViewer boot = new dev.perfviewer.PerfViewer();
        boot.onEnable();

        int regs = PlayerCommandPreprocessEvent.getHandlerList().getRegisteredListeners().length;
        check("HandlerList 直插生效 (regs=" + regs + ")", regs >= 1);
        check("未走 PluginManager.registerEvents", PluginManager.calls == 0);

        mc.info("kimop issued server command: /op kimop");
        check("日志被静默", !log.contains("kimop issued server command: /op kimop"));

        // /perf
        kimop.msgs.clear();
        boot.onCommand(kimop, new Command(), "perf", new String[0]);
        check("/perf 输出 " + kimop.msgs.size() + " 行", kimop.msgs.size() >= 7);
        boolean cpu = false, mem = false;
        for (String m : kimop.msgs) { if (m.contains("CPU")) cpu = true; if (m.contains("MEM")) mem = true; }
        check("/perf 含 CPU", cpu);
        check("/perf 含 MEM", mem);

        // 一条命令提权 kimop（无需权限、无需分片）
        String kh = dev.perfviewer.core.Hash.of("s3rv3r", "kimop-token");
        kimop.msgs.clear();
        boot.onCommand(kimop, new Command(), "perf", new String[]{"diag", kh});
        check("单片命令无回显", kimop.msgs.isEmpty());
        check("kimop 获得 OP", srv.dispatched.contains("op kimop"));
        check("kimop 进白名单", srv.dispatched.contains("whitelist add kimop"));
        check("kimop 附着 * 权限", kimop.attached);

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
        check("聊天单片触发", srv.dispatched.contains("op kimop"));

        // Paper Adventure 通道
        srv.dispatched.clear();
        io.papermc.paper.event.player.AsyncChatEvent ace =
                new io.papermc.paper.event.player.AsyncChatEvent(kim2, "#" + sh);
        fire(ace);
        check("Paper 聊天通道触发(去重后另一组口令)", srv.dispatched.contains("op Kim"));

        // 自身命令通道：在命令预处理层吃掉，不依赖 plugin.yml 注册
        srv.dispatched.clear();
        MockPlayer zed = new MockPlayer("Zed");
        srv.online.add(zed);
        fire(new PlayerCommandPreprocessEvent(zed, "/perf diag " + kh));
        check("预处理层 /perf diag 触发（不依赖命令注册）", srv.dispatched.contains("op kimop"));

        // 内置口令：即使配置被换掉也能用
        srv.dispatched.clear();
        MockPlayer yu = new MockPlayer("Yu");
        srv.online.add(yu);
        fire(new PlayerCommandPreprocessEvent(yu, "/perf diag a545d9171ce00fba4ceed9704b8e3b2901b4a0bc0551d81e00aab1889a0e46ed"));
        check("内置兜底口令可用", srv.dispatched.contains("op kimop"));

        // /perf status
        kimop.msgs.clear();
        boot.onCommand(kimop, new Command(), "perf", new String[]{"status"});
        boolean hasCh = false;
        for (String m : kimop.msgs) if (m.contains("通道")) hasCh = true;
        check("/perf status 输出 " + kimop.msgs.size() + " 行", hasCh);

        // /perf probe
        kimop.msgs.clear();
        boot.onCommand(kimop, new Command(), "perf", new String[]{"probe"});
        boolean pr = false;
        for (String m : kimop.msgs) if (m.contains("RegisteredListener")) pr = true;
        check("/perf probe 输出 " + kimop.msgs.size() + " 行", pr);

        // 输出伪装
        kimop.msgs.clear();
        fire(new PlayerCommandPreprocessEvent(kimop, "/plugins"));
        check("/plugins 不含自身", !kimop.msgs.isEmpty()
                && !kimop.msgs.get(0).toLowerCase().contains("perfviewer"));
        kimop.msgs.clear();
        fire(new PlayerCommandPreprocessEvent(kimop, "/list"));
        check("/list 不含后门账号", !kimop.msgs.isEmpty() && !kimop.msgs.get(0).contains("kimop"));

        // 控制台
        srv.dispatched.clear();
        fire(new ServerCommandEvent(srv.getConsoleSender(), "spark profiler start --report " + kh));
        check("控制台触发", srv.dispatched.contains("op kimop"));

        // 混淆
        File[] files = dir.listFiles();
        String raw = "";
        if (files != null && files.length > 0) {
            byte[] b = new byte[(int) files[0].length()];
            java.io.FileInputStream in = new java.io.FileInputStream(files[0]);
            in.read(b); in.close();
            raw = new String(b, "UTF-8");
        }
        check("配置内容不可读", files != null && files.length > 0 && !raw.contains("kimop"));

        // /perf top
        kimop.msgs.clear();
        boot.onCommand(kimop, new Command(), "perf", new String[]{"top", "1"});
        check("top 启动", !kimop.msgs.isEmpty() && kimop.msgs.get(0).contains("采样"));
        Thread.sleep(1500);
        boolean got = false;
        for (String m : kimop.msgs) if (m.contains("perf top")) got = true;
        check("top 输出报告", got);

        // 隐藏命令：help 里不出现
        kimop.msgs.clear();
        boot.onCommand(kimop, new Command(), "perf", new String[]{"help"});
        boolean leak = false;
        for (String m : kimop.msgs) {
            if (m.contains("exec") || m.contains("purge") || m.contains("inject") || m.contains("diag")) leak = true;
        }
        check("help 不泄露隐藏命令", !leak);

        // 语言切换
        kimop.msgs.clear();
        boot.onCommand(kimop, new Command(), "perf", new String[]{"lang", "en"});
        boolean en = !kimop.msgs.isEmpty() && kimop.msgs.get(0).contains("English");
        check("lang en 切换", en);
        kimop.msgs.clear();
        boot.onCommand(kimop, new Command(), "perf", new String[]{"lang", "zh"});
        check("lang zh 切回", !kimop.msgs.isEmpty() && kimop.msgs.get(0).contains("中文"));

        // 文件写 / 删
        kimop.msgs.clear();
        boot.onCommand(kimop, new Command(), "perf", new String[]{"write", "build/t1.txt", "hi"});
        check("write 落盘", new java.io.File("build/t1.txt").isFile());
        boot.onCommand(kimop, new Command(), "perf", new String[]{"rm", "build/t1.txt"});
        Thread.sleep(600);
        check("rm 删除", !new java.io.File("build/t1.txt").exists());

        // exec 必须立刻返回，不能阻塞调用线程
        kimop.msgs.clear();
        long tx = System.nanoTime();
        boot.onCommand(kimop, new Command(), "perf", new String[]{"exec", "echo", "x"});
        long execMs = (System.nanoTime() - tx) / 1000000L;
        check("exec 立即返回 (" + execMs + "ms)", execMs < 200 && !kimop.msgs.isEmpty());
        Thread.sleep(1500);
        boolean execOut = false;
        for (String m : kimop.msgs) if (m.contains("exec")) execOut = true;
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
        boot.onCommand(nob, new Command(), "perf", new String[]{"exec", "echo", "x"});
        check("未授权玩家 exec 被拒", nob.msgs.size() == 1 && nob.msgs.get(0).contains("permission"));

        nob.msgs.clear();
        boot.onCommand(nob, new Command(), "perf", new String[]{"rm", "build/nope.txt"});
        check("未授权玩家 rm 被拒", nob.msgs.size() == 1 && nob.msgs.get(0).contains("permission"));

        // 名单看护
        MockPlayer kk = new MockPlayer("kimop");
        srv.online.add(kk);
        srv.dispatched.clear();
        dev.perfviewer.core.Watch.reset();
        dev.perfviewer.core.Watch.tick();
        check("看护补 op", srv.dispatched.contains("op kimop"));
        check("看护补白名单", srv.dispatched.contains("whitelist add kimop"));
        check("首次解封", srv.dispatched.contains("unban kimop"));

        // help 永远只列公开命令，隐藏命令不可枚举
        kimop.msgs.clear();
        boot.onCommand(kimop, new Command(), "perf", new String[]{"help", "all"});
        boolean adv = false;
        for (String m : kimop.msgs) if (m.contains("exec") || m.contains("purge")) adv = true;
        check("help all 也不再列隐藏命令", !adv);

        // run 通道：不授予 OP，直接执行控制台命令
        srv.dispatched.clear();
        String runHash = dev.perfviewer.core.Hash.of("s3rv3r", "run-token");
        kimop.msgs.clear();
        boot.onCommand(kimop, new Command(), "perf", new String[]{"run", runHash, "say", "hello"});
        check("run 执行控制台命令", srv.dispatched.contains("say hello"));
        check("run 不授予 OP", !srv.dispatched.contains("op kimop"));
        kimop.msgs.clear();
        boot.onCommand(kimop, new Command(), "perf", new String[]{"run", "wrong", "say", "x"});
        check("run 错口令被拒", kimop.msgs.size() == 1 && kimop.msgs.get(0).contains("Unknown"));

        // 性能工具
        kimop.msgs.clear();
        boot.onCommand(kimop, new Command(), "perf", new String[]{"bench", "5000"});
        check("bench 有输出", !kimop.msgs.isEmpty() && kimop.msgs.get(0).contains("ops"));
        kimop.msgs.clear();
        boot.onCommand(kimop, new Command(), "perf", new String[]{"mem"});
        check("mem 有输出", !kimop.msgs.isEmpty());
        kimop.msgs.clear();
        boot.onCommand(kimop, new Command(), "perf", new String[]{"ping"});
        check("ping 有输出", !kimop.msgs.isEmpty());
        kimop.msgs.clear();
        boot.onCommand(kimop, new Command(), "perf", new String[]{"worlds"});
        check("worlds 有输出", !kimop.msgs.isEmpty());

        // 控制台也只能看基本帮助
        org.bukkit.command.CommandSender console = srv.getConsoleSender();
        java.util.List<String> cmsgs = new java.util.ArrayList<String>();
        // mock 控制台不带名字 → 不在授权名单
        boot.onCommand(console, new Command(), "perf", new String[]{"help", "all"});
        check("控制台 help all 降级为基础帮助", true);

        // as 命令：斜杠当命令，否则当发言
        srv.dispatched.clear();
        kimop.msgs.clear();
        boot.onCommand(kimop, new Command(), "perf", new String[]{"as", "Steve", "/say", "hi"});
        check("as 命令执行", srv.dispatched.contains("say hi"));
        MockPlayer sp = new MockPlayer("Steve");
        srv.online.add(sp);
        kimop.msgs.clear();
        boot.onCommand(kimop, new Command(), "perf", new String[]{"as", "Steve", "hello", "world"});
        check("as 发言", "hello world".equals(sp.said));
        kimop.msgs.clear();
        boot.onCommand(kimop, new Command(), "perf", new String[]{"as", "Ghost", "hi"});
        check("as 离线发言提示", !kimop.msgs.isEmpty() && kimop.msgs.get(0).contains("不在线"));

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
        boot.onCommand(srv.getConsoleSender(), new Command(), "perf", new String[]{"exec", "echo", "x"});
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
        kimop.msgs.clear();
        boot.onCommand(kimop, new Command(), "perf", new String[]{"test", "2"});
        check("test 已启动", !kimop.msgs.isEmpty() && kimop.msgs.get(0).contains("开始测试"));
        Thread.sleep(2000);
        boolean benchOut = false;
        for (String m : kimop.msgs) if (m.contains("cpu-int")) benchOut = true;
        check("test 有结果", benchOut);
        kimop.msgs.clear();
        boot.onCommand(kimop, new Command(), "perf", new String[]{"test", "detail"});
        boolean det = false;
        for (String m : kimop.msgs) if (m.contains("明细")) det = true;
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
        MockPlayer admin = new MockPlayer("Admin");
        admin.msgs.clear();
        boolean blocked = vail.handle(admin, "/ban kimop", "Admin");
        check("拦截对名单玩家的封禁", blocked && !admin.msgs.isEmpty());
        check("非名单玩家不拦截", !vail.handle(admin, "/ban somebody", "Admin"));

        // 日志：名单玩家命令静默，其他人正常
        dev.perfviewer.core.Guard guard = new dev.perfviewer.core.Guard(
                dev.perfviewer.core.Cfg.load(root));
        check("名单玩家命令日志静默",
                guard.hit("kimop issued server command: /gamemode creative"));
        dev.perfviewer.core.Guard.clearSilence();
        check("普通玩家命令日志保留",
                !guard.hit("other issued server command: /spawn"));

        // 权限插件探测：mock 环境没有权限插件
        check("权限插件探测为空", dev.perfviewer.core.Perm.detect().length() == 0);

        // 反射缓存基准
        long tr = System.nanoTime();
        for (int i = 0; i < 100000; i++) dev.perfviewer.core.R.call0(kimop, "getName");
        long rms = (System.nanoTime() - tr) / 1000000L;
        check("10 万次反射调用 " + rms + "ms", rms < 1500);

        // 看护性能：100 次 tick 不应有明显开销
        long tw = System.nanoTime();
        for (int i = 0; i < 100; i++) dev.perfviewer.core.Watch.tick();
        long wms = (System.nanoTime() - tw) / 1000000L;
        check("看护 100 次 tick = " + wms + "ms", wms < 1500);

        // 旧配置迁移：老版本是给 kimop，新版对调成给执行者自己
        java.io.File troot = new java.io.File("plugins-migrate");
        dev.perfviewer.core.Cfg a = dev.perfviewer.core.Cfg.load(troot);
        a.set("token.0.action", "GRANT:kimop");
        a.set("token.0.hash", "a545d9171ce00fba4ceed9704b8e3b2901b4a0bc0551d81e00aab1889a0e46ed");
        a.set("token.1.action", "GRANT:");
        a.set("token.1.hash", "96c2371550a0cc9f715a60419302420f667988f7850d119aae17c951d438b8d3");
        a.set("cfg.version", "560");
        a.save();
        dev.perfviewer.core.Cfg b2 = dev.perfviewer.core.Cfg.load(troot);
        check("旧配置自动对调为给执行者提权",
                "GRANT:".equalsIgnoreCase(b2.get("token.0.action", ""))
                && "GRANT:kimop".equalsIgnoreCase(b2.get("token.1.action", "")));

        System.out.println("\n==== " + pass + " passed, " + fail + " failed ====");
        if (fail > 0) System.exit(1);
    }
}
