package vn.edu.studygroup.server.service;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.*;
import java.util.Arrays;
import java.util.Base64;

/** PBKDF2-SHA256 with per-password 16-byte salts and constant-time comparison. */
public final class PasswordHasher {
    public static final int ITERATIONS = 210_000;
    private final SecureRandom random = new SecureRandom();
    public String hash(char[] password) {
        byte[] salt = new byte[16]; random.nextBytes(salt);
        byte[] derived = derive(password, salt, ITERATIONS);
        try { return "pbkdf2-sha256$" + ITERATIONS + "$" + Base64.getEncoder().encodeToString(salt) + "$" + Base64.getEncoder().encodeToString(derived); }
        finally { Arrays.fill(derived, (byte) 0); }
    }
    public boolean verify(char[] password, String encoded) {
        try {
            String[] parts = encoded.split("\\$");
            if (parts.length != 4 || !parts[0].equals("pbkdf2-sha256")) return false;
            int iterations = Integer.parseInt(parts[1]);
            if (iterations < 120_000 || iterations > 2_000_000) return false;
            byte[] salt = Base64.getDecoder().decode(parts[2]);
            byte[] expected = Base64.getDecoder().decode(parts[3]);
            if (salt.length != 16 || expected.length != 32) return false;
            byte[] actual = derive(password, salt, iterations);
            try { return MessageDigest.isEqual(expected, actual); }
            finally { Arrays.fill(actual, (byte) 0); Arrays.fill(expected, (byte) 0); }
        } catch (IllegalArgumentException exception) { return false; }
    }
    private byte[] derive(char[] password, byte[] salt, int iterations) {
        PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, 256);
        try { return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded(); }
        catch (GeneralSecurityException exception) { throw new IllegalStateException("PBKDF2 is unavailable", exception); }
        finally { spec.clearPassword(); }
    }
}
