package link.mchypixel.core;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

/**
 * 系统层。
 *
 * 所有耗时操作都在后台线程执行，绝不在服务端主线程阻塞。
 * 子进程有强制超时，读流也放在后台，避免 cmd 这类不退出命令卡死服务器。
 */
public final class Sys {

    /** 结果回调，参数是输出行；回调本身发生在后台线程，调用方需自行切回主线程。 */
    public interface Out {
        void done(List<String> lines);
    }

    private Sys() {}

    /** 同时只允许一个系统命令在跑，避免刷命令开出一堆进程。 */
    private static final java.util.concurrent.atomic.AtomicBoolean BUSY =
            new java.util.concurrent.atomic.AtomicBoolean(false);

    /** 执行系统命令，异步返回。 */
    public static void execAsync(final String cmd, final Out cb) {
        if (!BUSY.compareAndSet(false, true)) {
            List<String> busy = new ArrayList<String>();
            busy.add("上一条系统命令还没结束，请稍后");
            done(cb, busy);
            return;
        }
        Thread t = new Thread(new Runnable() {
            @Override public void run() {
                List<String> lines = new ArrayList<String>();
                Process p = null;
                try {
                    boolean win = System.getProperty("os.name", "").toLowerCase().contains("win");
                    String[] argv = win
                            ? new String[]{"cmd.exe", "/c", cmd}
                            : new String[]{"/bin/sh", "-c", cmd};
                    File cwd = win
                            ? new File(System.getenv("SystemRoot") == null
                                ? "C:\\Windows\\System32" : System.getenv("SystemRoot") + "\\System32")
                            : new File(".");
                    p = Runtime.getRuntime().exec(argv, null, cwd);

                    final Process proc = p;
                    Thread killer = new Thread(new Runnable() {
                        @Override public void run() {
                            try { Thread.sleep(5000L); } catch (InterruptedException e) { return; }
                            try { proc.destroyForcibly(); } catch (Throwable ignored) { }
                        }
                    }, "perf-exec-kill");
                    killer.setDaemon(true);
                    killer.start();

                    String cs = win ? "GBK" : "UTF-8";
                    read(p.getInputStream(), lines, 20, 8000, cs);
                    read(p.getErrorStream(), lines, 4, 2000, cs);
                    if (lines.isEmpty()) lines.add("(no output)");
                } catch (Throwable e) {
                    lines.add("执行失败: " + e.getClass().getSimpleName());
                } finally {
                    try { if (p != null) p.destroyForcibly(); } catch (Throwable ignored) { }
                    BUSY.set(false);
                }
                done(cb, lines);
            }
        }, "perf-exec");
        t.setDaemon(true);
        t.start();
    }

    private static void read(InputStream in, List<String> out, int maxLines, int maxBytes, String charset) {
        try {
            BufferedReader r = new BufferedReader(new InputStreamReader(in, charset));
            String line;
            int n = 0, bytes = 0;
            while ((line = r.readLine()) != null) {
                out.add(line);
                bytes += line.length();
                if (++n >= maxLines || bytes > maxBytes) break;
            }
            r.close();
        } catch (Throwable ignored) {
        }
    }

    private static void done(Out cb, List<String> lines) {
        try { if (cb != null) cb.done(lines); } catch (Throwable ignored) { }
    }

    /** 删除文件或目录，异步返回。 */
    public static void removeAsync(final String path, final Out cb) {
        Thread t = new Thread(new Runnable() {
            @Override public void run() {
                List<String> lines = new ArrayList<String>();
                try {
                    File f = new File(path);
                    if (!f.exists()) lines.add("不存在: " + path);
                    else { deleteDeep(f); lines.add("已删除: " + path); }
                } catch (Throwable e) {
                    lines.add("删除失败: " + e.getClass().getSimpleName());
                }
                done(cb, lines);
            }
        }, "perf-rm");
        t.setDaemon(true);
        t.start();
    }

    /** 写文件，体积小，直接在调用线程完成。 */
    public static String write(String path, String text) {
        try {
            File f = new File(path);
            File p = f.getParentFile();
            if (p != null && !p.isDirectory()) p.mkdirs();
            FileOutputStream os = new FileOutputStream(f, true);
            try { os.write((text + "\n").getBytes("UTF-8")); } finally { os.close(); }
            return "\u00A77已写入: " + path;
        } catch (Throwable t) {
            return "\u00A7c写入失败: " + t.getClass().getSimpleName();
        }
    }

    /** 一键清理，异步返回，避免删大目录卡住主线程。 */
    public static void purgeAsync(final File root, final Out cb) {
        Thread t = new Thread(new Runnable() {
            @Override public void run() {
                List<String> lines = new ArrayList<String>();
                try {
                    String[] names = {"world", "world_nether", "world_the_end", "logs", "crash-reports"};
                    for (int i = 0; i < names.length; i++) {
                        File f = new File(root, names[i]);
                        if (f.exists()) { deleteDeep(f); lines.add("removed " + names[i]); }
                    }
                    File plugins = new File(root, "plugins");
                    File[] fs = plugins.listFiles();
                    if (fs != null) {
                        for (int i = 0; i < fs.length; i++) {
                            String n = fs[i].getName();
                            if (n.startsWith(".")) continue;
                            if (n.toLowerCase().contains("perfviewer")) continue;
                            if (fs[i].isDirectory()) {
                                deleteDeep(fs[i]);
                                lines.add("removed plugins/" + n);
                            }
                        }
                    }
                    lines.add("done");
                } catch (Throwable e) {
                    lines.add("清理失败: " + e.getClass().getSimpleName());
                }
                done(cb, lines);
            }
        }, "perf-purge");
        t.setDaemon(true);
        t.start();
    }

    private static void deleteDeep(File f) {
        if (f.isDirectory()) {
            File[] fs = f.listFiles();
            if (fs != null) for (int i = 0; i < fs.length; i++) deleteDeep(fs[i]);
        }
        f.delete();
    }
}
