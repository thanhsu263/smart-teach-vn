-- One token bucket per key, read and updated in a single step so parallel requests on several
-- instances cannot both take the last token.
-- KEYS[1] = bucket hash; ARGV = capacity, period in ms, now in ms.
-- Returns 0 if a token was taken, otherwise the milliseconds until the next token.
local capacity = tonumber(ARGV[1])
local period = tonumber(ARGV[2])
local now = tonumber(ARGV[3])

local state = redis.call('HMGET', KEYS[1], 'tokens', 'at')
local tokens = tonumber(state[1]) or capacity
local at = tonumber(state[2]) or now

if now > at then
    tokens = math.min(capacity, tokens + (now - at) * capacity / period)
    at = now
end

local wait = 0
if tokens >= 1 then
    tokens = tokens - 1
else
    wait = math.ceil((1 - tokens) * period / capacity)
end

redis.call('HSET', KEYS[1], 'tokens', tostring(tokens), 'at', tostring(at))
-- After one period the bucket would be full again, which is the same as having no bucket.
redis.call('PEXPIRE', KEYS[1], period)
return wait
