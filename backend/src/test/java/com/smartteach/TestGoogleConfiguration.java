package com.smartteach;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.smartteach.auth.service.GoogleIdTokenVerifier;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.function.Consumer;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * Plays Google in tests: an RSA key of our own signs ID tokens shaped like Google's, and the verifier
 * trusts that key instead of fetching Google's. Everything else in the check is the real code.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestGoogleConfiguration {

    public static final String CLIENT_ID = "test-client.apps.googleusercontent.com";
    private static final RSAKey KEY = newKey();

    @Bean
    @Primary
    GoogleIdTokenVerifier testGoogleIdTokenVerifier() {
        return verifier(KEY);
    }

    /** A verifier for {@link #CLIENT_ID} that trusts the given key. */
    public static GoogleIdTokenVerifier verifier(RSAKey trusted) {
        try {
            return new GoogleIdTokenVerifier(CLIENT_ID,
                    NimbusJwtDecoder.withPublicKey(trusted.toRSAPublicKey()).build());
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
    }

    public static GoogleIdTokenVerifier verifier() {
        return verifier(KEY);
    }

    /** A valid ID token for this Google account; {@code change} may break one claim. */
    public static String idToken(String sub, String email, Consumer<JwtClaimsSet.Builder> change) {
        return sign(KEY, sub, email, change);
    }

    public static String idToken(String sub, String email) {
        return idToken(sub, email, claims -> { });
    }

    public static String sign(RSAKey key, String sub, String email, Consumer<JwtClaimsSet.Builder> change) {
        Instant now = Instant.now();
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer("https://accounts.google.com")
                .audience(List.of(CLIENT_ID))
                .subject(sub)
                .issuedAt(now)
                .expiresAt(now.plus(1, ChronoUnit.HOURS))
                .claim("email", email)
                .claim("email_verified", true)
                .claim("name", "Cô Google");
        change.accept(claims);
        NimbusJwtEncoder encoder = new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(key)));
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256).keyId(key.getKeyID()).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
    }

    public static RSAKey newKey() {
        try {
            return new RSAKeyGenerator(2048).keyID("test-google").generate();
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
    }
}
