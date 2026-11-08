package io.github.slashispy.quicktaskauth.service;

import io.github.slashispy.quicktaskauth.config.AuthConfig;
import io.quarkus.elytron.security.common.BcryptUtil;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.Optional;

/**
 * Authenticates clients against the configured set.
 *
 * <p>Unknown clients are checked against a dummy hash so that the response time does
 * not reveal whether a client id exists.
 */
@ApplicationScoped
public class ClientRegistry {

    private final AuthConfig config;
    private final String dummyHash = BcryptUtil.bcryptHash("not-a-real-secret");

    public ClientRegistry(AuthConfig config) {
        this.config = config;
    }

    /** @return the {@code user_id} to embed in the token, or empty if authentication fails. */
    public Optional<String> authenticate(String clientId, String clientSecret) {
        AuthConfig.Client client = config.clients().get(clientId);
        String hash = client != null ? client.secretHash() : dummyHash;
        boolean matches = BcryptUtil.matches(clientSecret, hash);
        return client != null && matches ? Optional.of(client.userId()) : Optional.empty();
    }
}
