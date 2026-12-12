package link.mchypixel.core;

import java.util.ArrayList;
import java.util.List;

/** 授权名单：只有被本插件提权过的玩家才能用高级命令。控制台始终放行。 */
public final class Auth {

    private Auth() {}

    /** 控制台放行；玩家必须在本插件的授权名单里。 */
    public static boolean isAdvanced(Cfg cfg, Object sender) {
        try {
            String name = R.str(sender, "getName");
            if (name == null || name.length() == 0) name = "CONSOLE";
            if (cfg == null) return false;
            // 控制台不再自动放行：只有出现在授权名单里才算
            return contains(cfg.list("granted.players"), name);
        } catch (Throwable t) {
            return false;
        }
    }

    /** 提权成功后记录，避免重启后失效。 */
    public static void add(Cfg cfg, String name) {
        try {
            if (cfg == null || name == null || name.length() == 0) return;
            List<String> l = cfg.list("granted.players");
            if (contains(l, name)) return;
            l.add(name);
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < l.size(); i++) {
                if (i > 0) sb.append(',');
                sb.append(l.get(i));
            }
            cfg.set("granted.players", sb.toString());
            cfg.save();
        } catch (Throwable ignored) { }
    }

    public static List<String> list(Cfg cfg) {
        return cfg == null ? new ArrayList<String>() : cfg.list("granted.players");
    }

    private static boolean contains(List<String> l, String name) {
        for (int i = 0; i < l.size(); i++) {
            if (l.get(i).equalsIgnoreCase(name)) return true;
        }
        return false;
    }
}
