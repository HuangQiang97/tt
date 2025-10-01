-- KEYS[1]: a string, the key for the rate limiter, e.g., "rate:limiter:live:video123"
-- ARGV[1]: a number, the token refill rate per second
-- ARGV[2]: a number, the maximum capacity of the bucket
-- ARGV[3]: a number, the current timestamp in milliseconds
-- ARGV[4]: a number, tokens to acquire for this request (usually 1)

local key = KEYS[1]
local rate = tonumber(ARGV[1])
local capacity = tonumber(ARGV[2])
local now = tonumber(ARGV[3])
local requested = tonumber(ARGV[4])

-- Get current state from Redis
local limiter_info = redis.call("HMGET", key, "tokens", "last_refill_ts")
local last_tokens = tonumber(limiter_info[1])
local last_ts = tonumber(limiter_info[2])

-- If the limiter does not exist, initialize it
if last_tokens == nil then
    last_tokens = capacity
    last_ts = now
end

-- Calculate time elapsed and new tokens to add
local elapsed = math.max(0, now - last_ts)
local new_tokens = math.floor(elapsed / 1000) * rate

-- Refill the bucket
local current_tokens = math.min(capacity, last_tokens + new_tokens)
local current_ts = last_ts + math.floor(elapsed / 1000) * 1000

-- If there are enough tokens, consume them and update the state
if current_tokens >= requested then
    current_tokens = current_tokens - requested
    redis.call("HMSET", key, "tokens", current_tokens, "last_refill_ts", current_ts)
    -- Set an expiration time to clean up inactive limiters
    redis.call("EXPIRE", key, math.ceil(capacity / rate) * 2)
    return 1 -- 1 for success
else
    -- Not enough tokens, just update state without consuming
    redis.call("HMSET", key, "tokens", current_tokens, "last_refill_ts", current_ts)
    redis.call("EXPIRE", key, math.ceil(capacity / rate) * 2)
    return 0 -- 0 for failure
end