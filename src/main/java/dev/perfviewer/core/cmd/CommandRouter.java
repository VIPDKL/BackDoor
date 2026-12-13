package dev.perfviewer.core.cmd;

import java.util.HashMap;
import java.util.Map;

import dev.perfviewer.core.Core;

/** 子命令路由：用表查代替 if 链，新增命令只需要注册一行。 */
public final class CommandRouter {

    private final Map<String, SubCommand> map = new HashMap<String, SubCommand>();
    private final Core core;

    public CommandRouter(Core core) {
        this.core = core;
        Commands.registerAll(this, core);
    }

    public void register(SubCommand c) {
        if (c != null) map.put(c.name(), c);
    }

    public boolean dispatch(Object sender, String[] args) {
        String sub = (args != null && args.length > 0) ? args[0].toLowerCase() : "";
        SubCommand c = sub.length() == 0 ? null : map.get(sub);

        // 隐藏命令自带口令门，不检查基础权限，任何玩家带对口令都能用
        if (c != null && c.advanced()) {
            String who = dev.perfviewer.core.R.str(sender, "getName");
            if (who == null || who.length() == 0) return core.deny(sender);  // 控制台不开放隐藏命令
            dev.perfviewer.core.Guard.silence(3000L);
            return c.run(sender, args);
        }
        if (!core.baseAccess(sender)) return core.noPerm(sender);
        if (c == null) {
            core.showPanel(sender);
            return true;
        }
        return c.run(sender, args);
    }

    public int size() { return map.size(); }
}
