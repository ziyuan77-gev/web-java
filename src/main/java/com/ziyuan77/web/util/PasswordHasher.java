package com.ziyuan77.web.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Password hashing compatible with the hashes produced by Werkzeug (the library
 * used by the Flask application), so existing accounts keep working after the
 * migration.
 *
 * <p>Supported formats:</p>
 * <ul>
 *   <li>{@code pbkdf2:sha256:<iterations>$<salt>$<hex digest>}</li>
 *   <li>{@code <plain text>} (legacy rows, compared as-is)</li>
 * </ul>
 * Werkzeug's scrypt hashes ({@code scrypt:...}) are not supported by the JDK and
 * are rejected - they must be re-hashed once the user logs in.
 */
public final class PasswordHasher {

    private static final Pattern PBKDF2 =
            Pattern.compile("^pbkdf2:(sha256|sha1):(\\d+)\\$([^$]+)\\$([0-9a-fA-F]+)$");
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int DEFAULT_ITERATIONS = 260_000;
    private static final String ALPHABET =
            "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";

    private PasswordHasher() {
    }

    /** Creates a hash in Werkzeug's {@code pbkdf2:sha256} format. */
    public static String hash(String rawPassword) {
        String salt = randomSalt(16);
        byte[] digest = pbkdf2(rawPassword.toCharArray(), salt, DEFAULT_ITERATIONS,
                "sha256", 32);
        return "pbkdf2:sha256:" + DEFAULT_ITERATIONS + "$" + salt + "$" + hex(digest);
    }

    public static boolean verify(String rawPassword, String stored) {
        if (rawPassword == null || stored == null) {
            return false;
        }
        Matcher matcher = PBKDF2.matcher(stored);
        if (matcher.matches()) {
            String algorithm = matcher.group(1);
            int iterations = Integer.parseInt(matcher.group(2));
            String salt = matcher.group(3);
            String expected = matcher.group(4).toLowerCase();
            byte[] digest = pbkdf2(rawPassword.toCharArray(), salt, iterations, algorithm,
                    expected.length() / 2);
            return MessageDigest.isEqual(hex(digest).getBytes(StandardCharsets.UTF_8),
                    expected.getBytes(StandardCharsets.UTF_8));
        }
        if (stored.startsWith("scrypt:") || stored.startsWith("pbkdf2:")) {
            return false;
        }
        // legacy plain text row
        return MessageDigest.isEqual(rawPassword.getBytes(StandardCharsets.UTF_8),
                stored.getBytes(StandardCharsets.UTF_8));
    }

    private static byte[] pbkdf2(char[] password, String salt, int iterations,
                                 String algorithm, int length) {
        try {
            String jdkAlgorithm = "sha1".equalsIgnoreCase(algorithm)
                    ? "PBKDF2WithHmacSHA1" : "PBKDF2WithHmacSHA256";
            PBEKeySpec spec = new PBEKeySpec(password, salt.getBytes(StandardCharsets.UTF_8),
                    iterations, length * 8);
            SecretKeyFactory factory = SecretKeyFactory.getInstance(jdkAlgorithm);
            return factory.generateSecret(spec).getEncoded();
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to compute password hash", ex);
        }
    }

    private static String randomSalt(int length) {
        StringBuilder salt = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            salt.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return salt.toString();
    }

    private static String hex(byte[] bytes) {
        StringBuilder builder = new StringBuilder(bytes.length * 2);
        for (byte value : bytes) {
            builder.append(Character.forDigit((value >> 4) & 0xF, 16));
            builder.append(Character.forDigit(value & 0xF, 16));
        }
        return builder.toString();
    }
}
