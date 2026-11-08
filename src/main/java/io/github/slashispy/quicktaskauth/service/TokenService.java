package io.github.slashispy.quicktaskauth.service;

import io.github.slashispy.quicktaskauth.config.AuthConfig;
import io.smallrye.jwt.build.Jwt;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.Set;

/** Issues RS256-signed access tokens understood by the quicktask middleware. */
@ApplicationScoped
public class TokenService {

    private final AuthConfig config;

    public TokenService(AuthConfig config) {
        this.config = config;
    }

    public String issue(String userId) {
        return Jwt.claims()
                .issuer(config.issuer())
                .audience(Set.of(config.audience()))
                .subject(userId)
                .claim("user_id", userId)
                .expiresIn(config.tokenTtl())
                .jws()
                .keyId(config.keyId())
                .sign();
    }

    public long expiresInSeconds() {
        return config.tokenTtl().toSeconds();
    }
}
