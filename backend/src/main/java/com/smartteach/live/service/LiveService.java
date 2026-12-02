package com.smartteach.live.service;

import com.smartteach.common.exception.ApiException;
import com.smartteach.common.security.Hashing;
import com.smartteach.live.dto.JoinResponse;
import com.smartteach.live.dto.LiveState;
import com.smartteach.live.dto.PlayerView;
import com.smartteach.quiz.dto.QuizResponse;
import com.smartteach.quiz.service.Grading;
import com.smartteach.quiz.service.QuizService;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.MeterBinder;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

/**
 * Live games are short (one lesson) and need fast updates, so they live in Redis instead of the
 * database. Any backend instance can serve any request: each change loads the room, applies the
 * rule in {@link LiveRoom} and saves it back with a version check (optimistic locking, like JPA's
 * {@code @Version}). If another instance saved first, the change is redone on the fresh room.
 * Every saved state is published to all instances, which push it to {@code /topic/live/{pin}}
 * (see {@link LiveStateRelay}).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LiveService implements MeterBinder {

    public static final String TOPIC_PREFIX = "/topic/live/";
    static final int MAX_ROOMS = 200;
    private static final int PIN_ATTEMPTS = 20;
    /** 50 players answering in the same second is the worst case; one attempt takes about 1 ms. */
    private static final int SAVE_ATTEMPTS = 50;

    private final QuizService quizService;
    private final LiveRoomStore store;
    private final Clock clock;

    private final SecureRandom random = new SecureRandom();

    /** Spring Boot calls this for every MeterBinder bean; the gauge is read on every scrape. */
    @Override
    public void bindTo(MeterRegistry registry) {
        Gauge.builder("smartteach.live.rooms.open", this, LiveService::openRoomCount)
                .description("Live quiz rooms that have not ended")
                .register(registry);
    }

    double openRoomCount() {
        try {
            return store.openRoomCount(clock.instant());
        } catch (DataAccessException e) {
            return Double.NaN;
        }
    }

    /** Opens a room for one of the teacher's quizzes. A teacher hosts one game at a time: an older one is ended. */
    public LiveState create(Long ownerId, Long quizId) {
        QuizResponse quiz = quizService.get(ownerId, quizId);
        if (quiz.questions().isEmpty()) {
            throw ApiException.conflict("The quiz has no questions");
        }
        // A live game reveals the answer after each question; nobody can grade an essay that fast.
        if (quiz.questions().stream().anyMatch(q -> !Grading.isAutoGraded(q.kind()))) {
            throw ApiException.conflict("Essay questions cannot be played live");
        }
        if (store.openRoomCount(clock.instant()) >= MAX_ROOMS) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Too many live games right now, try again later");
        }
        for (int i = 0; i < PIN_ATTEMPTS; i++) {
            String pin = "%06d".formatted(random.nextInt(1_000_000));
            Instant now = clock.instant();
            LiveRoom room = new LiveRoom(pin, ownerId, quiz.title(), quiz.questions(), now);
            LiveState state = room.state(now);
            if (store.insert(room, state, now)) {
                store.replaceOwnerRoom(ownerId, pin).ifPresent(previous -> endIfPresent(ownerId, previous));
                return state;
            }
        }
        throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Could not find a free PIN, try again");
    }

    public LiveState hostState(Long ownerId, String pin) {
        return ownedRoom(ownerId, pin).state(clock.instant());
    }

    public LiveState next(Long ownerId, String pin) {
        LiveState state = update(pin, ownerId, LiveRoom::next);
        if (state.status() == LiveStatus.QUESTION) {
            store.addDeadline(pin, state.question().position(), state.question().endsAt());
        }
        return state;
    }

    public LiveState end(Long ownerId, String pin) {
        return update(pin, ownerId, LiveRoom::end);
    }

    public LiveState removePlayer(Long ownerId, String pin, int playerId) {
        return update(pin, ownerId, (room, now) -> room.remove(playerId, now));
    }

    public LiveState publicState(String pin) {
        return room(pin).state(clock.instant());
    }

    public JoinResponse join(String pin, String nickname) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        String tokenHash = Hashing.sha256Hex(token);
        LiveRoom.JoinedPlayer player = change(pin, null, (room, now) -> room.join(nickname, tokenHash, now)).result();
        return new JoinResponse(player.id(), player.nickname(), token);
    }

    public PlayerView player(String pin, String token) {
        return room(pin).playerView(hash(token));
    }

    public void answer(String pin, String token, int position, JsonNode answer) {
        String tokenHash = hash(token);
        update(pin, null, (room, now) -> room.answer(tokenHash, position, answer, now));
    }

    /**
     * Runs on every instance, so a question still closes when the instance that opened it is gone.
     * Removing the deadline from Redis is the claim: only the instance that removed it goes on.
     */
    @Scheduled(fixedDelay = 500)
    void closeDueQuestions() {
        for (String deadline : store.dueDeadlines(clock.instant())) {
            if (!store.claimDeadline(deadline)) {
                continue;
            }
            int colon = deadline.lastIndexOf(':');
            String pin = deadline.substring(0, colon);
            int position = Integer.parseInt(deadline.substring(colon + 1));
            try {
                update(pin, null, (room, now) -> room.timeUp(position, now));
            } catch (ApiException e) {
                log.debug("Live game {} is gone, question {} needs no closing", pin, position);
            } catch (RuntimeException e) {
                log.error("Closing question {} of live game {} failed", position, pin, e);
            }
        }
    }

    @Scheduled(fixedDelay = 60_000)
    void removeExpiredRooms() {
        store.removeExpiredRooms(clock.instant());
    }

    private LiveState update(String pin, Long ownerId, BiConsumer<LiveRoom, Instant> action) {
        return change(pin, ownerId, (room, now) -> {
            action.accept(room, now);
            return null;
        }).state();
    }

    /**
     * Load, change, save if nobody saved in between; otherwise try again on the fresh room. A rule
     * violation (ApiException) stops at once and nothing is saved. {@code ownerId} null means the
     * caller is a player, not the host.
     */
    private <T> Changed<T> change(String pin, Long ownerId, BiFunction<LiveRoom, Instant, T> action) {
        for (int attempt = 1; attempt <= SAVE_ATTEMPTS; attempt++) {
            LiveRoom room = ownerId == null ? room(pin) : ownedRoom(ownerId, pin);
            long loadedVersion = room.version();
            Instant now = clock.instant();
            T result = action.apply(room, now);
            LiveState state = room.state(now);
            // An action that changed nothing (e.g. a late timer) is not saved or published.
            if (room.version() == loadedVersion || store.update(room, loadedVersion, state, now)) {
                return new Changed<>(result, state);
            }
            backOff(attempt);
        }
        throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "The game is busy, try again");
    }

    /** A random wait, so parallel retries do not collide again. */
    private static void backOff(int attempt) {
        try {
            Thread.sleep(ThreadLocalRandom.current().nextLong(1, Math.min(20, 2L * attempt) + 1));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "The game is busy, try again");
        }
    }

    private void endIfPresent(Long ownerId, String pin) {
        try {
            end(ownerId, pin);
        } catch (ApiException e) {
            log.debug("Previous live game {} already expired", pin);
        }
    }

    private LiveRoom room(String pin) {
        if (pin == null) {
            throw ApiException.notFound("Game not found");
        }
        return store.load(pin).orElseThrow(() -> ApiException.notFound("Game not found"));
    }

    /** Another teacher's room is reported as missing, like every other resource. */
    private LiveRoom ownedRoom(Long ownerId, String pin) {
        LiveRoom room = room(pin);
        if (!room.ownerId().equals(ownerId)) {
            throw ApiException.notFound("Game not found");
        }
        return room;
    }

    private static String hash(String token) {
        return token == null || token.isBlank() ? null : Hashing.sha256Hex(token);
    }

    private record Changed<T>(T result, LiveState state) {
    }
}
