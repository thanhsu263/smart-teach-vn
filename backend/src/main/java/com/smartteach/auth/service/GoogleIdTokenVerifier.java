package com.smartteach.auth.service;

import com.smartteach.auth.config.AuthProperties;
import com.smartteach.common.exception.ApiException;
import java.util.Collection;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;

/**
 * Checks the ID token that the "Sign in with Google" button hands to the browser: signed by Google,
 * issued by Google, meant for this app's client ID and not expired. Nothing but the token is trusted.
 */
@Component
public class GoogleIdTokenVerifier {

    /** Google's public signing keys. Nimbus caches them and fetches again when Google rotates them. */
    static final String JWK_SET_URI = "https://www.googleapis.com/oauth2/v3/certs";
    /** Google writes its issuer in either form. */
    static final Set<String> ISSUERS = Set.of("https://accounts.google.com", "accounts.google.com");

    public record GoogleIdentity(String sub, String email, boolean emailVerified, String name) {
    }

    private final String clientId;
    private final NimbusJwtDecoder decoder;

    @Autowired
    public GoogleIdTokenVerifier(AuthProperties properties) {
        // Built here rather than as a JwtDecoder bean: the app's own access tokens use that bean.
        this(properties.googleClientId(), NimbusJwtDecoder.withJwkSetUri(JWK_SET_URI).build());
    }

    /** Tests pass a decoder with their own key. */
    public GoogleIdTokenVerifier(String clientId, NimbusJwtDecoder decoder) {
        this.clientId = clientId == null || clientId.isBlank() ? null : clientId.strip();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                new JwtTimestampValidator(),
                new JwtClaimValidator<>(JwtClaimNames.ISS, iss -> iss != null && ISSUERS.contains(iss.toString())),
                // Without this check a token issued to any other website would sign in here.
                new JwtClaimValidator<Collection<?>>(JwtClaimNames.AUD,
                        aud -> this.clientId != null && aud != null && aud.contains(this.clientId))));
        this.decoder = decoder;
    }

    /** False when GOOGLE_CLIENT_ID is not set: the button is hidden and sign-in is refused. */
    public boolean enabled() {
        return clientId != null;
    }

    public String clientId() {
        return clientId;
    }

    public GoogleIdentity verify(String idToken) {
        Jwt jwt;
        try {
            jwt = decoder.decode(idToken);
        } catch (BadJwtException e) {
            throw ApiException.unauthorized("Invalid Google sign-in");
        } catch (JwtException e) {
            // The token may be fine; Google's keys could not be fetched.
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Could not reach Google, try again");
        }
        return new GoogleIdentity(jwt.getSubject(), jwt.getClaimAsString("email"),
                Boolean.TRUE.equals(jwt.getClaimAsBoolean("email_verified")), jwt.getClaimAsString("name"));
    }
}
