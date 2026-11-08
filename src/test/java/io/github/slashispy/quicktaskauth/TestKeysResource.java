package io.github.slashispy.quicktaskauth;

import io.quarkus.elytron.security.common.BcryptUtil;
import io.quarkus.test.common.QuarkusTestResourceLifecycleManager;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPairGenerator;
import java.util.Base64;
import java.util.Map;

/**
 * Generates a throwaway RSA key pair and a demo client at test startup, so no key
 * material is ever committed to the repository.
 */
public class TestKeysResource implements QuarkusTestResourceLifecycleManager {

    public static final String CLIENT_ID = "demo";
    public static final String CLIENT_SECRET = "demo-secret-value";
    public static final String USER_ID = "demo-service";

    private Path keyFile;

    @Override
    public Map<String, String> start() {
        try {
            var gen = KeyPairGenerator.getInstance("RSA");
            gen.initialize(2048);
            var pair = gen.generateKeyPair();
            String body = Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.UTF_8))
                    .encodeToString(pair.getPrivate().getEncoded());
            keyFile = Files.createTempFile("quicktask-auth-test-", ".pem");
            Files.writeString(keyFile,
                    "-----BEGIN PRIVATE KEY-----\n" + body + "\n-----END PRIVATE KEY-----\n");
            return Map.of(
                    "smallrye.jwt.sign.key.location", keyFile.toAbsolutePath().toString(),
                    "quicktask.auth.issuer", "http://quicktask-auth",
                    "quicktask.auth.audience", "quicktask",
                    "quicktask.auth.clients." + CLIENT_ID + ".secret-hash",
                    BcryptUtil.bcryptHash(CLIENT_SECRET),
                    "quicktask.auth.clients." + CLIENT_ID + ".user-id", USER_ID);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public void stop() {
        try {
            if (keyFile != null) {
                Files.deleteIfExists(keyFile);
            }
        } catch (Exception ignored) {
            // best effort cleanup
        }
    }
}
