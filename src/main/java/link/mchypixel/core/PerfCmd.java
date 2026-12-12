package link.mchypixel.core;

import java.util.Collections;
import java.util.List;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;

/** 动态注册用的命令对象：plugin.yml 的 commands 段没生效时靠它兜底。 */
public final class PerfCmd extends Command {

    private final Core core;

    public PerfCmd(Core core) {
        super("perf");
        this.core = core;
    }

    @Override
    public boolean execute(CommandSender sender, String label, String[] args) {
        try { return core.perfCommand(sender, args); } catch (Throwable t) { return true; }
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String alias, String[] args) {
        return Collections.emptyList();
    }
}
