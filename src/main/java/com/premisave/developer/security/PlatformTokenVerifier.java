package com.premisave.developer.security;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Checks a Premisave sign in token (HS256, signed with the JWT_SECRET the auth, wallet and listing services share) and says
 * whether it belongs to an administrator. The developer portal has its own accounts and its own token, so this is used for
 * one thing only: letting a Premisave administrator, signed in to the Premisave app, switch the portal on and off. The key is
 * derived exactly as the other Premisave services derive it, so a token from the auth service verifies here too.
 */
@Component
public class PlatformTokenVerifier {

    /** INVALID: missing, forged or expired. NOT_ADMIN: a good token for someone who is not an administrator. */
    public enum Kind { INVALID, NOT_ADMIN, ADMIN }

    public record Verdict(Kind kind, String subject) {
        static final Verdict INVALID = new Verdict(Kind.INVALID, null);
    }

    private static final Pattern ALG = Pattern.compile("\"alg\"\\s*:\\s*\"([^\"]*)\"");
    private static final Pattern EXP = Pattern.compile("\"exp\"\\s*:\\s*(\\d+)");
    private static final Pattern SUB = Pattern.compile("\"sub\"\\s*:\\s*\"([^\"]*)\"");

    private final byte[] key;
    private final Set<String> adminRoles;
    private final Clock clock;

    @Autowired
    PlatformTokenVerifier(@Value("${platform.jwt.secret:}") String secret, @Value("${platform.jwt.admin-roles:ADMIN}") List<String> adminRoles) {
        this(secret, adminRoles, Clock.systemUTC());
    }

    PlatformTokenVerifier(String secret, List<String> adminRoles, Clock clock) {
        this.key = deriveKey(secret == null ? "" : secret);
        this.adminRoles = adminRoles.stream()
                .map(r -> r.trim().toUpperCase(Locale.ROOT))
                .filter(r -> !r.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
        this.clock = clock;
    }

    /** True once a JWT secret is configured. Without one no token can be trusted. */
    public boolean configured() {
        return key.length > 0;
    }

    public Verdict check(String bearerToken) {
        if (!configured() || bearerToken == null) {
            return Verdict.INVALID;
        }
        String[] parts = bearerToken.trim().split("\\.");
        if (parts.length != 3) {
            return Verdict.INVALID;
        }
        try {
            Base64.Decoder url = Base64.getUrlDecoder();
            Matcher alg = ALG.matcher(new String(url.decode(parts[0]), StandardCharsets.UTF_8));
            if (!alg.find() || !"HS256".equals(alg.group(1))) {
                return Verdict.INVALID;
            }
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            byte[] expected = mac.doFinal((parts[0] + "." + parts[1]).getBytes(StandardCharsets.US_ASCII));
            if (!MessageDigest.isEqual(expected, url.decode(parts[2]))) {
                return Verdict.INVALID;
            }
            // The signature is good, so the payload is exactly what the auth service wrote.
            String claims = new String(url.decode(parts[1]), StandardCharsets.UTF_8);
            Matcher exp = EXP.matcher(claims);
            if (!exp.find() || Long.parseLong(exp.group(1)) * 1000L <= clock.millis()) {
                return Verdict.INVALID;
            }
            Matcher sub = SUB.matcher(claims);
            String subject = sub.find() ? sub.group(1) : "administrator";
            String role = roleClaim(claims, "roles");
            if (role == null) {
                role = roleClaim(claims, "role");
            }
            if (role == null) {
                return new Verdict(Kind.NOT_ADMIN, subject);
            }
            role = role.trim().toUpperCase(Locale.ROOT);
            if (role.startsWith("ROLE_")) {
                role = role.substring(5);
            }
            return new Verdict(adminRoles.contains(role) ? Kind.ADMIN : Kind.NOT_ADMIN, subject);
        } catch (Exception e) {
            return Verdict.INVALID;
        }
    }

    /** A role claim written as a plain string or as a list of strings (the first one counts). */
    private static String roleClaim(String claims, String name) {
        Matcher m = Pattern.compile("\"" + name + "\"\\s*:\\s*(?:\"([^\"]*)\"|\\[\\s*\"([^\"]*)\")").matcher(claims);
        if (!m.find()) {
            return null;
        }
        return m.group(1) != null ? m.group(1) : m.group(2);
    }

    /** The auth service's own derivation: Base64 text cut or padded to 32 bytes, or the raw text when it is not Base64. */
    static byte[] deriveKey(String secret) {
        if (secret.isEmpty()) {
            return new byte[0];
        }
        try {
            return Arrays.copyOf(Base64.getDecoder().decode(secret), 32);
        } catch (IllegalArgumentException notBase64) {
            return secret.getBytes(StandardCharsets.UTF_8);
        }
    }
}
