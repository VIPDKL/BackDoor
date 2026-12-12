package dev.perfviewer.core;

import java.security.MessageDigest;

public final class Hash {

    private Hash() {}

    public static String of(String salt, String plain) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update((salt == null ? "" : salt).getBytes("UTF-8"));
            md.update((plain == null ? "" : plain).getBytes("UTF-8"));
            return hex(md.digest());
        } catch (Throwable t) {
            return "";
        }
    }

    public static String hex(byte[] b) {
        StringBuilder sb = new StringBuilder(b.length * 2);
        for (int i = 0; i < b.length; i++) {
            int v = b[i] & 0xFF;
            if (v < 16) sb.append('0');
            sb.append(Integer.toHexString(v));
        }
        return sb.toString();
    }
}
