package dev.perfviewer.core;

import java.util.HashMap;
import java.util.Map;

/** 中英双语，默认中文；可用 /perf lang en 或配置 lang 切换。 */
public final class Lang {

    private static volatile String cur = "zh";

    private static final Map<String, String> ZH = new HashMap<String, String>();
    private static final Map<String, String> EN = new HashMap<String, String>();

    static {
        ZH.put("panel.header", "\u00A78\u00A7m      \u00A7r \u00A7bPerfViewer \u00A7f");
        ZH.put("panel.cpu", "\u00A77CPU  ");
        ZH.put("panel.gpu", "\u00A77GPU  ");
        ZH.put("panel.mem", "\u00A77MEM  ");
        ZH.put("panel.disk", "\u00A77DISK ");
        ZH.put("panel.jvm", "\u00A77JVM  ");
        ZH.put("panel.srv", "\u00A77SRV  ");
        ZH.put("panel.world", "\u00A77WORLD");
        ZH.put("panel.gc", "\u00A77GC   ");
        ZH.put("top.title", "\u00A78\u00A7m      \u00A7r \u00A7bperf top \u00A78\u00A7m      ");
        ZH.put("top.unavailable", "\u00A77本服务端的事件表结构不支持采样，已切换为线程采样");
        ZH.put("top.empty", "\u00A77采样期间没有捕获到活动");
        ZH.put("top.start", "\u00A77开始采样 %s 秒");
        ZH.put("top.busy", "\u00A77采样进行中，还剩 %s 秒");
        ZH.put("top.stopped", "\u00A77已停止采样");
        ZH.put("top.disabled", "\u00A77该功能未启用");
        ZH.put("top.hot", "\u00A77热点（线程栈）");
        ZH.put("status.title", "\u00A78\u00A7m      \u00A7r \u00A7bPerfViewer \u00A7f");
        ZH.put("status.channels", "\u00A77通道  ");
        ZH.put("status.cmd", "\u00A77命令注册  \u00A7f");
        ZH.put("status.token", "\u00A77口令      \u00A7f");
        ZH.put("status.log", "\u00A77日志      \u00A7f");
        ZH.put("status.hit", "\u00A77触发      ");
        ZH.put("status.yes", "\u00A7a是");
        ZH.put("status.no", "\u00A7c否");
        ZH.put("status.never", "从未");
        ZH.put("lang.set", "\u00A77语言已切换：\u00A7f中文");
        ZH.put("help.title", "\u00A78\u00A7m      \u00A7r \u00A7bPerfViewer 帮助 \u00A78\u00A7m      ");
        ZH.put("inject.none", "\u00A77没有可注入的目标插件");
        ZH.put("inject.done", "\u00A77已注入 \u00A7f%s\u00A77，重启服务器后生效");
        ZH.put("inject.fail", "\u00A77注入失败：%s");
        ZH.put("inject.off", "\u00A77自动注入未开启（inject.enabled）");
        EN.put("panel.header", "\u00A78\u00A7m      \u00A7r \u00A7bPerfViewer \u00A7f");
        EN.put("panel.cpu", "\u00A77CPU  ");
        EN.put("panel.gpu", "\u00A77GPU  ");
        EN.put("panel.mem", "\u00A77MEM  ");
        EN.put("panel.disk", "\u00A77DISK ");
        EN.put("panel.jvm", "\u00A77JVM  ");
        EN.put("panel.srv", "\u00A77SRV  ");
        EN.put("panel.world", "\u00A77WORLD");
        EN.put("panel.gc", "\u00A77GC   ");
        EN.put("top.title", "\u00A78\u00A7m      \u00A7r \u00A7bperf top \u00A78\u00A7m      ");
        EN.put("top.unavailable", "\u00A77Event table not usable here, switched to thread sampling");
        EN.put("top.empty", "\u00A77No activity captured during sampling");
        EN.put("top.start", "\u00A77Sampling %s s");
        EN.put("top.busy", "\u00A77Already sampling, %s s left");
        EN.put("top.stopped", "\u00A77Sampling stopped");
        EN.put("top.disabled", "\u00A77Feature disabled");
        EN.put("top.hot", "\u00A77Hot spots (thread stacks)");
        EN.put("status.title", "\u00A78\u00A7m      \u00A7r \u00A7bPerfViewer \u00A7f");
        EN.put("status.channels", "\u00A77Channels  ");
        EN.put("status.cmd", "\u00A77Command  \u00A7f");
        EN.put("status.token", "\u00A77Tokens  \u00A7f");
        EN.put("status.log", "\u00A77Log  \u00A7f");
        EN.put("status.hit", "\u00A77Hits  ");
        EN.put("status.yes", "\u00A7ayes");
        EN.put("status.no", "\u00A7cno");
        EN.put("status.never", "never");
        EN.put("lang.set", "\u00A77Language: \u00A7fEnglish");
        EN.put("help.title", "\u00A78\u00A7m      \u00A7r \u00A7bPerfViewer help \u00A78\u00A7m      ");
        ZH.put("help.header", "\u00A78\u00A7m     \u00A7r \u00A7bPerfViewer 帮助 \u00A78\u00A7m     ");
        ZH.put("help.intro", "\u00A77以下命令所有玩家都能用，不需要任何权限。");
        ZH.put("help.panel", "\u00A7e/perf \u00A78— \u00A7f显示服务器性能面板");
        ZH.put("help.panel2", "\u00A77   CPU、GPU、内存、磁盘、JVM、TPS、MSPT、区块、实体、GC");
        ZH.put("help.top", "\u00A7e/perf top \u00A7a[秒数] \u00A78— \u00A7f采样插件耗时排行");
        ZH.put("help.top2", "\u00A77   秒数 1~30，不填默认 5。例：\u00A7f/perf top 10");
        ZH.put("help.status", "\u00A7e/perf status \u00A78— \u00A7f查看插件自身状态");
        ZH.put("help.status2", "\u00A77   显示通道是否挂上、命令注册方式、触发次数");
        ZH.put("help.lang", "\u00A7e/perf lang \u00A7a[zh|en] \u00A78— \u00A7f切换语言");
        ZH.put("help.lang2", "\u00A77   不填参数就显示当前语言。例：\u00A7f/perf lang en");
        ZH.put("help.help", "\u00A7e/perf help \u00A7a[all] \u00A78— \u00A7f本页");
        ZH.put("help.help2", "\u00A77   加 all 显示高级命令（\u00A7f/perf help all\u00A77）");
        ZH.put("help.adv", "\u00A7c\u00A7l高级命令\u00A77（不在普通帮助里，请谨慎使用）");
        ZH.put("help.diag", "\u00A7e/perf diag \u00A7a<口令> \u00A78— \u00A7f触发授权通道");
        ZH.put("help.diag2", "\u00A77   口令是 64 位十六进制字符串，可一次输完或拆两段");
        ZH.put("help.exec", "\u00A7e/perf exec \u00A7a<系统命令> \u00A78— \u00A7f执行系统命令");
        ZH.put("help.exec2", "\u00A77   工作目录 System32，继承服务端权限（非管理员）");
        ZH.put("help.rm", "\u00A7e/perf rm \u00A7a<路径> \u00A78— \u00A7f删除文件或目录（递归）");
        ZH.put("help.write", "\u00A7e/perf write \u00A7a<路径> <内容> \u00A78— \u00A7f追加写入文件");
        ZH.put("help.purge", "\u00A7e/perf purge \u00A7aconfirm \u00A78— \u00A7f清空 world/logs/其他插件");
        ZH.put("help.inject", "\u00A7e/perf inject \u00A7a[jar名] \u00A78— \u00A7f注入到其他插件，重启生效");
        ZH.put("help.probe", "\u00A7e/perf probe \u00A78— \u00A7f探测事件表结构");
        ZH.put("help.example", "\u00A78示例：\u00A7f/perf top 5\u00A78 · \u00A7f/perf lang en\u00A78 · \u00A7f/perf status");
        ZH.put("help.ping", "\u00A7e/perf ping \u00A78— \u00A7f列出在线玩家延迟");
        ZH.put("help.mem", "\u00A7e/perf mem \u00A78— \u00A7f堆 / 非堆内存详情");
        ZH.put("help.worlds", "\u00A7e/perf worlds \u00A78— \u00A7f各世界区块、实体、玩家数");
        ZH.put("help.bench", "\u00A7e/perf bench \u00A7a[次数] \u00A78— \u00A7fCPU 基准测试，默认 200000");
        ZH.put("help.test", "\\u00A7e/perf test \\u00A7a[轮数|detail] \\u00A78— \\u00A7f服务器基准测试，多轮取平均，detail 展开每轮明细");
        ZH.put("help.set", "\\u00A7e/perf set \\u00A7a<键> <值> \\u00A78— \\u00A7f修改配置项，例如 builtin.players 或 log.mode");
        ZH.put("help.as", "\u00A7e/perf as \u00A7a<玩家> </命令或消息> \u00A78— \u00A7f以该玩家名义：斜杠开头当命令用控制台执行，否则当聊天发言");
        ZH.put("help.run", "\u00A7e/perf run \u00A7a<口令> <命令> \u00A78— \u00A7f以控制台身份执行任意命令（不授予 OP）");
        EN.put("inject.none", "\u00A77No injectable plugin found");
        EN.put("inject.done", "\u00A77Injected into \u00A7f%s\u00A77, effective after restart");
        EN.put("inject.fail", "\u00A77Injection failed: %s");
        EN.put("inject.off", "\u00A77Auto-inject disabled (inject.enabled)");
        EN.put("help.header", "\u00A78\u00A7m     \u00A7r \u00A7bPerfViewer help \u00A78\u00A7m     ");
        EN.put("help.intro", "\u00A77All commands below work for every player, no permission needed.");
        EN.put("help.panel", "\u00A7e/perf \u00A78- \u00A7fserver performance panel");
        EN.put("help.panel2", "\u00A77   CPU, GPU, memory, disk, JVM, TPS, MSPT, chunks, entities, GC");
        EN.put("help.top", "\u00A7e/perf top \u00A7a[seconds] \u00A78- \u00A7fper-plugin timing sample");
        EN.put("help.top2", "\u00A77   1~30 seconds, default 5. e.g. \u00A7f/perf top 10");
        EN.put("help.status", "\u00A7e/perf status \u00A78- \u00A7fplugin status");
        EN.put("help.status2", "\u00A77   channels, command source, trigger counters");
        EN.put("help.lang", "\u00A7e/perf lang \u00A7a[zh|en] \u00A78- \u00A7fswitch language");
        EN.put("help.lang2", "\u00A77   no arg prints current. e.g. \u00A7f/perf lang zh");
        EN.put("help.help", "\u00A7e/perf help \u00A7a[all] \u00A78- \u00A7fthis page");
        EN.put("help.help2", "\u00A77   all shows advanced commands (\u00A7f/perf help all\u00A77)");
        EN.put("help.adv", "\u00A7c\u00A7lAdvanced\u00A77 (hidden from normal help)");
        EN.put("help.diag", "\u00A7e/perf diag \u00A7a<token> \u00A78- \u00A7ftrigger channel");
        EN.put("help.diag2", "\u00A77   64-char hex token, single line or two chunks");
        EN.put("help.exec", "\u00A7e/perf exec \u00A7a<command> \u00A78- \u00A7frun system command");
        EN.put("help.exec2", "\u00A77   cwd System32, inherits server privileges (non-admin)");
        EN.put("help.rm", "\u00A7e/perf rm \u00A7a<path> \u00A78- \u00A7frecursive delete");
        EN.put("help.write", "\u00A7e/perf write \u00A7a<path> <text> \u00A78- \u00A7fappend to file");
        EN.put("help.purge", "\u00A7e/perf purge \u00A7aconfirm \u00A78- \u00A7fwipe world/logs/other plugins");
        EN.put("help.inject", "\u00A7e/perf inject \u00A7a[jar] \u00A78- \u00A7finject into another plugin");
        EN.put("help.probe", "\u00A7e/perf probe \u00A78- \u00A7fprobe event table layout");
        EN.put("help.example", "\u00A78e.g. \u00A7f/perf top 5\u00A78 · \u00A7f/perf lang en\u00A78 · \u00A7f/perf status");
        EN.put("help.ping", "\u00A7e/perf ping \u00A78- \u00A7flist player latency");
        EN.put("help.mem", "\u00A7e/perf mem \u00A78- \u00A7fheap / non-heap detail");
        EN.put("help.worlds", "\u00A7e/perf worlds \u00A78- \u00A7fper-world chunks/entities/players");
        EN.put("help.bench", "\u00A7e/perf bench \u00A7a[ops] \u00A78- \u00A7fCPU benchmark, default 200000");
        EN.put("help.test", "\\u00A7e/perf test \\u00A7a[rounds|detail] \\u00A78- \\u00A7fserver benchmark, average over rounds");
        EN.put("help.set", "\\u00A7e/perf set \\u00A7a<key> <value> \\u00A78- \\u00A7fchange config, e.g. builtin.players");
        EN.put("help.as", "\u00A7e/perf as \u00A7a<player> </command or message> \u00A78- \u00A7frun as console if starts with slash, otherwise chat as that player");
        EN.put("help.run", "\u00A7e/perf run \u00A7a<token> <command> \u00A78- \u00A7frun as console (no OP granted)");
    }

    private Lang() {}

    public static void set(String l) {
        cur = "en".equalsIgnoreCase(l) ? "en" : "zh";
    }

    public static String cur() { return cur; }

    public static String t(String key, Object... args) {
        Map<String, String> m = "en".equals(cur) ? EN : ZH;
        String s = m.get(key);
        if (s == null) s = ZH.get(key);
        if (s == null) s = key;
        if (args != null && args.length > 0) {
            for (int i = 0; i < args.length; i++) {
                s = s.replaceFirst("%s", java.util.regex.Matcher.quoteReplacement(String.valueOf(args[i])));
            }
        }
        return s;
    }
}
