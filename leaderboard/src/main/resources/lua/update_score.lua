local entityId = KEYS[1]
local newScore = tonumber(ARGV[1])
local oldZSet = ARGV[2]
local newZSet = ARGV[3]
local entityLocationKey = ARGV[4]

-- 在目标ZSET中增加分数并获取新分数
redis.call('ZADD', newZSet, newScore, entityId)
-- 更新成员位置映射
redis.call('HSET', entityLocationKey, entityId, ARGV[5])

-- 边界检查: 判断新分数是否需要迁移
if ( oldZSet ~= newZSet ) then
    -- 需要迁移
    redis.call('ZREM', oldZSet, entityId)
    return 0
end

-- 无需迁移
return 1