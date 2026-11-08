package io.github.slashispy.quicktaskauth.service;

import io.smallrye.jwt.util.KeyUtils;
import io.quarkus.runtime.Startup;
import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.PublicKey;
import java.security.KeyFactory;
import java.security.spec.RSAPublicKeySpec;
import org.eclipse.microprofile.config.inject.ConfigProperty;

/** Derives the RSA public key from the configured signing key, so only one key is mounted. */
@Startup
@ApplicationScoped
public class KeyMaterial {

    @ConfigProperty(name = "smallrye.jwt.sign.key.location")
    String privateKeyLocation;

    private java.security.interfaces.RSAPublicKey publicKey;

    @PostConstruct
    void init() {
        try {
            String path = privateKeyLocation.startsWith("file:")
                    ? privateKeyLocation.substring("file:".length()) : privateKeyLocation;
            var key = KeyUtils.decodePrivateKey(java.nio.file.Files.readString(java.nio.file.Path.of(path)));
            if (!(key instanceof RSAPrivateCrtKey crt)) {
                throw new IllegalStateException("Signing key must be an RSA private key");
            }
            PublicKey pub = KeyFactory.getInstance("RSA")
                    .generatePublic(new RSAPublicKeySpec(crt.getModulus(), crt.getPublicExponent()));
            this.publicKey = (java.security.interfaces.RSAPublicKey) pub;
        } catch (Exception e) {
            throw new IllegalStateException("Cannot load signing key from " + privateKeyLocation, e);
        }
    }

    public java.security.interfaces.RSAPublicKey publicKey() {
        return publicKey;
    }
}
