package com.smartteach.user.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 254)
    private String email;

    /** Null for accounts created with Google that never set a password. */
    @Column(name = "password_hash", length = 100)
    private String passwordHash;

    /** Google's stable account id ("sub"), set after the first Google sign-in. */
    @Column(name = "google_sub", length = 255)
    private String googleSub;

    @Column(name = "full_name", nullable = false, length = 100)
    private String fullName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /** Assignment reminders and summaries by email. Password reset mails are sent either way. */
    @Column(name = "email_notifications", nullable = false)
    private boolean emailNotifications = true;

    /** Pro plan end. Changed only through UserRepository's single-statement updates, never by setter. */
    @Setter(AccessLevel.NONE)
    @Column(name = "pro_until", insertable = false, updatable = false)
    private Instant proUntil;

    public User(String email, String passwordHash, String fullName, Role role, Instant createdAt) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.fullName = fullName;
        this.role = role;
        this.createdAt = createdAt;
    }

    /** Admins can use everything, so they count as Pro without a plan. */
    public boolean hasPro(Instant now) {
        return role == Role.ADMIN || (proUntil != null && proUntil.isAfter(now));
    }
}
