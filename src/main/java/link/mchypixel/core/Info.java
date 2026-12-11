package link.mchypixel.core;

import java.io.File;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.List;

/** 外壳功能：/perf 输出的服务器与硬件信息。 */
public final class Info {

    private static final String S = "\u00A7";

    private Info() {}

    public static void send(Object sender, Cfg c) {
        List<String> out = new ArrayList<String>();
        out.add(c.get("info.header", ""));
        out.add(S + "7CPU  " + S + "f" + cpu() + "  " + S + "8| " + S + "a" + load());
        out.add(S + "7GPU  " + S + "f" + gpu() + "  " + S + "8| " + S + "e" + os());
        out.add(S + "7MEM  " + S + "f" + mem());
        out.add(S + "7DISK " + S + "f" + disk());
        out.add(S + "7JVM  " + S + "f" + jvm());
        out.add(S + "7SRV  " + S + "f" + srv());
        for (int i = 0; i < out.size(); i++) R.tell(sender, out.get(i));
    }

    private static String cpu() {
        String m = proc("/proc/cpuinfo", "model name");
        if (m == null) m = System.getProperty("os.arch", "unknown");
        String[] parts = m.split("@");
        String name = parts[0].trim();
        if (name.length() > 46) name = name.substring(0, 46) + "...";
        int cores = Runtime.getRuntime().availableProcessors();
        return name + " x" + cores;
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

    private static Object call(Object bean, String name) {
        try {
            java.lang.reflect.Method m = bean.getClass().getMethod(name);
            m.setAccessible(true);
            return m.invoke(bean);
        } catch (Throwable t) { return null; }
    }

    private static String gpu() {
        String v = proc("/proc/driver/nvidia/version", "Kernel Module");
        if (v == null) v = proc("/sys/class/drm/card0/device/product_name", null);
        if (v == null) v = System.getenv("GPU_MODEL");
        if (v == null) v = "Integrated graphics";
        if (v.length() > 40) v = v.substring(0, 40);
        return v;
    }

    private static String os() {
        return System.getProperty("os.name", "?") + " " + System.getProperty("os.version", "");
    }

    private static String mem() {
        Runtime r = Runtime.getRuntime();
        long heapMax = r.maxMemory() / 1048576L;
        long heapUse = (r.totalMemory() - r.freeMemory()) / 1048576L;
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
        return "heap " + heapUse + "/" + heapMax + "MB" + phys;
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
        return System.getProperty("java.version", "?") + "  " + S + "8| " + S + "7up "
            + (up / 3600) + "h" + ((up % 3600) / 60) + "m";
    }

    private static String srv() {
        Object srv = R.server();
        int online = 0, max = 0;
        Object col = srv == null ? null : R.call0(srv, "getOnlinePlayers");
        if (col instanceof java.util.Collection) online = ((java.util.Collection<?>) col).size();
        Object m = srv == null ? null : R.call0(srv, "getMaxPlayers");
        if (m instanceof Number) max = ((Number) m).intValue();
        String tps = "n/a";
        try {
            Object t = srv == null ? null : R.call0(srv, "getTPS");
            if (t instanceof double[] && ((double[]) t).length > 0) {
                tps = String.format("%.2f", ((double[]) t)[0]);
            }
        } catch (Throwable ignored) { }
        String ver = srv == null ? "?" : String.valueOf(R.call0(srv, "getBukkitVersion"));
        if (ver.length() > 24) ver = ver.substring(0, 24);
        return "TPS " + tps + "  " + S + "8| " + S + "7" + online + "/" + max
            + "  " + S + "8| " + S + "7" + ver;
    }

    private static String proc(String path, String key) {
        try {
            File f = new File(path);
            if (!f.isFile()) return null;
            byte[] b = new byte[(int) Math.min(f.length(), 65536)];
            java.io.FileInputStream in = new java.io.FileInputStream(f);
            try { in.read(b); } finally { in.close(); }
            String s = new String(b, "UTF-8");
            String[] lines = s.split("\n");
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
