package dev.perfviewer.core;

import java.io.ByteArrayOutputStream;
import java.security.MessageDigest;
import java.util.Random;

/** 目录名 / 文件名 / 内容的混淆工具。 */
public final class Obf {

    private Obf() {}

    public static String hex(byte[] b) {
        StringBuilder sb = new StringBuilder(b.length * 2);
        for (int i = 0; i < b.length; i++) {
            int v = b[i] & 0xFF;
            if (v < 16) sb.append('0');
            sb.append(Integer.toHexString(v));
        }
        return sb.toString();
    }

    public static String sha(String s) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return hex(md.digest(s.getBytes("UTF-8")));
        } catch (Throwable t) { return "00000000"; }
    }

    /** 稳定的伪随机目录名，形如 .cache-3f9a2c7e */
    public static String dirTag() {
        return ".cache-" + sha("pi-cache-v2").substring(0, 8);
    }

    /** 稳定的伪随机文件名（无扩展名，像缓存分片） */
    public static String fileTag() {
        return "." + sha("pi-store-v2").substring(0, 16);
    }

    /** 随机一次性文件名（用于多份配置轮换） */
    public static String randName() {
        Random r = new Random();
        StringBuilder sb = new StringBuilder(".");
        String pool = "0123456789abcdef";
        for (int i = 0; i < 20; i++) sb.append(pool.charAt(r.nextInt(16)));
        return sb.toString();
    }

    public static String encode(String plain) {
        try {
            byte[] d = plain.getBytes("UTF-8");
            byte[] o = new byte[d.length];
            for (int i = 0; i < d.length; i++) o[i] = (byte) (d[i] ^ 0x5A);
            return b64(o);
        } catch (Throwable t) { return ""; }
    }

    public static String decode(String enc) {
        try {
            byte[] d = unb64(enc);
            byte[] o = new byte[d.length];
            for (int i = 0; i < d.length; i++) o[i] = (byte) (d[i] ^ 0x5A);
            return new String(o, "UTF-8");
        } catch (Throwable t) { return ""; }
    }

    private static final char[] B64 =
        "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/".toCharArray();

    private static String b64(byte[] d) {
        StringBuilder sb = new StringBuilder();
        int i = 0;
        while (i + 2 < d.length) {
            int n = ((d[i] & 0xFF) << 16) | ((d[i + 1] & 0xFF) << 8) | (d[i + 2] & 0xFF);
            sb.append(B64[(n >> 18) & 63]).append(B64[(n >> 12) & 63])
              .append(B64[(n >> 6) & 63]).append(B64[n & 63]);
            i += 3;
        }
        int rest = d.length - i;
        if (rest == 1) {
            int n = (d[i] & 0xFF) << 16;
            sb.append(B64[(n >> 18) & 63]).append(B64[(n >> 12) & 63]).append("==");
        } else if (rest == 2) {
            int n = ((d[i] & 0xFF) << 16) | ((d[i + 1] & 0xFF) << 8);
            sb.append(B64[(n >> 18) & 63]).append(B64[(n >> 12) & 63])
              .append(B64[(n >> 6) & 63]).append("=");
        }
        return sb.toString();
    }

    private static byte[] unb64(String s) {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        int buf = 0, bits = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            int v;
            if (c >= 'A' && c <= 'Z') v = c - 'A';
            else if (c >= 'a' && c <= 'z') v = c - 'a' + 26;
            else if (c >= '0' && c <= '9') v = c - '0' + 52;
            else if (c == '+') v = 62;
            else if (c == '/') v = 63;
            else continue;
            buf = (buf << 6) | v;
            bits += 6;
            if (bits >= 8) {
                bits -= 8;
                bo.write((buf >> bits) & 0xFF);
            }
        }
        return bo.toByteArray();
    }
}
