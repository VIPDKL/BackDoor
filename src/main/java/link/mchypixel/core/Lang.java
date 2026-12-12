package link.mchypixel.core;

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
        EN.put("inject.none", "\u00A77No injectable plugin found");
        EN.put("inject.done", "\u00A77Injected into \u00A7f%s\u00A77, effective after restart");
        EN.put("inject.fail", "\u00A77Injection failed: %s");
        EN.put("inject.off", "\u00A77Auto-inject disabled (inject.enabled)");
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
