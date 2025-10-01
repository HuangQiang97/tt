local entityId = KEYS[1]
local increment = tonumber(ARGV[1])
local currentZSet = ARGV[2]
local targetZSet = ARGV[3]
local entityLocationKey = ARGV[4]

-- 在当前ZSET中增加分数并获取新分数
local newScore = redis.call('ZINCRBY', currentZSet, increment, entityId)

-- 边界检查: 判断新分数是否需要迁移
if ( currentZSet ~= targetZSet then
    -- 3需要迁移
    redis.call('ZREM', currentZSet, entityId)
    redis.call('ZADD', targetZSet, newScore, entityId)
    -- 更新成员位置映射
    redis.call('HSET', entityLocationKey, entityId, ARGV[5])
    return 0
end

-- 无需迁移
return 1