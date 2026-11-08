package io.github.slashispy.quicktaskauth.api;

import io.github.slashispy.quicktaskauth.config.AuthConfig;
import io.github.slashispy.quicktaskauth.service.KeyMaterial;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import java.math.BigInteger;
import java.util.Base64;
import java.util.List;
import java.util.Map;

/** Publishes the public signing key as a JSON Web Key Set. */
@Path("/.well-known/jwks.json")
public class JwksResource {

    private final KeyMaterial keys;
    private final AuthConfig config;

    public JwksResource(KeyMaterial keys, AuthConfig config) {
        this.keys = keys;
        this.config = config;
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    public Map<String, Object> jwks() {
        var key = keys.publicKey();
        return Map.of("keys", List.of(Map.of(
                "kty", "RSA",
                "use", "sig",
                "alg", "RS256",
                "kid", config.keyId(),
                "n", b64url(key.getModulus()),
                "e", b64url(key.getPublicExponent()))));
    }

    /** Unsigned big-endian bytes, base64url without padding (RFC 7518 §6.3). */
    public static String b64url(BigInteger value) {
        byte[] bytes = value.toByteArray();
        if (bytes.length > 1 && bytes[0] == 0) {
            bytes = java.util.Arrays.copyOfRange(bytes, 1, bytes.length);
        }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
