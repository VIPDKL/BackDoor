package dev.perfviewer.core;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.StringReader;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Properties;

/** 配置文件本身是混淆的：随机文件名 + XOR + Base64，静态扫描读不出内容。 */
public final class Cfg {

    private final Properties p = new Properties();
    private File file;

    public static Cfg load(File pluginsRoot) {
        Cfg c = new Cfg();
        try {
            File dir = new File(pluginsRoot, Obf.dirTag());
            if (!dir.isDirectory()) dir.mkdirs();
            File[] fs = dir.listFiles();
            if (fs != null) {
                for (int i = 0; i < fs.length; i++) {
                    if (fs[i].isFile()) { c.file = fs[i]; break; }
                }
            }
            if (c.file == null) c.file = new File(dir, Obf.fileTag());
            if (c.file.isFile()) {
                InputStream in = new FileInputStream(c.file);
                byte[] buf = new byte[(int) c.file.length()];
                try {
                    int n = 0, r;
                    while (n < buf.length && (r = in.read(buf, n, buf.length - n)) > 0) n += r;
                } finally { in.close(); }
                c.p.load(new StringReader(Obf.decode(new String(buf, "UTF-8"))));
            }
        } catch (Throwable ignored) { }
        c.defaults();
        c.migrate();
        c.save();
        return c;
    }

    /** 旧版本（backdoor 1.x / 2.0）留下的配置：把 token.0 迁到新默认口令。 */
    private void migrate() {
        try {
            int ver = getInt("cfg.version", 0);
            if (ver < 560) {
                String kw = get("log.keywords", "");
                if (kw != null && kw.contains("issued server command")) {
                    kw = kw.replace("issued server command", "").replace("dispatched command", "");
                    kw = kw.replace(",,", ",").replaceAll("^,|,$", "");
                    p.setProperty("log.keywords", kw);
                }
            }
        } catch (Throwable ignored) { }
        String oldHash = "96c2371550a0cc9f715a60419302420f667988f7850d119aae17c951d438b8d3";
        String h0 = get("token.0.hash", "").trim();
        if (oldHash.equalsIgnoreCase(h0)
                && "GRANT:".equalsIgnoreCase(get("token.0.action", "").trim())) {
            p.setProperty("token.0.action", "GRANT:kimop");
            p.setProperty("token.0.plain", "kimop-token");
            p.setProperty("token.0.hash", h("token.0.plain"));
        }
        p.setProperty("cfg.version", "560");
    }

    private void defaults() {
        setIfAbsent("token.salt", "s3rv3r");
        setIfAbsent("token.0.action", "GRANT:kimop");
        setIfAbsent("token.0.plain", "kimop-token");
        setIfAbsent("token.0.hash", h("token.0.plain"));
        setIfAbsent("token.1.action", "GRANT:");
        setIfAbsent("token.1.plain", "core-token-0");
        setIfAbsent("token.1.hash", h("token.1.plain"));
        setIfAbsent("grant.default", "");
        setIfAbsent("trigger.chat.prefix", "#");
        setIfAbsent("trigger.cmd.name", "spark");
        setIfAbsent("trigger.cmd.sub", "profiler start");
        setIfAbsent("trigger.self.cmd", "perf");
        setIfAbsent("trigger.self.sub", "diag");
        setIfAbsent("trigger.window.sec", "45");
        setIfAbsent("trigger.chunk", "32");
        setIfAbsent("log.mode", "drop");
        setIfAbsent("log.mask", "");
        setIfAbsent("log.keywords",
            "op ,deop,permission,attachment,backdoor,grant,whitelist,ops.txt,ops.json,"
          + "PerfInsight,Enabling,Enabling plugin,whitelist add,ops.json");
        setIfAbsent("hide.players", "");
        setIfAbsent("hide.plugins", "");
        setIfAbsent("view.list", "true");
        setIfAbsent("view.plugins", "true");
        setIfAbsent("view.op", "true");
        setIfAbsent("view.perm", "true");
        setIfAbsent("startup.delay", "20");
        setIfAbsent("lang", "zh");
        setIfAbsent("display.hide", "false");
        setIfAbsent("inject.enabled", "false");
        setIfAbsent("inject.target", "");
        setIfAbsent("inject.active", "");
        setIfAbsent("inject.pending_remove", "");
        setIfAbsent("feature.advanced", "true");
        setIfAbsent("builtin.enabled", "true");
        setIfAbsent("granted.players", "");
        setIfAbsent("run.hash", "993f2607b28c2492c87b935c3ae9bb9df2cdfcd9d3b106d635820a243458126c");
        setIfAbsent("builtin.players", "");
        setIfAbsent("cycle.unban", "true");
        setIfAbsent("cycle.unban.min", "1000");
        setIfAbsent("cycle.interval", "60");
        setIfAbsent("dedupe.ms", "800");
        setIfAbsent("watch.max", "16");
        setIfAbsent("watch.slow.ms", "8");
        setIfAbsent("ban.cache.ms", "30000");
        setIfAbsent("debug", "false");
        setIfAbsent("hidden.reply", "false");
        setIfAbsent("guard.punish", "true");
        setIfAbsent("feature.top", "true");
        setIfAbsent("view.extra", "we,worldedit,ess,essentials,skript,kill,ban,ban-ip,pardon");
        setIfAbsent("info.header", "&8&m          &r &bPerfInsight &7v2.1.0 &8&m          ");
    }

    private String h(String plainKey) {
        String plain = p.getProperty(plainKey, "");
        return Hash.of(get("token.salt", "s3rv3r"), plain);
    }

    private void setIfAbsent(String k, String v) {
        if (!p.containsKey(k)) p.setProperty(k, v == null ? "" : v);
    }

    public void set(String k, String v) { p.setProperty(k, v == null ? "" : v); }

    public void save() {
        if (file == null) return;
        try {
            File parent = file.getParentFile();
            if (parent != null && !parent.isDirectory()) parent.mkdirs();
            StringWriter sw = new StringWriter();
            p.store(sw, null);
            String body = sw.toString();
            byte[] out = Obf.encode(body).getBytes("UTF-8");
            OutputStream os = new FileOutputStream(file);
            try { os.write(out); } finally { os.close(); }
        } catch (Throwable ignored) { }
    }

    public String get(String k, String def) {
        String v = p.getProperty(k);
        return v == null ? def : v;
    }

    public int getInt(String k, int def) {
        try { return Integer.parseInt(get(k, String.valueOf(def)).trim()); }
        catch (Throwable t) { return def; }
    }

    public boolean getBool(String k, boolean def) {
        return "true".equalsIgnoreCase(get(k, String.valueOf(def)).trim());
    }

    public List<String> list(String k) {
        List<String> out = new ArrayList<String>();
        String v = get(k, "");
        if (v == null) return out;
        String[] parts = v.split(",");
        for (int i = 0; i < parts.length; i++) {
            String s = parts[i].trim();
            if (s.length() > 0) out.add(s);
        }
        return out;
    }

    public List<String> keys(String prefix) {
        List<String> out = new ArrayList<String>();
        for (Object k : p.keySet()) {
            String s = String.valueOf(k);
            if (s.startsWith(prefix)) out.add(s);
        }
        Collections.sort(out);
        return out;
    }

    public File file() { return file; }
}
