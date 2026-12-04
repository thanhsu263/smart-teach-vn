package com.smartteach.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.smartteach.auth.dto.LoginRequest;
import com.smartteach.auth.dto.RegisterRequest;
import com.smartteach.auth.service.GoogleIdTokenVerifier.GoogleIdentity;
import com.smartteach.common.exception.ApiException;
import com.smartteach.user.dto.UserResponse;
import com.smartteach.user.entity.Role;
import com.smartteach.user.entity.User;
import com.smartteach.user.mapper.UserMapper;
import com.smartteach.user.service.UserService;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;

class AuthServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    private final UserService userService = mock(UserService.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final TokenService tokenService = mock(TokenService.class);
    private final RefreshTokenService refreshTokenService = mock(RefreshTokenService.class);
    private final UserMapper userMapper = mock(UserMapper.class);
    private final GoogleIdTokenVerifier googleVerifier = mock(GoogleIdTokenVerifier.class);
    private AuthService service;

    @BeforeEach
    void setUp() {
        when(passwordEncoder.encode(anyString())).thenAnswer(inv -> "bcrypt:" + inv.getArgument(0));
        when(tokenService.createAccessToken(any())).thenReturn("access");
        when(tokenService.accessTokenTtlSeconds()).thenReturn(900L);
        when(refreshTokenService.issue(any())).thenReturn(new RefreshTokenService.IssuedToken("refresh", NOW));
        when(userMapper.toResponse(any(), any())).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            return new UserResponse(u.getId(), u.getEmail(), u.getFullName(), u.getRole(), u.isEmailNotifications(),
                    null, false);
        });
        service = new AuthService(userService, passwordEncoder, tokenService, refreshTokenService, userMapper,
                googleVerifier, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void registerNormalisesEmailAndAlwaysCreatesTeacher() {
        AuthService.AuthResult result = service.register(
                new RegisterRequest("  Teacher@Example.COM ", "Secret123!", "  Cô Lan  "));

        assertThat(result.response().user().email()).isEqualTo("teacher@example.com");
        assertThat(result.response().user().fullName()).isEqualTo("Cô Lan");
        assertThat(result.response().user().role()).isEqualTo(Role.TEACHER);
        assertThat(result.response().accessToken()).isEqualTo("access");
        assertThat(result.refreshToken().value()).isEqualTo("refresh");
        verify(userService).save(org.mockito.ArgumentMatchers.argThat(
                u -> u.getPasswordHash().equals("bcrypt:Secret123!")));
    }

    @Test
    void registerWithTakenEmailIsConflict() {
        when(userService.existsByEmail("taken@example.com")).thenReturn(true);

        assertStatus(() -> service.register(new RegisterRequest("taken@example.com", "Secret123!", "A")),
                HttpStatus.CONFLICT);
        verify(userService, never()).save(any());
    }

    @Test
    void registerRejectsPasswordLongerThan72Bytes() {
        // 40 Vietnamese characters fit @Size(max = 72) but take 80+ bytes in UTF-8.
        String password = "ệ".repeat(40);

        assertStatus(() -> service.register(new RegisterRequest("a@example.com", password, "A")),
                HttpStatus.BAD_REQUEST);
    }

    @Test
    void loginWithWrongPasswordIsUnauthorized() {
        User user = new User("t@example.com", "stored-hash", "T", Role.TEACHER, NOW);
        when(userService.findByEmail("t@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong", "stored-hash")).thenReturn(false);

        assertStatus(() -> service.login(new LoginRequest("t@example.com", "wrong")), HttpStatus.UNAUTHORIZED);
        verify(refreshTokenService, never()).issue(any());
    }

    @Test
    void loginWithUnknownEmailStillChecksAPasswordHash() {
        when(userService.findByEmail(any())).thenReturn(Optional.empty());
        when(passwordEncoder.matches(anyString(), anyString())).thenReturn(true);

        assertStatus(() -> service.login(new LoginRequest("nobody@example.com", "x")), HttpStatus.UNAUTHORIZED);
        // Compared against the dummy hash so the response time does not reveal which emails exist.
        verify(passwordEncoder).matches(eq("x"), anyString());
    }

    @Test
    void loginWithCorrectPasswordIssuesTokens() {
        User user = new User("t@example.com", "stored-hash", "T", Role.TEACHER, NOW);
        when(userService.findByEmail("t@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Secret123!", "stored-hash")).thenReturn(true);

        AuthService.AuthResult result = service.login(new LoginRequest("T@example.com", "Secret123!"));

        assertThat(result.response().accessToken()).isEqualTo("access");
        verify(refreshTokenService).issue(user);
    }

    @Test
    void passwordLoginIsRefusedForAccountWithoutPassword() {
        User user = new User("g@example.com", null, "G", Role.TEACHER, NOW);
        when(userService.findByEmail("g@example.com")).thenReturn(Optional.of(user));
        // Even the dummy hash's own text must not get in.
        when(passwordEncoder.matches(anyString(), anyString())).thenReturn(true);

        assertStatus(() -> service.login(new LoginRequest("g@example.com", "anything")), HttpStatus.UNAUTHORIZED);
        verify(refreshTokenService, never()).issue(any());
    }

    @Test
    void googleSignInIsUnavailableWithoutClientId() {
        when(googleVerifier.enabled()).thenReturn(false);

        assertStatus(() -> service.loginWithGoogle("token"), HttpStatus.SERVICE_UNAVAILABLE);
        verify(googleVerifier, never()).verify(any());
    }

    @Test
    void googleSignInNeedsAVerifiedEmail() {
        givenGoogle(new GoogleIdentity("sub-1", "g@example.com", false, "G"));

        assertStatus(() -> service.loginWithGoogle("token"), HttpStatus.UNAUTHORIZED);
        verify(refreshTokenService, never()).issue(any());
    }

    @Test
    void googleSignInFindsAccountByGoogleId() {
        User user = new User("old@example.com", null, "G", Role.TEACHER, NOW);
        givenGoogle(new GoogleIdentity("sub-1", "new@example.com", true, "G"));
        when(userService.findByGoogleSub("sub-1")).thenReturn(Optional.of(user));

        service.loginWithGoogle("token");

        verify(refreshTokenService).issue(user);
        verify(userService, never()).findByEmail(any());
        verify(userService, never()).save(any());
    }

    @Test
    void firstGoogleSignInLinksAccountWithSameEmail() {
        User user = new User("t@example.com", "stored-hash", "T", Role.TEACHER, NOW);
        givenGoogle(new GoogleIdentity("sub-1", "T@Example.com", true, "Google name"));
        when(userService.findByEmail("t@example.com")).thenReturn(Optional.of(user));
        when(userService.save(user)).thenReturn(user);

        service.loginWithGoogle("token");

        assertThat(user.getGoogleSub()).isEqualTo("sub-1");
        assertThat(user.getPasswordHash()).isEqualTo("stored-hash");
        assertThat(user.getFullName()).isEqualTo("T");
        verify(refreshTokenService).issue(user);
    }

    @Test
    void googleSignInRefusesEmailLinkedToAnotherGoogleAccount() {
        User user = new User("t@example.com", "stored-hash", "T", Role.TEACHER, NOW);
        user.setGoogleSub("sub-old");
        givenGoogle(new GoogleIdentity("sub-new", "t@example.com", true, "T"));
        when(userService.findByEmail("t@example.com")).thenReturn(Optional.of(user));

        assertStatus(() -> service.loginWithGoogle("token"), HttpStatus.CONFLICT);
        verify(userService, never()).save(any());
    }

    @Test
    void firstGoogleSignInWithNewEmailCreatesTeacherWithoutPassword() {
        givenGoogle(new GoogleIdentity("sub-1", "new@example.com", true, " "));
        when(userService.findByEmail("new@example.com")).thenReturn(Optional.empty());
        when(userService.save(any())).thenAnswer(inv -> inv.getArgument(0));

        AuthService.AuthResult result = service.loginWithGoogle("token");

        assertThat(result.response().user().role()).isEqualTo(Role.TEACHER);
        // No name in the Google profile: the part of the email before "@".
        assertThat(result.response().user().fullName()).isEqualTo("new");
        verify(userService).save(org.mockito.ArgumentMatchers.argThat(
                u -> u.getPasswordHash() == null && "sub-1".equals(u.getGoogleSub())));
    }

    @Test
    void refreshWithoutCookieIsUnauthorized() {
        assertStatus(() -> service.refresh(null), HttpStatus.UNAUTHORIZED);
        assertStatus(() -> service.refresh(" "), HttpStatus.UNAUTHORIZED);
    }

    @Test
    void logoutWithoutCookieDoesNothing() {
        service.logout(null);
        verify(refreshTokenService, never()).revoke(any());
    }

    private void givenGoogle(GoogleIdentity identity) {
        when(googleVerifier.enabled()).thenReturn(true);
        when(googleVerifier.verify("token")).thenReturn(identity);
    }

    private static void assertStatus(org.assertj.core.api.ThrowableAssert.ThrowingCallable call, HttpStatus status) {
        assertThatThrownBy(call)
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).getStatus())
                .isEqualTo(status);
    }
}
