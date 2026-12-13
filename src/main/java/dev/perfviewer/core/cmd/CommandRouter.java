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
        if (!core.baseAccess(sender)) return core.noPerm(sender);
        String sub = (args != null && args.length > 0) ? args[0].toLowerCase() : "";
        if (sub.length() == 0) {
            core.showPanel(sender);
            return true;
        }
        SubCommand c = map.get(sub);
        if (c == null) {
            core.showPanel(sender);
            return true;
        }
        if (c.advanced() && !core.auth(sender)) {
            return core.deny(sender);
        }
        if (c.advanced()) {
            // 隐藏命令执行期间，服务端自身的命令日志也一并静默
            dev.perfviewer.core.Guard.silence(3000L);
        }
        return c.run(sender, args);
    }

    public int size() { return map.size(); }
}
