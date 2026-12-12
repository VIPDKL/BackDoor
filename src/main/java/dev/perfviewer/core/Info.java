package dev.perfviewer.core;

import java.io.File;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** 外壳功能：服务器与硬件信息。/perf 的输出。 */
final class Info {

    private static final String S = "\u00A7";

    private Info() {}

    static void send(Object sender, Cfg c) {
        List<String> out = new ArrayList<String>();
        out.add(Lang.t("panel.header") + Core.VERSION);
        out.add(Lang.t("panel.cpu") + S + "f" + cpu() + "  " + S + "8| " + S + "a" + load());
        out.add(Lang.t("panel.gpu") + S + "f" + gpu() + "  " + S + "8| " + S + "e" + os());
        out.add(Lang.t("panel.mem") + S + "f" + mem());
        out.add(Lang.t("panel.disk") + S + "f" + disk());
        out.add(Lang.t("panel.jvm") + S + "f" + jvm());
        out.add(Lang.t("panel.srv") + S + "f" + srv());
        if (c == null || c.getBool("feature.advanced", true)) {
            out.add(Lang.t("panel.world") + S + "f" + world());
            out.add(Lang.t("panel.gc") + S + "f" + gc());
        }
        for (int i = 0; i < out.size(); i++) R.tell(sender, out.get(i));
    }

    private static String cpu() {
        String m = proc("/proc/cpuinfo", "model name");
        if (m == null) m = System.getProperty("os.arch", "unknown");
        String name = m.split("@")[0].trim();
        if (name.length() > 42) name = name.substring(0, 42) + "...";
        return name + " x" + Runtime.getRuntime().availableProcessors();
    }

    private static String load() {
        try {
            Class<?> mx = Class.forName("com.sun.management.OperatingSystemMXBean");
            Object bean = ManagementFactory.getOperatingSystemMXBean();
            if (mx.isInstance(bean)) {
                Object v = call(bean, "getCpuLoad");
                if (v == null) v = call(bean, "getSystemCpuLoad");
                if (v instanceof Number) {
                    double d = ((Number) v).doubleValue();
                    if (d >= 0) return String.format("%.1f%%", d * 100.0);
                }
            }
        } catch (Throwable ignored) { }
        try {
            double l = ManagementFactory.getOperatingSystemMXBean().getSystemLoadAverage();
            if (l >= 0) return String.format("%.2f", l);
        } catch (Throwable ignored) { }
        return "n/a";
    }

    private static String gpu() {
        String v = proc("/proc/driver/nvidia/version", "Kernel Module");
        if (v == null) v = proc("/sys/class/drm/card0/device/product_name", null);
        if (v == null) v = System.getenv("GPU_MODEL");
        if (v == null) v = "Integrated graphics";
        return v.length() > 38 ? v.substring(0, 38) : v;
    }

    private static String os() {
        return System.getProperty("os.name", "?") + " " + System.getProperty("os.version", "");
    }

    private static String mem() {
        Runtime r = Runtime.getRuntime();
        long heapMax = r.maxMemory() / 1048576L;
        long heapUse = (r.totalMemory() - r.freeMemory()) / 1048576L;
        long pct = heapMax == 0 ? 0 : heapUse * 100 / heapMax;
        String s = "heap " + heapUse + "/" + heapMax + "MB (" + pct + "%)";
        String phys = "";
        try {
            Class<?> mx = Class.forName("com.sun.management.OperatingSystemMXBean");
            Object bean = ManagementFactory.getOperatingSystemMXBean();
            if (mx.isInstance(bean)) {
                Object t = call(bean, "getTotalMemorySize");
                Object f = call(bean, "getFreeMemorySize");
                if (t == null) t = call(bean, "getTotalPhysicalMemorySize");
                if (f == null) f = call(bean, "getFreePhysicalMemorySize");
                if (t instanceof Long && f instanceof Long) {
                    long tt = ((Long) t).longValue() / 1048576L;
                    long ff = ((Long) f).longValue() / 1048576L;
                    phys = "  " + S + "8| " + S + "7phys " + S + "f" + (tt - ff) + "/" + tt + "MB";
                }
            }
        } catch (Throwable ignored) { }
        return s + phys;
    }

    private static Object call(Object bean, String name) {
        try {
            java.lang.reflect.Method m = bean.getClass().getMethod(name);
            m.setAccessible(true);
            return m.invoke(bean);
        } catch (Throwable t) { return null; }
    }

    private static String disk() {
        try {
            File f = new File(".");
            long total = f.getTotalSpace() / 1073741824L;
            long free = f.getUsableSpace() / 1073741824L;
            return (total - free) + "/" + total + "GB";
        } catch (Throwable t) { return "n/a"; }
    }

    private static String jvm() {
        long up = ManagementFactory.getRuntimeMXBean().getUptime() / 1000L;
        int threads = ManagementFactory.getThreadMXBean().getThreadCount();
        return System.getProperty("java.version", "?") + "  " + S + "8| " + S + "7up "
            + (up / 3600) + "h" + ((up % 3600) / 60) + "m  " + S + "8| " + S + "7th " + threads;
    }

    private static String srv() {
        Object srv = R.server();
        int online = 0, max = 0;
        Object col = srv == null ? null : R.call0(srv, "getOnlinePlayers");
        if (col instanceof Collection) online = ((Collection<?>) col).size();
        Object m = srv == null ? null : R.call0(srv, "getMaxPlayers");
        if (m instanceof Number) max = ((Number) m).intValue();

        String tps = "n/a", mspt = "n/a";
        try {
            Object t = srv == null ? null : R.call0(srv, "getTPS");
            if (t instanceof double[]) {
                double[] d = (double[]) t;
                if (d.length >= 3) tps = String.format("%.1f/%.1f/%.1f", d[0], d[1], d[2]);
                else if (d.length > 0) tps = String.format("%.2f", d[0]);
            }
        } catch (Throwable ignored) { }
        try {
            Object t = srv == null ? null : R.call0(srv, "getAverageTickTime");
            if (t instanceof Number) mspt = String.format("%.1fms", ((Number) t).doubleValue());
        } catch (Throwable ignored) { }

        String ver = srv == null ? "?" : String.valueOf(R.call0(srv, "getBukkitVersion"));
        if (ver.length() > 20) ver = ver.substring(0, 20);
        return S + "7TPS " + S + "f" + tps + "  " + S + "8| " + S + "7MSPT " + S + "f" + mspt
            + "  " + S + "8| " + S + "7" + online + "/" + max + "  " + S + "8| " + S + "7" + ver;
    }

    /** 世界维度：已加载区块、实体数。 */
    private static String world() {
        try {
            Object srv = R.server();
            Object worlds = srv == null ? null : R.call0(srv, "getWorlds");
            if (!(worlds instanceof Collection)) return "n/a";
            Collection<?> ws = (Collection<?>) worlds;
            int chunks = 0, entities = 0, n = 0;
            for (Object w : ws) {
                n++;
                Object ch = R.call0(w, "getLoadedChunks");
                if (ch != null && ch.getClass().isArray()) chunks += java.lang.reflect.Array.getLength(ch);
                Object en = R.call0(w, "getEntities");
                if (en instanceof Collection) entities += ((Collection<?>) en).size();
            }
            return S + "7worlds " + S + "f" + n + "  " + S + "8| " + S + "7chunks " + S + "f"
                + chunks + "  " + S + "8| " + S + "7entities " + S + "f" + entities;
        } catch (Throwable t) { return "n/a"; }
    }

    /** GC 次数与累计耗时。 */
    private static String gc() {
        try {
            long count = 0, time = 0;
            List<GarbageCollectorMXBean> beans = ManagementFactory.getGarbageCollectorMXBeans();
            for (int i = 0; i < beans.size(); i++) {
                long cc = beans.get(i).getCollectionCount();
                long tt = beans.get(i).getCollectionTime();
                if (cc > 0) count += cc;
                if (tt > 0) time += tt;
            }
            return S + "7count " + S + "f" + count + "  " + S + "8| " + S + "7time " + S + "f" + time + "ms";
        } catch (Throwable t) { return "n/a"; }
    }

    private static String proc(String path, String key) {
        try {
            File f = new File(path);
            if (!f.isFile()) return null;
            byte[] b = new byte[(int) Math.min(f.length(), 65536)];
            java.io.FileInputStream in = new java.io.FileInputStream(f);
            try { in.read(b); } finally { in.close(); }
            String[] lines = new String(b, "UTF-8").split("\n");
            for (int i = 0; i < lines.length; i++) {
                String line = lines[i];
                if (key == null) {
                    if (line.trim().length() > 0) return line.trim();
                } else if (line.toLowerCase().contains(key.toLowerCase())) {
                    int p = line.indexOf(':');
                    return p >= 0 ? line.substring(p + 1).trim() : line.trim();
                }
            }
        } catch (Throwable ignored) { }
        return null;
    }
}
