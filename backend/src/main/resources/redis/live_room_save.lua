-- Saves a live room only if nobody else saved it since we read it (compare-and-set on the
-- version), then tells every backend instance about the new state. Redis runs the script as one
-- step, so the states are also published in version order.
-- KEYS[1] = room hash, KEYS[2] = open rooms (sorted set, score = expiry in ms)
-- ARGV[1] = version we read ('' = the room must not exist yet), ARGV[2] = new version,
-- ARGV[3] = room JSON, ARGV[4] = time to keep in ms, ARGV[5] = now in ms, ARGV[6] = PIN,
-- ARGV[7] = '1' if the game has ended, ARGV[8] = channel, ARGV[9] = state JSON for the clients
local current = redis.call('HGET', KEYS[1], 'version')
if (current or '') ~= ARGV[1] then
    return 0
end
redis.call('HSET', KEYS[1], 'version', ARGV[2], 'data', ARGV[3])
redis.call('PEXPIRE', KEYS[1], ARGV[4])
if ARGV[7] == '1' then
    redis.call('ZREM', KEYS[2], ARGV[6])
else
    redis.call('ZADD', KEYS[2], tonumber(ARGV[5]) + tonumber(ARGV[4]), ARGV[6])
end
redis.call('PUBLISH', ARGV[8], ARGV[9])
return 1
