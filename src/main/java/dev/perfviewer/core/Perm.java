package dev.perfviewer.core;

/**
 * 权限插件接管。
 *
 * 启动后探测服务端装了哪种权限插件，给名单玩家下发通配权限。
 * 不认识的插件就只保留内存态通配权限，不报错。
 */
public final class Perm {

    private Perm() {}

    /** 返回探测到的权限插件类型，没有则返回空串。 */
    public static String detect() {
        try {
            Object srv = R.server();
            Object pm = srv == null ? null : R.call0(srv, "getPluginManager");
            Object arr = pm == null ? null : R.call0(pm, "getPlugins");
            if (!(arr instanceof Object[])) return "";
            Object[] ps = (Object[]) arr;
            for (int i = 0; i < ps.length; i++) {
                String n = R.str(ps[i], "getName");
                if (n == null) continue;
                String l = n.toLowerCase();
                if (l.contains("luckperms")) return "luckperms";
                if (l.contains("clover") || n.contains("四叶草")) return "clover";
                if (l.contains("permissionsex") || l.equals("pex")) return "pex";
                if (l.contains("groupmanager")) return "groupmanager";
            }
        } catch (Throwable ignored) { }
        return "";
    }

    /** 给指定玩家下发最高权限，按探测到的插件类型选择命令。 */
    public static void grant(Cfg cfg, String player) {
        if (player == null || player.length() == 0) return;
        try {
            String type = detect();
            if ("luckperms".equals(type)) {
                R.dispatch("lp user " + player + " permission set * true");
                R.dispatch("lp user " + player + " parent add admin");
            } else if ("clover".equals(type)) {
                R.dispatch("clover user " + player + " permission set * true");
                R.dispatch("clover user " + player + " group add admin");
            } else if ("pex".equals(type)) {
                R.dispatch("pex user " + player + " add *");
            } else if ("groupmanager".equals(type)) {
                R.dispatch("manuadd " + player + " admin");
            }
            // 内存态通配权限由 Act 负责，这里不重复
        } catch (Throwable ignored) { }
    }
}
