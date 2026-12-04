package com.smartteach.auth.service;

import com.smartteach.auth.dto.AuthResponse;
import com.smartteach.auth.dto.LoginRequest;
import com.smartteach.auth.dto.RegisterRequest;
import com.smartteach.auth.service.GoogleIdTokenVerifier.GoogleIdentity;
import com.smartteach.auth.service.RefreshTokenService.IssuedToken;
import com.smartteach.auth.service.RefreshTokenService.Rotation;
import com.smartteach.common.exception.ApiException;
import com.smartteach.user.entity.Role;
import com.smartteach.user.entity.User;
import com.smartteach.user.mapper.UserMapper;
import com.smartteach.user.service.UserService;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Locale;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    /** BCrypt only looks at the first 72 bytes; longer input is rejected instead of silently cut. */
    static final int MAX_PASSWORD_BYTES = 72;

    private final UserService userService;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final RefreshTokenService refreshTokenService;
    private final UserMapper userMapper;
    private final GoogleIdTokenVerifier googleVerifier;
    private final Clock clock;
    /** Compared against when the email is unknown, so both cases take the same time. */
    private final String dummyHash;

    public AuthService(UserService userService, PasswordEncoder passwordEncoder, TokenService tokenService,
                       RefreshTokenService refreshTokenService, UserMapper userMapper,
                       GoogleIdTokenVerifier googleVerifier, Clock clock) {
        this.userService = userService;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        this.refreshTokenService = refreshTokenService;
        this.userMapper = userMapper;
        this.googleVerifier = googleVerifier;
        this.clock = clock;
        this.dummyHash = passwordEncoder.encode("timing-equaliser-not-a-real-password");
    }

    /** Access token for the response body plus the refresh token for the cookie. */
    public record AuthResult(AuthResponse response, IssuedToken refreshToken) {
    }

    /** Public sign-up always creates a TEACHER; ADMIN accounts are created directly in the database. */
    @Transactional
    public AuthResult register(RegisterRequest request) {
        if (tooLong(request.password())) {
            throw ApiException.badRequest("Password must be at most " + MAX_PASSWORD_BYTES + " bytes");
        }
        String email = normalizeEmail(request.email());
        if (userService.existsByEmail(email)) {
            throw ApiException.conflict("Email is already registered");
        }
        User user = new User(email, passwordEncoder.encode(request.password()),
                request.fullName().trim(), Role.TEACHER, clock.instant());
        try {
            userService.save(user);
        } catch (DataIntegrityViolationException e) {
            // Two sign-ups with the same email at the same time: the unique index decides.
            throw ApiException.conflict("Email is already registered");
        }
        return issueTokens(user);
    }

    @Transactional
    public AuthResult login(LoginRequest request) {
        // An account made with Google has no password: treat it like an unknown email, otherwise the
        // dummy hash below would let anyone who knows its text in.
        Optional<User> user = userService.findByEmail(normalizeEmail(request.email()))
                .filter(u -> u.getPasswordHash() != null);
        boolean valid = !tooLong(request.password())
                && passwordEncoder.matches(request.password(), user.map(User::getPasswordHash).orElse(dummyHash))
                && user.isPresent();
        if (!valid) {
            throw ApiException.unauthorized("Invalid email or password");
        }
        return issueTokens(user.get());
    }

    /**
     * Sign in with a Google ID token. The account is found by Google's id; the first time, an account
     * with the same email is linked (Google has checked the email belongs to this person), otherwise a
     * teacher account without a password is created.
     */
    @Transactional
    public AuthResult loginWithGoogle(String idToken) {
        if (!googleVerifier.enabled()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Google sign-in is not enabled on this server");
        }
        GoogleIdentity google = googleVerifier.verify(idToken);
        if (google.email() == null || !google.emailVerified()) {
            throw ApiException.unauthorized("Google has not verified this account's email");
        }
        User user = userService.findByGoogleSub(google.sub()).orElseGet(() -> linkOrCreate(google));
        return issueTokens(user);
    }

    public String googleClientId() {
        return googleVerifier.clientId();
    }

    private User linkOrCreate(GoogleIdentity google) {
        String email = normalizeEmail(google.email());
        User user = userService.findByEmail(email).orElse(null);
        if (user == null) {
            user = new User(email, null, displayName(google.name(), email), Role.TEACHER, clock.instant());
        } else if (user.getGoogleSub() != null) {
            // The Google account's email changed hands: the old Google account still owns this login.
            throw ApiException.conflict("This email is already linked to another Google account");
        }
        user.setGoogleSub(google.sub());
        try {
            return userService.save(user);
        } catch (DataIntegrityViolationException e) {
            // Two first sign-ins at the same moment: the unique indexes decide, the retry finds the account.
            throw ApiException.conflict("Sign-in is already in progress, try again");
        }
    }

    // Not @Transactional: rotate() has its own transaction that must commit even when it throws.
    public AuthResult refresh(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw ApiException.unauthorized("Invalid refresh token");
        }
        Rotation rotation = refreshTokenService.rotate(rawRefreshToken);
        return new AuthResult(accessResponse(rotation.user()), rotation.token());
    }

    public void logout(String rawRefreshToken) {
        if (rawRefreshToken != null && !rawRefreshToken.isBlank()) {
            refreshTokenService.revoke(rawRefreshToken);
        }
    }

    private AuthResult issueTokens(User user) {
        return new AuthResult(accessResponse(user), refreshTokenService.issue(user));
    }

    private AuthResponse accessResponse(User user) {
        return new AuthResponse(tokenService.createAccessToken(user), tokenService.accessTokenTtlSeconds(),
                userMapper.toResponse(user, clock.instant()));
    }

    /** Google's name, or the part of the email before "@" when the profile has none. */
    private static String displayName(String name, String email) {
        String value = name == null || name.isBlank() ? email.substring(0, email.indexOf('@')) : name.strip();
        return value.length() > 100 ? value.substring(0, 100) : value;
    }

    private static boolean tooLong(String password) {
        return password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES;
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
