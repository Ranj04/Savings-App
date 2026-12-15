package security;

import java.security.SecureRandom;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Generates opaque, unguessable session tokens from a CSPRNG.
 *
 * <p>Replaces the previous scheme that derived the session token from
 * {@code sha256(userName + expireTime)}, which was forgeable by anyone who knew
 * (or could brute-force) those two values.
 */
public final class TokenUtil {

    private static final SecureRandom RNG = new SecureRandom();
    private static final int TOKEN_BYTES = 32; // 256 bits of entropy

    private TokenUtil() {
    }

    public static String newToken() {
        byte[] buf = new byte[TOKEN_BYTES];
        RNG.nextBytes(buf);
        StringBuilder sb = new StringBuilder(buf.length * 2);
        for (byte b : buf) {
            sb.append(Character.forDigit((b >> 4) & 0xF, 16));
            sb.append(Character.forDigit(b & 0xF, 16));
        }
        return sb.toString();
    }

    /** One-way representation used for session tokens stored in Mongo. */
    public static String hashToken(String token) {
        if (token == null) return null;
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                sb.append(Character.forDigit((b >> 4) & 0xF, 16));
                sb.append(Character.forDigit(b & 0xF, 16));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException("Unable to hash session token", e);
        }
    }
}
