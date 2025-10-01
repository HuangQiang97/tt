-- KEYS[1]: the key for the main hash, e.g., "danmaku:limiter:video:123"
-- ARGV[1]: the minute index, e.g., "2" for the second minute
-- ARGV[2]: rate, tokens to generate per second for this minute's bucket
-- ARGV[3]: capacity, the max tokens for this minute's bucket
-- ARGV[4]: current timestamp in milliseconds
-- ARGV[5]: tokens requested (usually 1)

local key = KEYS[1]
local minute_field_prefix = ARGV[1]
local rate = tonumber(ARGV[2])
local capacity = tonumber(ARGV[3])
local now = tonumber(ARGV[4])
local requested = tonumber(ARGV[5])

-- Construct the actual field names for the hash
local tokens_field = minute_field_prefix .. ":tokens"
local ts_field = minute_field_prefix .. ":ts"

-- Get the state of the specific minute's bucket from the hash
local limiter_info = redis.call("HMGET", key, tokens_field, ts_field)
local last_tokens = tonumber(limiter_info[1])
local last_ts = tonumber(limiter_info[2])

-- Initialize if this minute's bucket hasn't been used before
if last_tokens == nil then
    last_tokens = capacity
    last_ts = now
end

-- Refill logic (same as standard token bucket)
local elapsed = math.max(0, now - last_ts)
local new_tokens = math.floor(elapsed / 1000) * rate

local current_tokens = math.min(capacity, last_tokens + new_tokens)
-- Update timestamp to the last full second boundary for precise refills
local current_ts = last_ts + math.floor(elapsed / 1000) * 1000

-- Attempt to consume tokens
if current_tokens >= requested then
    current_tokens = current_tokens - requested
    -- Atomically update the two fields for this minute
    redis.call("HMSET", key, tokens_field, current_tokens, ts_field, current_ts)
    -- It's good practice to set an overall expiry on the hash to clear old data
    redis.call("EXPIRE", key, 3600 * 24) -- Expire in 24 hours
    return 1 -- Success
else
    -- Not enough tokens, just update state without consuming
    redis.call("HMSET", key, tokens_field, current_tokens, ts_field, current_ts)
    redis.call("EXPIRE", key, 3600 * 24)
    return 0 -- Failure
end