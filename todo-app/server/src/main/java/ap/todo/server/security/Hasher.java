package ap.todo.server.security;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

public class Hasher {
    private static final SecureRandom RNG = new SecureRandom();

    public static byte[] newSalt(int size) {
        byte[] s = new byte[size];
        RNG.nextBytes(s);
        return s;
    }

    public static byte[] sha256(byte[] salt, char[] password) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(salt);
            // convert char[] to bytes (UTF-8) safely
            byte[] pw = new String(password).getBytes(java.nio.charset.StandardCharsets.UTF_8);
            try {
                md.update(pw);
                return md.digest();
            } finally {
                // best-effort wipe
                java.util.Arrays.fill(pw, (byte)0);
            }
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public static String b64(byte[] bytes) {
        return Base64.getEncoder().encodeToString(bytes);
    }

    public static byte[] fromB64(String s) {
        return Base64.getDecoder().decode(s);
    }

    /** Constant-time compare to avoid timing leaks. */
    public static boolean slowEquals(byte[] a, byte[] b) {
        if (a == null || b == null || a.length != b.length) return false;
        int r = 0;
        for (int i = 0; i < a.length; i++) r |= (a[i] ^ b[i]);
        return r == 0;
    }
}
