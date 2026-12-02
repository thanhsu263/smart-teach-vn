package com.smartteach.live.service;

import com.smartteach.live.dto.LiveState;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Live rooms in Redis, so every backend instance sees the same game.
 *
 * <ul>
 *   <li>{@code live:room:{pin}}: hash with the room as JSON and its version; expires on its own</li>
 *   <li>{@code live:rooms}: sorted set of rooms that have not ended, to count them</li>
 *   <li>{@code live:owner:{teacherId}}: the teacher's latest room</li>
 *   <li>{@code live:deadlines}: sorted set of open questions ({@code pin:position}) by end time</li>
 *   <li>channel {@code live:states}: every new state, for all instances</li>
 * </ul>
 */
@Component
class LiveRoomStore {

    static final String CHANNEL = "live:states";
    static final String OPEN_ROOMS = "live:rooms";
    static final String DEADLINES = "live:deadlines";
    private static final String ROOM_PREFIX = "live:room:";
    private static final String OWNER_PREFIX = "live:owner:";
    private static final RedisScript<Long> SAVE =
            RedisScript.of(new ClassPathResource("redis/live_room_save.lua"), Long.class);

    private final StringRedisTemplate redis;
    private final JsonMapper json;

    LiveRoomStore(StringRedisTemplate redis, JsonMapper json) {
        this.redis = redis;
        this.json = json;
    }

    Optional<LiveRoom> load(String pin) {
        String data = (String) redis.opsForHash().get(ROOM_PREFIX + pin, "data");
        return Optional.ofNullable(data).map(value -> json.readValue(value, LiveRoom.class));
    }

    /** Stores a new room; false if the PIN is taken. */
    boolean insert(LiveRoom room, LiveState state, Instant now) {
        return save(room, "", state, now);
    }

    /**
     * Stores the changed room and publishes its state, but only if it still has the version that
     * was loaded. False means another change came first: load again and redo the change.
     */
    boolean update(LiveRoom room, long loadedVersion, LiveState state, Instant now) {
        return save(room, String.valueOf(loadedVersion), state, now);
    }

    private boolean save(LiveRoom room, String expectedVersion, LiveState state, Instant now) {
        Long saved = redis.execute(SAVE, List.of(ROOM_PREFIX + room.pin(), OPEN_ROOMS),
                expectedVersion,
                String.valueOf(room.version()),
                json.writeValueAsString(room),
                String.valueOf(room.keepFor().toMillis()),
                String.valueOf(now.toEpochMilli()),
                room.pin(),
                room.status() == LiveStatus.ENDED ? "1" : "0",
                CHANNEL,
                json.writeValueAsString(state));
        return saved != null && saved == 1;
    }

    /** Remembers the teacher's new room and returns the one before it, if any. */
    Optional<String> replaceOwnerRoom(Long ownerId, String pin) {
        String key = OWNER_PREFIX + ownerId;
        String previous = redis.opsForValue().getAndSet(key, pin);
        redis.expire(key, LiveRoom.KEEP_IDLE);
        return Optional.ofNullable(previous).filter(p -> !p.equals(pin));
    }

    long openRoomCount(Instant now) {
        Long count = redis.opsForZSet().count(OPEN_ROOMS, now.toEpochMilli(), Double.POSITIVE_INFINITY);
        return count == null ? 0 : count;
    }

    /** Rooms that expired without ending leave their PIN in the set; this drops them. */
    void removeExpiredRooms(Instant now) {
        redis.opsForZSet().removeRangeByScore(OPEN_ROOMS, Double.NEGATIVE_INFINITY, now.toEpochMilli());
    }

    void addDeadline(String pin, int position, Instant endsAt) {
        redis.opsForZSet().add(DEADLINES, pin + ":" + position, endsAt.toEpochMilli());
    }

    /** Questions whose time is up, as {@code pin:position}. */
    Set<String> dueDeadlines(Instant now) {
        Set<String> due = redis.opsForZSet().rangeByScore(DEADLINES, Double.NEGATIVE_INFINITY, now.toEpochMilli());
        return due == null ? Set.of() : due;
    }

    /**
     * Removes a deadline. Only one instance gets true for the same deadline, so only that one
     * closes the question.
     */
    boolean claimDeadline(String member) {
        Long removed = redis.opsForZSet().remove(DEADLINES, member);
        return removed != null && removed == 1;
    }
}
