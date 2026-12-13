package dev.perfviewer.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 服务器基准测试。
 *
 * 每项跑多轮，记录每轮耗时并给出平均值、最小值、最大值。
 * 全部在后台线程执行，不占用服务端主线程。
 */
public final class Bench {

    /** 结果回调，发生在后台线程。 */
    public interface Out { void done(List<Row> rows); }

    /** 单项结果。 */
    public static final class Row {
        public String name;
        public long[] rounds;
        public double avgMs;
        public double minMs;
        public double maxMs;
    }

    private interface Task { void run(); }

    private static volatile List<Row> last;

    private Bench() {}

    public static List<Row> last() { return last; }

    /** 跑一轮完整测试。rounds 为每项重复次数。 */
    public static void runAsync(final int rounds, final Out cb) {
        Thread t = new Thread(new Runnable() {
            @Override public void run() {
                List<Row> rows = new ArrayList<Row>();
                try {
                    rows.add(measure("cpu-int", rounds, new Task() {
                        @Override public void run() { cpuWork(); }
                    }));
                    rows.add(measure("math", rounds, new Task() {
                        @Override public void run() { mathWork(); }
                    }));
                    rows.add(measure("alloc", rounds, new Task() {
                        @Override public void run() { allocWork(); }
                    }));
                    rows.add(measure("string", rounds, new Task() {
                        @Override public void run() { stringWork(); }
                    }));
                    rows.add(measure("sort", rounds, new Task() {
                        @Override public void run() { sortWork(); }
                    }));
                    rows.add(measure("reflect", rounds, new Task() {
                        @Override public void run() { reflectWork(); }
                    }));
                } catch (Throwable ignored) { }
                last = rows;
                try { if (cb != null) cb.done(rows); } catch (Throwable ignored) { }
            }
        }, "perf-bench");
        t.setDaemon(true);
        t.start();
    }

    private static Row measure(String name, int rounds, Task task) {
        Row r = new Row();
        r.name = name;
        r.rounds = new long[rounds];
        long sum = 0L, min = Long.MAX_VALUE, max = 0L;
        for (int i = 0; i < rounds; i++) {
            long t0 = System.nanoTime();
            task.run();
            long ns = System.nanoTime() - t0;
            r.rounds[i] = ns;
            sum += ns;
            if (ns < min) min = ns;
            if (ns > max) max = ns;
        }
        r.avgMs = sum / 1000000.0 / rounds;
        r.minMs = min / 1000000.0;
        r.maxMs = max / 1000000.0;
        return r;
    }

    private static void cpuWork() {
        long x = 0;
        for (int i = 0; i < 500000; i++) x += (i * 31L + 7) % 13;
        if (x == Long.MIN_VALUE) System.out.print("");
    }

    private static void mathWork() {
        double d = 0;
        for (int i = 0; i < 100000; i++) d += Math.sqrt(i) * Math.sin(i);
        if (d == Double.MAX_VALUE) System.out.print("");
    }

    private static void allocWork() {
        long sum = 0;
        for (int i = 0; i < 200; i++) {
            int[] a = new int[1024];
            a[0] = i;
            sum += a[0];
        }
        if (sum == Long.MIN_VALUE) System.out.print("");
    }

    private static void stringWork() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 20000; i++) sb.append("perf").append(i % 97);
        if (sb.length() < 0) System.out.print("");
    }

    private static void sortWork() {
        Random r = new Random(7L);
        int[] a = new int[5000];
        for (int i = 0; i < a.length; i++) a[i] = r.nextInt();
        java.util.Arrays.sort(a);
        if (a.length < 0) System.out.print("");
    }

    private static void reflectWork() {
        Object o = "perfviewer";
        for (int i = 0; i < 10000; i++) R.call0(o, "length");
    }
}
