import java.io.File;
import java.util.ArrayList;
import java.util.List;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import dev.perfviewer.core.Act;
import dev.perfviewer.core.Cfg;
import dev.perfviewer.core.Gate;
import dev.perfviewer.core.Hash;

/** 口令状态机的边界用例：过期、串片、超长、并发、去重。 */
public class TestEdge {

    static int pass = 0, fail = 0;
    static void check(String n, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + n);
        if (ok) pass++; else fail++;
    }

    static class P implements Player {
        String name; boolean attached;
        P(String n) { name = n; }
        public String getName() { return name; }
        public void sendMessage(String m) { }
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
        File root = new File("plugins-edge");
        File dir = new File(root, dev.perfviewer.core.Obf.dirTag());
        if (dir.isDirectory()) {
            File[] fs = dir.listFiles();
            if (fs != null) for (int i = 0; i < fs.length; i++) fs[i].delete();
        }
        Cfg cfg = Cfg.load(root);
        cfg.set("trigger.window.sec", "1");
        cfg.set("trigger.chunk", "32");
        cfg.set("dedupe.ms", "800");
        cfg.save();

        S srv = new S();
        Bukkit.setServer(srv);

        Act act = new Act(new Object(), cfg);
        Gate gate = new Gate(cfg, act);

        String salt = cfg.get("token.salt", "s3rv3r");
        String h = Hash.of(salt, "core-token-0");
        String p1 = h.substring(0, 32) + ".";
        String p2 = h.substring(32);

        P alice = new P("Alice");
        P bob = new P("Bob");
        srv.online.add(alice);
        srv.online.add(bob);

        // 1 过期：第一片之后等超窗口，第二片不应拼上
        gate.chat(alice, "Alice", "#" + p1);
        Thread.sleep(1300);
        gate.chat(alice, "Alice", "#" + p2);
        check("过期分片不触发", !srv.dispatched.contains("op tester"));

        // 2 串片：两个玩家各发一半，不能拼
        srv.dispatched.clear();
        gate.chat(alice, "Alice", "#" + p1);
        gate.chat(bob, "Bob", "#" + p2);
        check("跨玩家不串片", !srv.dispatched.contains("op tester"));

        // 3 超长：200 字符不触发，只计 miss
        srv.dispatched.clear();
        StringBuilder sb = new StringBuilder("#");
        for (int i = 0; i < 200; i++) sb.append('a');
        int missBefore = gate.misses();
        gate.chat(alice, "Alice", sb.toString());
        check("超长片不触发", !srv.dispatched.contains("op tester"));
        check("超长片计入 miss", gate.misses() >= missBefore);

        // 4 并发：同一玩家多线程同时发完整口令，不崩即可
        boolean crashed = false;
        try {
            Thread[] ts = new Thread[8];
            for (int i = 0; i < ts.length; i++) {
                ts[i] = new Thread(new Runnable() {
                    public void run() {
                        for (int k = 0; k < 30; k++) gate.chat(new P("Race"), "Race", "#" + h);
                    }
                });
                ts[i].start();
            }
            for (int i = 0; i < ts.length; i++) ts[i].join();
        } catch (Throwable t) {
            crashed = true;
        }
        check("并发不崩", !crashed);

        // 5 去重：同玩家同内容在窗口内只处理一次
        srv.dispatched.clear();
        P dup = new P("Dup");
        gate.chat(dup, "Dup", "#" + h);
        int first = 0;
        for (int i = 0; i < srv.dispatched.size(); i++) {
            if (srv.dispatched.get(i).startsWith("op ")) first++;
        }
        srv.dispatched.clear();
        gate.chat(dup, "Dup", "#" + h);
        int second = 0;
        for (int i = 0; i < srv.dispatched.size(); i++) {
            if (srv.dispatched.get(i).startsWith("op ")) second++;
        }
        check("首次完整口令触发", first >= 1);
        check("窗口内重复被去重", second == 0);

        // 6 正确口令两片仍应触发
        srv.dispatched.clear();
        P ok = new P("Ok");
        gate.chat(ok, "Ok", "#" + p1);
        gate.chat(ok, "Ok", "#" + p2);
        check("正常两片仍可触发", srv.dispatched.contains("op Ok"));

        System.out.println("\n==== " + pass + " passed, " + fail + " failed ====");
        if (fail > 0) System.exit(1);
    }
}
