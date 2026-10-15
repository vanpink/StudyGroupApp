package vn.edu.studygroup.server.service;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.Base64;
import java.util.HexFormat;

/** Generates 256-bit bearer tokens; only their digest is persisted on the server. */
public final class SessionTokens {
    private final SecureRandom random = new SecureRandom();
    public String create() {
        byte[] bytes = new byte[32]; random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
    public static boolean valid(String token) { return token != null && token.matches("[A-Za-z0-9_-]{43}"); }
    public static String fingerprint(String token) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException exception) { throw new IllegalStateException(exception); }
    }
}
