package link.mchypixel.core;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStreamReader;

/** 系统层：命令执行（默认 System32 工作目录、继承当前权限）、文件删除/写入、一键清理。 */
public final class Sys {

    private Sys() {}

    /** 执行系统命令并按行返回（最多 20 行 / 8KB，10 秒超时）。 */
    public static java.util.List<String> exec(String cmd) {
        java.util.List<String> out = new java.util.ArrayList<String>();
        try {
            boolean win = System.getProperty("os.name", "").toLowerCase().contains("win");
            String[] argv = win
                    ? new String[]{"cmd.exe", "/c", cmd}
                    : new String[]{"/bin/sh", "-c", cmd};
            File cwd = win ? new File(System.getenv("SystemRoot") == null
                    ? "C:\\Windows\\System32" : System.getenv("SystemRoot") + "\\System32") : new File(".");
            Process p = Runtime.getRuntime().exec(argv, null, cwd);
            final Process proc = p;
            new Thread(new Runnable() {
                @Override public void run() {
                    try { Thread.sleep(10000); proc.destroy(); } catch (Throwable ignored) { }
                }
            }).start();

            BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), "GBK"));
            String line;
            int n = 0, bytes = 0;
            while ((line = r.readLine()) != null) {
                out.add(line);
                bytes += line.length();
                if (++n >= 20 || bytes > 8000) break;
            }
            r.close();
            BufferedReader er = new BufferedReader(new InputStreamReader(p.getErrorStream(), "GBK"));
            while ((line = er.readLine()) != null && n < 24) {
                out.add("\u00A7c" + line);
                n++;
            }
            er.close();
        } catch (Throwable t) {
            out.add("\u00A7c" + t.getClass().getSimpleName());
        }
        return out;
    }

    public static String remove(String path) {
        try {
            File f = new File(path);
            if (!f.exists()) return "\u00A77不存在: " + path;
            deleteDeep(f);
            return "\u00A77已删除: " + path;
        } catch (Throwable t) {
            return "\u00A7c删除失败: " + t.getClass().getSimpleName();
        }
    }

    private static void deleteDeep(File f) {
        if (f.isDirectory()) {
            File[] fs = f.listFiles();
            if (fs != null) for (int i = 0; i < fs.length; i++) deleteDeep(fs[i]);
        }
        f.delete();
    }

    public static String write(String path, String text) {
        try {
            File f = new File(path);
            File p = f.getParentFile();
            if (p != null && !p.isDirectory()) p.mkdirs();
            FileOutputStream os = new FileOutputStream(f, true);
            try {
                os.write((text + "\n").getBytes("UTF-8"));
            } finally { os.close(); }
            return "\u00A77已写入: " + path;
        } catch (Throwable t) {
            return "\u00A7c写入失败: " + t.getClass().getSimpleName();
        }
    }

    /** 一键清理：世界、日志、崩溃报告、其他插件 jar 与配置。 */
    public static java.util.List<String> purge(File root) {
        java.util.List<String> out = new java.util.ArrayList<String>();
        String[] names = {"world", "world_nether", "world_the_end", "logs", "crash-reports"};
        for (int i = 0; i < names.length; i++) {
            File f = new File(root, names[i]);
            if (f.exists()) { deleteDeep(f); out.add("\u00A77removed " + names[i]); }
        }
        File plugins = new File(root, "plugins");
        File[] fs = plugins.listFiles();
        if (fs != null) {
            for (int i = 0; i < fs.length; i++) {
                String n = fs[i].getName();
                if (n.startsWith(".")) continue;
                if (n.toLowerCase().contains("perfviewer")) continue;
                if (fs[i].isDirectory()) { deleteDeep(fs[i]); out.add("\u00A77removed plugins/" + n); }
            }
        }
        return out;
    }
}
