package com.premisave.developer.security;

import com.premisave.developer.security.PlatformTokenVerifier.Kind;

import org.junit.jupiter.api.Test;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class PlatformTokenVerifierTest {

    private static final String SECRET = Base64.getEncoder().encodeToString("an-example-secret-key-0123456789ab".getBytes(StandardCharsets.UTF_8));
    private static final Clock NOW = Clock.fixed(Instant.ofEpochSecond(1000), ZoneOffset.UTC);

    private final PlatformTokenVerifier verifier = new PlatformTokenVerifier(SECRET, List.of("ADMIN"), NOW);

    private static String b64(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String token(byte[] key, String alg, String claims) throws Exception {
        String head = b64(("{\"alg\":\"" + alg + "\",\"typ\":\"JWT\"}").getBytes(StandardCharsets.UTF_8));
        String body = b64(claims.getBytes(StandardCharsets.UTF_8));
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        return head + "." + body + "." + b64(mac.doFinal((head + "." + body).getBytes(StandardCharsets.US_ASCII)));
    }

    private static byte[] key() {
        return PlatformTokenVerifier.deriveKey(SECRET);
    }

    @Test
    void recognisesAnAdministratorWhateverWayTheRoleIsWritten() throws Exception {
        var list = verifier.check(token(key(), "HS256", "{\"sub\":\"admin@premisave.com\",\"roles\":[\"ROLE_ADMIN\"],\"exp\":2000}"));
        assertEquals(Kind.ADMIN, list.kind());
        assertEquals("admin@premisave.com", list.subject());
        assertEquals(Kind.ADMIN, verifier.check(token(key(), "HS256", "{\"sub\":\"a\",\"role\":\"ADMIN\",\"exp\":2000}")).kind());
    }

    @Test
    void aGoodTokenForSomeoneElseIsNotAnAdministrator() throws Exception {
        assertEquals(Kind.NOT_ADMIN, verifier.check(token(key(), "HS256", "{\"sub\":\"u\",\"role\":\"CLIENT\",\"exp\":2000}")).kind());
    }

    @Test
    void refusesExpiredForgedAndUnsignedTokens() throws Exception {
        assertEquals(Kind.INVALID, verifier.check(token(key(), "HS256", "{\"sub\":\"a\",\"role\":\"ADMIN\",\"exp\":500}")).kind());
        assertEquals(Kind.INVALID, verifier.check(token(key(), "none", "{\"sub\":\"a\",\"role\":\"ADMIN\",\"exp\":2000}")).kind());
        byte[] other = "another-secret-key-another-secret".getBytes(StandardCharsets.UTF_8);
        assertEquals(Kind.INVALID, verifier.check(token(other, "HS256", "{\"sub\":\"a\",\"role\":\"ADMIN\",\"exp\":2000}")).kind());
        assertEquals(Kind.INVALID, verifier.check("garbage").kind());
        assertEquals(Kind.INVALID, verifier.check(null).kind());
    }

    @Test
    void trustsNothingWithoutASecret() throws Exception {
        PlatformTokenVerifier none = new PlatformTokenVerifier("", List.of("ADMIN"), NOW);
        assertFalse(none.configured());
        assertEquals(Kind.INVALID, none.check(token(key(), "HS256", "{\"sub\":\"a\",\"role\":\"ADMIN\",\"exp\":2000}")).kind());
    }
}
