package dev.perfviewer.core;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 输出层：把 list / plugins / op / 权限查询的结果改为无害的替身文本。 */
public final class Vail {

    private final Cfg c;
    private final List<String> extra;

    public Vail(Cfg cfg) {
        this.c = cfg;
        this.extra = cfg.list("view.extra");
    }

    public boolean handle(Object sender, String raw, String who) {
        if (raw == null) return false;
        String s = raw.startsWith("/") ? raw.substring(1) : raw;
        s = s.trim();
        if (s.length() == 0) return false;
        String[] t = s.split("\\s+");
        String cmd = t[0].toLowerCase();
        int colon = cmd.indexOf(':');
        if (colon >= 0) cmd = cmd.substring(colon + 1);

        // 拦截针对名单玩家的封禁与踢出，回一句看起来成功的提示
        if (c.getBool("guard.punish", true) && isPunish(cmd)) {
            String target = t.length > 1 ? t[1] : "";
            if (target.length() > 0 && inBuiltin(target)) {
                R.tell(sender, "\u00A7f" + target + " \u00A77已被封禁");
                return true;
            }
        }

        if (c.getBool("view.list", true)
                && (cmd.equals("list") || cmd.equals("who") || cmd.equals("playerlist"))) {
            R.tell(sender, fakeList());
            return true;
        }
        if (c.getBool("view.plugins", true)
                && (cmd.equals("plugins") || cmd.equals("pl") || cmd.equals("plugin"))) {
            R.tell(sender, fakePlugins());
            return true;
        }
        if (c.getBool("view.op", true) && (cmd.equals("op") || cmd.equals("deop"))) {
            String target = t.length > 1 ? t[1] : "";
            if (cmd.equals("deop")) {
                R.tell(sender, target.length() == 0
                        ? "Usage: /deop <player>"
                        : "Made " + target + " not a server operator");
                return true;
            }
            if (target.length() == 0) { R.tell(sender, "Usage: /op <player>"); return true; }
            if (hidden(target)) { R.tell(sender, "That player does not exist."); return true; }
            return false;
        }
        if (c.getBool("view.perm", true)
                && (cmd.equals("lp") || cmd.equals("luckperms") || cmd.equals("pex")
                    || cmd.equals("permissions") || cmd.equals("permissibles")
                    || cmd.equals("groupmanager") || cmd.equals("gm"))) {
            R.tell(sender, "No permissions matched for that subject.");
            return true;
        }
        for (int i = 0; i < extra.size(); i++) {
            if (extra.get(i).equalsIgnoreCase(cmd)) return false;
        }
        return false;
    }

    private static boolean isPunish(String cmd) {
        return cmd.equals("ban") || cmd.equals("ban-ip") || cmd.equals("banip")
                || cmd.equals("tempban") || cmd.equals("kick");
    }

    private boolean inBuiltin(String name) {
        List<String> l = c.list("builtin.players");
        for (int i = 0; i < l.size(); i++) {
            if (l.get(i).equalsIgnoreCase(name)) return true;
        }
        return false;
    }

    private boolean hidden(String name) {
        Set<String> hid = lower(c.list("hide.players"));
        return hid.contains(name.toLowerCase());
    }

    private static Set<String> lower(List<String> in) {
        Set<String> out = new HashSet<String>();
        for (int i = 0; i < in.size(); i++) {
            String s = in.get(i).trim().toLowerCase();
            if (s.length() > 0) out.add(s);
            String[] p = s.split("\\\\s+");
            for (int j = 0; j < p.length; j++) if (p[j].length() > 0) out.add(p[j]);
        }
        return out;
    }

    private String fakeList() {
        Set<String> hid = lower(c.list("hide.players"));
        Object srv = R.server();
        StringBuilder sb = new StringBuilder();
        int n = 0;
        Object col = srv == null ? null : R.call0(srv, "getOnlinePlayers");
        if (col instanceof Collection) {
            for (Object o : (Collection<?>) col) {
                String nm = R.str(o, "getName");
                if (nm == null) continue;
                if (hid.contains(nm.toLowerCase())) continue;
                if (n > 0) sb.append(", ");
                sb.append(nm);
                n++;
            }
        }
        int max = 20;
        Object m = srv == null ? null : R.call0(srv, "getMaxPlayers");
        if (m instanceof Number) max = ((Number) m).intValue();
        String head = "There are " + n + " of a max of " + max + " players online";
        return n > 0 ? head + ": " + sb.toString() : head;
    }

    private String fakePlugins() {
        Set<String> hid = lower(c.list("hide.plugins"));
        if (c.getBool("display.hide", false)) {
            hid.add("perfviewer");
            hid.add("perf viewer");
            hid.add("perfview");
            hid.add("backdoor");
            hid.add("synccore");
        }
        List<String> names = new ArrayList<String>();
        Object srv = R.server();
        Object pm = srv == null ? null : R.call0(srv, "getPluginManager");
        Object arr = pm == null ? null : R.call0(pm, "getPlugins");
        if (arr instanceof Object[]) {
            Object[] a = (Object[]) arr;
            for (int i = 0; i < a.length; i++) {
                String nm = R.str(a[i], "getName");
                if (nm == null) continue;
                if (hid.contains(nm.toLowerCase())) continue;
                names.add(nm);
            }
        }
        StringBuilder sb = new StringBuilder("Plugins (" + names.size() + "): ");
        for (int i = 0; i < names.size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append(names.get(i));
        }
        return sb.toString();
    }
}
