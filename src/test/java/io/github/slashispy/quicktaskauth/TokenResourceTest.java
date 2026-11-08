package io.github.slashispy.quicktaskauth;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.quarkus.test.common.WithTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.Signature;
import java.security.spec.RSAPublicKeySpec;
import java.util.Base64;
import java.util.Map;
import org.junit.jupiter.api.Test;

@QuarkusTest
@WithTestResource(TestKeysResource.class)
class TokenResourceTest {

    private static final ObjectMapper JSON = new ObjectMapper();

    private static Map<String, String> creds(String id, String secret) {
        return Map.of("grant_type", "client_credentials", "client_id", id, "client_secret", secret);
    }

    private String requestToken() {
        return given().contentType(ContentType.JSON)
                .body(creds(TestKeysResource.CLIENT_ID, TestKeysResource.CLIENT_SECRET))
                .post("/v1/auth/token")
                .then().statusCode(200)
                .body("token_type", equalTo("Bearer"))
                .body("expires_in", equalTo(900))
                .extract().path("access_token");
    }

    @Test
    void issuesTokenSignedWithPublishedKeyAndExpectedClaims() throws Exception {
        String token = requestToken();
        String[] parts = token.split("\\.");
        JsonNode header = JSON.readTree(Base64.getUrlDecoder().decode(parts[0]));
        JsonNode claims = JSON.readTree(Base64.getUrlDecoder().decode(parts[1]));

        assertEquals("RS256", header.get("alg").asText());
        assertEquals("quicktask-auth-1", header.get("kid").asText());
        assertEquals(TestKeysResource.USER_ID, claims.get("user_id").asText());
        assertEquals("http://quicktask-auth", claims.get("iss").asText());
        assertTrue(claims.get("aud").toString().contains("quicktask"));
        assertEquals(900, claims.get("exp").asLong() - claims.get("iat").asLong());

        // Verify the signature using only what the JWKS endpoint publishes.
        JsonNode jwk = JSON.readTree(given().get("/.well-known/jwks.json").then().statusCode(200)
                .extract().asString()).get("keys").get(0);
        assertEquals(header.get("kid").asText(), jwk.get("kid").asText());
        var pub = KeyFactory.getInstance("RSA").generatePublic(new RSAPublicKeySpec(
                new BigInteger(1, Base64.getUrlDecoder().decode(jwk.get("n").asText())),
                new BigInteger(1, Base64.getUrlDecoder().decode(jwk.get("e").asText()))));
        Signature sig = Signature.getInstance("SHA256withRSA");
        sig.initVerify(pub);
        sig.update((parts[0] + "." + parts[1]).getBytes(StandardCharsets.US_ASCII));
        assertTrue(sig.verify(Base64.getUrlDecoder().decode(parts[2])), "signature must verify");
    }

    @Test
    void rejectsWrongSecret() {
        given().contentType(ContentType.JSON)
                .body(creds(TestKeysResource.CLIENT_ID, "wrong"))
                .post("/v1/auth/token")
                .then().statusCode(401)
                .body("error", equalTo("invalid_client"))
                .body("access_token", not(notNullValue()));
    }

    @Test
    void rejectsUnknownClient() {
        given().contentType(ContentType.JSON)
                .body(creds("nobody", "whatever"))
                .post("/v1/auth/token")
                .then().statusCode(401)
                .body("error", equalTo("invalid_client"));
    }

    @Test
    void rejectsUnsupportedGrantType() {
        given().contentType(ContentType.JSON)
                .body(Map.of("grant_type", "password", "client_id", "demo", "client_secret", "x"))
                .post("/v1/auth/token")
                .then().statusCode(400)
                .body("error", equalTo("unsupported_grant_type"));
    }

    @Test
    void rejectsMissingFields() {
        given().contentType(ContentType.JSON)
                .body(Map.of("grant_type", "client_credentials"))
                .post("/v1/auth/token")
                .then().statusCode(400)
                .body("error", equalTo("invalid_request"));
    }

    @Test
    void healthEndpointsAreUp() {
        given().get("/q/health/live").then().statusCode(200).body("status", equalTo("UP"));
        given().get("/q/health/ready").then().statusCode(200).body("status", equalTo("UP"));
    }
}
