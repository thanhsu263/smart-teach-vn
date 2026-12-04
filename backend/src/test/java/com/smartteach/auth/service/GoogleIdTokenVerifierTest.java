package com.smartteach.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.smartteach.TestGoogleConfiguration;
import com.smartteach.auth.service.GoogleIdTokenVerifier.GoogleIdentity;
import com.smartteach.common.exception.ApiException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

class GoogleIdTokenVerifierTest {

    private final GoogleIdTokenVerifier verifier = TestGoogleConfiguration.verifier();

    @Test
    void readsTheGoogleAccountFromAValidToken() {
        GoogleIdentity identity = verifier.verify(TestGoogleConfiguration.idToken("sub-1", "lan@gmail.com"));

        assertThat(identity).isEqualTo(new GoogleIdentity("sub-1", "lan@gmail.com", true, "Cô Google"));
    }

    @Test
    void acceptsTheIssuerWithoutHttps() {
        String token = TestGoogleConfiguration.idToken("sub-1", "lan@gmail.com", c -> c.issuer("accounts.google.com"));

        assertThat(verifier.verify(token).sub()).isEqualTo("sub-1");
    }

    @Test
    void reportsAnUnverifiedEmail() {
        String token = TestGoogleConfiguration.idToken("sub-1", "lan@example.com", c -> c.claim("email_verified", false));

        assertThat(verifier.verify(token).emailVerified()).isFalse();
    }

    @Test
    void rejectsATokenIssuedToAnotherApp() {
        String token = TestGoogleConfiguration.idToken("sub-1", "lan@gmail.com",
                c -> c.audience(List.of("someone-else.apps.googleusercontent.com")));

        assertUnauthorized(token);
    }

    @Test
    void rejectsATokenNotIssuedByGoogle() {
        assertUnauthorized(TestGoogleConfiguration.idToken("sub-1", "lan@gmail.com",
                c -> c.issuer("https://evil.example.com")));
    }

    @Test
    void rejectsAnExpiredToken() {
        Instant past = Instant.now().minus(2, ChronoUnit.HOURS);
        assertUnauthorized(TestGoogleConfiguration.idToken("sub-1", "lan@gmail.com",
                c -> c.issuedAt(past).expiresAt(past.plus(1, ChronoUnit.HOURS))));
    }

    @Test
    void rejectsATokenSignedWithAnotherKey() {
        assertUnauthorized(TestGoogleConfiguration.sign(TestGoogleConfiguration.newKey(), "sub-1", "lan@gmail.com",
                c -> { }));
    }

    @Test
    void rejectsSomethingThatIsNotAToken() {
        assertUnauthorized("not-a-jwt");
    }

    @Test
    void isOffWithoutAClientId() {
        GoogleIdTokenVerifier off = new GoogleIdTokenVerifier(" ",
                NimbusJwtDecoder.withJwkSetUri(GoogleIdTokenVerifier.JWK_SET_URI).build());

        assertThat(off.enabled()).isFalse();
        assertThat(off.clientId()).isNull();
        assertThat(verifier.enabled()).isTrue();
    }

    private void assertUnauthorized(String token) {
        assertThatThrownBy(() -> verifier.verify(token))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).getStatus())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }
}
