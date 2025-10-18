package tiktoc.common.service.impl;

import lombok.Getter;
import org.springframework.data.redis.core.*;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.data.redis.serializer.RedisSerializer;
import tiktoc.common.dto.post.ZSetMember;
import tiktoc.common.service.RedisService;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

/**
 * redis操作实现类
 *
 * @author huangqiang
 */
public class RedisServiceImpl implements RedisService {
    private final RedisTemplate<String, Object> redisTemplate;
    @Getter
    private final RedisSerializer<String> keySerializer;
    @Getter
    private final RedisSerializer<String> hashKeySerializer;
    @Getter
    private final RedisSerializer<Object> hashValueSerializer;
    @Getter
    private final RedisSerializer<Object> valueSerializer;

    @SuppressWarnings("unchecked")
    public RedisServiceImpl(RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
        this.keySerializer = (RedisSerializer<String>) redisTemplate.getKeySerializer();
        this.hashKeySerializer = (RedisSerializer<String>) redisTemplate.getHashKeySerializer();
        this.hashValueSerializer = (RedisSerializer<Object>) redisTemplate.getHashValueSerializer();
        this.valueSerializer = (RedisSerializer<Object>) redisTemplate.getValueSerializer();
    }

    private static List<ZSetMember> typedTupleToZSetValue(Set<ZSetOperations.TypedTuple<Object>> set) {
        List<ZSetMember> zSetMembers = new ArrayList<>();
        if (set != null) {
            for (ZSetOperations.TypedTuple<Object> tuple : set) {
                if (tuple.getValue() != null && tuple.getScore() != null) {
                    zSetMembers.add(new ZSetMember(
                            Long.parseLong(Objects.requireNonNull(tuple.getValue()).toString()),
                            tuple.getScore()
                    ));
                }
            }
        }
        return zSetMembers;
    }

    @Override
    public void set(String key, Object value, long time) {
        redisTemplate.opsForValue().set(key, value, time, TimeUnit.SECONDS);
    }

    @Override
    public void setRemove(String key, Object... value) {
        redisTemplate.opsForSet().remove(key, value);
    }

    @Override
    public void setAdd(String key, Object... value) {
        redisTemplate.opsForSet().add(key, value);
    }

    @Override
    public Set<Object> setMembers(String key) {
        return redisTemplate.opsForSet().members(key);
    }

    @Override
    public boolean inSet(String key, Object value) {
        Boolean result = redisTemplate.opsForSet().isMember(key, value);
        return Boolean.TRUE.equals(result);
    }

    @Override
    public void zSetAddBatch(String key, Map<String, Double> values) {
        if (values == null || values.isEmpty()) {
            return;
        }

        // 将 Map 转换为 Set<TypedTuple<Object>> 以适应 add 方法
        Set<ZSetOperations.TypedTuple<Object>> typedTuples = new HashSet<>();
        for (Map.Entry<String, Double> entry : values.entrySet()) {
            ZSetOperations.TypedTuple<Object> tuple = new DefaultTypedTuple<>(entry.getKey(), entry.getValue());
            typedTuples.add(tuple);
        }
        redisTemplate.opsForZSet().add(key, typedTuples);
    }

    @Override
    public Long zSetCard(String key) {
        return redisTemplate.opsForZSet().zCard(key);
    }

    @Override
    public void zSetAdd(String key, Object value, long score) {
        redisTemplate.opsForZSet().add(key, value, score);

    }

    @Override
    public List<ZSetMember> zSetRangeByScoreDesc(String key, double min, double max, int limit) {
        Set<ZSetOperations.TypedTuple<Object>> set = redisTemplate.opsForZSet().reverseRangeByScoreWithScores(
                key,
                min,
                max,
                0,
                limit
        );
        return typedTupleToZSetValue(set);
    }

    @Override
    public void zSetRemoveRange(String key, long start, long end) {
        redisTemplate.opsForZSet().removeRange(key, start, end);
    }

    @Override
    public void zSetRemove(String key, Object value) {
        redisTemplate.opsForZSet().remove(key, value);
    }

    @Override
    public boolean inZSet(String key, Object value) {
        Double score = redisTemplate.opsForZSet().score(key, value);
        return score != null;
    }

    @Override
    public Set<Object> zSetMembers(String key) {
        // 获得全部成员
        return redisTemplate.opsForZSet().range(key, 0, -1);
    }

    @Override
    public Long zSetCount(String key, double min, double max) {
        return redisTemplate.opsForZSet().count(key, min, max);
    }

    @Override
    public Double zSetScore(String key, Object value) {
        return redisTemplate.opsForZSet().score(key, value);
    }

    @Override
    public Long zSetReverseRank(String key, Object value) {
        return redisTemplate.opsForZSet().reverseRank(key, value);
    }

    @Override
    public List<ZSetMember> zSetReverseRangeWithScores(String key, long start, long end) {
        Set<ZSetOperations.TypedTuple<Object>> set = redisTemplate.opsForZSet().reverseRangeWithScores(key, start, end);
        return typedTupleToZSetValue(set);
    }

    @Override
    public List<ZSetMember> zSetRangeWithScores(String key, long start, long end) {
        Set<ZSetOperations.TypedTuple<Object>> set = redisTemplate.opsForZSet().rangeWithScores(key, start, end);
        return typedTupleToZSetValue(set);
    }

    @Override
    public List<ZSetMember> zsetRangeByScoreWithScores(String key, double min, double max, long offset, long count) {
        return typedTupleToZSetValue(redisTemplate.opsForZSet().rangeByScoreWithScores(key, min, max, offset, count));
    }

    @Override
    public List<ZSetMember> zSetReverseRangeByScoreWithScores(String key, double min, double max, long offset, long count) {
        return typedTupleToZSetValue(redisTemplate.opsForZSet().reverseRangeByScoreWithScores(key, min, max, offset, count));
    }

    @Override
    public void set(String key, Object value) {
        redisTemplate.opsForValue().set(key, value);
    }

    @Override
    public Object get(String key) {
        return redisTemplate.opsForValue().get(key);
    }

    @Override
    public Boolean del(String key) {
        return redisTemplate.delete(key);
    }

    @Override
    public Long del(List<String> keys) {
        return redisTemplate.delete(keys);
    }

    @Override
    public Boolean expire(String key, long time) {
        return redisTemplate.expire(key, time, TimeUnit.SECONDS);
    }

    @Override
    public Long getExpire(String key) {
        return redisTemplate.getExpire(key, TimeUnit.SECONDS);
    }

    @Override
    public Boolean hasKey(String key) {
        return redisTemplate.hasKey(key);
    }

    @Override
    public Long incrBy(String key, long delta) {
        return redisTemplate.opsForValue().increment(key, delta);
    }

    @Override
    public Long decrBy(String key, long delta) {
        return redisTemplate.opsForValue().increment(key, -delta);
    }

    @Override
    public Object hGet(String key, String hashKey) {
        return redisTemplate.opsForHash().get(key, hashKey);
    }

    @Override
    public Boolean hSet(String key, String hashKey, Object value, long time) {
        redisTemplate.opsForHash().put(key, hashKey, value);
        return expire(key, time);
    }

    @Override
    public void hSet(String key, String hashKey, Object value) {
        redisTemplate.opsForHash().put(key, hashKey, value);
    }

    @Override
    public Map<Object, Object> hGetAll(String key) {
        return redisTemplate.opsForHash().entries(key);
    }

    @Override
    public Boolean hSetAll(String key, Map<String, Object> map, long time) {
        redisTemplate.opsForHash().putAll(key, map);
        return expire(key, time);
    }

    @Override
    public void hSetAll(String key, Map<String, ?> map) {
        redisTemplate.opsForHash().putAll(key, map);
    }

    @Override
    public Long hDel(String key, Object... hashKey) {
        return redisTemplate.opsForHash().delete(key, hashKey);
    }

    @Override
    public Boolean hHasKey(String key, String hashKey) {
        return redisTemplate.opsForHash().hasKey(key, hashKey);
    }

    @Override
    public Long hIncrBy(String key, String hashKey, Long delta) {
        return redisTemplate.opsForHash().increment(key, hashKey, delta);
    }

    @Override
    public Long hDecrBy(String key, String hashKey, Long delta) {
        return redisTemplate.opsForHash().increment(key, hashKey, -delta);
    }


    @Override
    public Long setAdd(String key, long time, Object... values) {
        Long count = redisTemplate.opsForSet().add(key, values);
        expire(key, time);
        return count;
    }

    @Override
    public Long setSize(String key) {
        return redisTemplate.opsForSet().size(key);
    }


    @Override
    public Long listSize(String key) {
        return redisTemplate.opsForList().size(key);
    }


    @Override
    public Long listPush(String key, Object value) {
        return redisTemplate.opsForList().rightPush(key, value);
    }

    @Override
    public Long listPush(String key, Object value, long time) {
        Long index = redisTemplate.opsForList().rightPush(key, value);
        expire(key, time);
        return index;
    }

    @Override
    public Long listPushAll(String key, Object... values) {
        return redisTemplate.opsForList().rightPushAll(key, values);
    }

    @Override
    public Long listPushAll(String key, Long time, Object... values) {
        Long count = redisTemplate.opsForList().rightPushAll(key, values);
        expire(key, time);
        return count;
    }


    @Override
    public Boolean setIfAbsent(String key, Object value, Duration duration) {
        return redisTemplate.opsForValue().setIfAbsent(key, value, duration);
    }

    @Override
    public Long executeScript(RedisScript<Long> script, List<String> keys, Object... args) {
        return redisTemplate.execute(script, keys, args);
    }

    @Override
    public Object executeAtomic(RedisCallback<Object> action) {
        return redisTemplate.execute(action);
    }


    // RedisServiceImpl.java
    @Override
    public Map<String, String> multiHashGet(List<String> members, Function<Object, String> keyBuilder) {
        RedisCallback<Void> action = connection -> {
            for (String member : members) {
                String key = keyBuilder.apply(member);
                byte[] keyBytes = keySerializer.serialize(key);
                if (keyBytes != null) {
                    connection.hashCommands().hGetAll(keyBytes);
                }
            }
            return null;
        };

        List<Object> pipelineResults = executePipelined(action);
        return parseHashResults(pipelineResults);
    }

    private Map<String, String> parseHashResults(List<Object> pipelineResults) {
        Map<String, String> resultMap = new HashMap<>();
        if (pipelineResults.isEmpty()) {
            return resultMap;
        }

        for (Object result : pipelineResults) {
            if (result instanceof Map) {
                addMapEntries(resultMap, result);
            }
        }
        return resultMap;
    }

    @SuppressWarnings("unchecked")
    private void addMapEntries(Map<String, String> resultMap, Object result) {
        Map<String, String> rawMap = (Map<String, String>) result;
        for (Map.Entry<String, String> entry : rawMap.entrySet()) {
            String hashKey = entry.getKey();
            String hashValue = entry.getValue();
            if (hashKey != null && hashValue != null) {
                resultMap.put(hashKey, hashValue);
            }
        }
    }

    @Override
    public Set<String> scanKey(String pattern, int count) {
        Set<String> keys = redisTemplate.keys(pattern);
        return keys != null ? keys : new HashSet<>();
    }

    @Override
    public Map<String, Object> scanHashEntry(String key, int count) {
        // 使用 hGetAll 替代 scan 来避免 Redisson 兼容性问题
        Map<Object, Object> hashEntries = redisTemplate.opsForHash().entries(key);
        Map<String, Object> result = new HashMap<>();

        int addedCount = 0;
        for (Map.Entry<Object, Object> entry : hashEntries.entrySet()) {
            if (addedCount >= count) {
                break;
            }
            if (entry.getKey() != null) {
                result.put(entry.getKey().toString(), entry.getValue());
                addedCount++;
            }
        }

        return result;
    }

    @Override
    public Cursor<String> scanBatch(String pattern, int count) {
        return redisTemplate.scan(ScanOptions.scanOptions().match(pattern).count(count).build());
    }

    @Override
    public List<Object> multiGet(List<String> keys) {
        return Objects.requireNonNull(redisTemplate.opsForValue().multiGet(keys));
    }

    @Override
    public void multiSet(Map<String, Object> dataMap) {
        redisTemplate.opsForValue().multiSet(dataMap);
    }

    @Override
    public List<Object> executePipelined(RedisCallback<Void> action) {
        if (action == null) {
            return Collections.emptyList();
        }
        // 执行管道并获取原始结果
        return redisTemplate.executePipelined(action);
    }

}
