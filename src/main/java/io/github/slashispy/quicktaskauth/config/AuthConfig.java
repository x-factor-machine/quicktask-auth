package io.github.slashispy.quicktaskauth.config;

import io.smallrye.config.ConfigMapping;
import java.time.Duration;
import java.util.Map;

/** Typed configuration for token issuance. */
@ConfigMapping(prefix = "quicktask.auth")
public interface AuthConfig {

    String issuer();

    String audience();

    Duration tokenTtl();

    String keyId();

    /** Authorized clients, keyed by client id. */
    Map<String, Client> clients();

    interface Client {
        /** bcrypt hash of the client secret. */
        String secretHash();

        /** Value emitted in the {@code user_id} claim for this client. */
        String userId();
    }
}
