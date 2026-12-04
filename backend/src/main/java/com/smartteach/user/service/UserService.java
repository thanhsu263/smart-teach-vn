package com.smartteach.user.service;

import com.smartteach.common.dto.PageResponse;
import com.smartteach.common.exception.ApiException;
import com.smartteach.user.dto.AdminUserResponse;
import com.smartteach.user.dto.SettingsRequest;
import com.smartteach.user.dto.UserResponse;
import com.smartteach.user.entity.User;
import com.smartteach.user.mapper.UserMapper;
import com.smartteach.user.repository.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository userRepository;
    private final UserMapper userMapper;
    private final Clock clock;

    public UserResponse getById(Long id) {
        return toResponse(find(id));
    }

    public UserResponse toResponse(User user) {
        return userMapper.toResponse(user, clock.instant());
    }

    @Transactional
    public UserResponse updateSettings(Long id, SettingsRequest request) {
        User user = find(id);
        user.setEmailNotifications(request.emailNotifications());
        return toResponse(user);
    }

    /** Read from the database on every call: a plan bought a minute ago must work before the token renews. */
    public boolean hasPro(Long id) {
        return find(id).hasPro(clock.instant());
    }

    /** Adds days to the user's Pro plan and returns the new end. Called inside the caller's transaction. */
    @Transactional
    public Instant extendPro(Long id, int days, Instant now) {
        if (userRepository.extendPro(id, days, now) == 0) {
            throw ApiException.notFound("User not found");
        }
        return find(id).getProUntil();
    }

    @Transactional
    public void revokePro(Long id) {
        if (userRepository.clearPro(id) == 0) {
            throw ApiException.notFound("User not found");
        }
    }

    public PageResponse<AdminUserResponse> search(String query, Pageable pageable) {
        String q = query == null ? "" : query.strip().toLowerCase(Locale.ROOT);
        Instant now = clock.instant();
        return PageResponse.from(userRepository.search(q, pageable).map(user -> userMapper.toAdminResponse(user, now)));
    }

    public AdminUserResponse getForAdmin(Long id) {
        return userMapper.toAdminResponse(find(id), clock.instant());
    }

    public Optional<User> findById(Long id) {
        return userRepository.findById(id);
    }

    /** The email must already be normalised (trimmed, lower case), as it is stored that way. */
    public Optional<User> findByEmail(String email) {
        return userRepository.findByEmail(email);
    }

    public Optional<User> findByGoogleSub(String googleSub) {
        return userRepository.findByGoogleSub(googleSub);
    }

    public boolean existsByEmail(String email) {
        return userRepository.existsByEmail(email);
    }

    /** Flushes at once, so a duplicate email fails here (unique index) and the caller can report it. */
    @Transactional
    public User save(User user) {
        return userRepository.saveAndFlush(user);
    }

    private User find(Long id) {
        return userRepository.findById(id).orElseThrow(() -> ApiException.notFound("User not found"));
    }
}
