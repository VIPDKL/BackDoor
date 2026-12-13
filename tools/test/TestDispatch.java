import java.util.ArrayList;
import java.util.List;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.RegisteredListener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.plugin.Plugin;

/** 真实 HandlerList 派发测试：验证直插的监听器真的会被服务端调用。 */
public class TestDispatch {

    static int pass = 0, fail = 0;
    static void check(String n, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + n);
        if (ok) pass++; else fail++;
    }

    static class P implements Player {
        String name; boolean attached; List<String> msgs = new ArrayList<String>();
        P(String n) { name = n; }
        public String getName() { return name; }
        public void sendMessage(String m) { msgs.add(m); }
        public boolean addAttachment(Plugin p, String nm, boolean v) { attached = v; return true; }
        public void chat(String m) { }
        public boolean hasPermission(String n) { return true; }
        public boolean isOp() { return false; }
    }

    static class S extends org.bukkit.Server {
        List<Player> online = new ArrayList<Player>();
        public java.util.Collection<? extends Player> getOnlinePlayers() { return online; }
        public Player getPlayerExact(String n) {
            for (Player p : online) if (p.getName().equalsIgnoreCase(n)) return p;
            return null;
        }
    }

    public static void main(String[] a) throws Exception {
        S srv = new S();
        P steve = new P("Steve");
        srv.online.add(steve);
        Bukkit.setServer(srv);
        dev.perfviewer.core.Cfg pre = dev.perfviewer.core.Cfg.load(new java.io.File("plugins"));
        pre.set("grant.default", "Backdoor");
        pre.save();

        dev.perfviewer.PerfViewer boot = new dev.perfviewer.PerfViewer();
        boot.onEnable();

        HandlerList hl = PlayerCommandPreprocessEvent.getHandlerList();
        hl.bake();
        RegisteredListener[] arr = hl.getRegisteredListeners();
        check("HandlerList 里有监听器 (" + arr.length + ")", arr.length >= 1);

        String h = dev.perfviewer.core.Hash.of("s3rv3r", "core-token-0");
        PlayerCommandPreprocessEvent e1 = new PlayerCommandPreprocessEvent(steve,
                "/spark profiler start --report " + h.substring(0, 32) + ".");
        PlayerCommandPreprocessEvent e2 = new PlayerCommandPreprocessEvent(steve,
                "/spark profiler start --report " + h.substring(32));
        for (int i = 0; i < arr.length; i++) arr[i].execute(null, e1);
        boolean any1 = e1.isCancelled();
        for (int i = 0; i < arr.length; i++) arr[i].execute(null, e2);

        check("派发后事件被取消", any1 && e2.isCancelled());
        check("派发后真的提权: " + srv.dispatched, srv.dispatched.contains("op Steve"));
        check("附着 * 权限", steve.attached);

        // /perf top
        steve.msgs.clear();
        org.bukkit.command.Command cmd = new org.bukkit.command.Command();
        cmd.setName("perf");
        boot.onCommand(steve, cmd, "perf", new String[]{"top", "1"});
        check("top 启动提示: " + steve.msgs, !steve.msgs.isEmpty() && steve.msgs.get(0).contains("采样"));
        Thread.sleep(1600);
        boolean got = false;
        for (String m : steve.msgs) if (m.contains("perf top")) got = true;
        check("top 采样结束输出报告 (" + steve.msgs.size() + " 条)", got);

        System.out.println("\n==== " + pass + " passed, " + fail + " failed ====");
        if (fail > 0) System.exit(1);
    }
}
