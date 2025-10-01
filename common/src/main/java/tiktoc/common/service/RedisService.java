package tiktoc.common.service;

import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.data.redis.serializer.RedisSerializer;
import tiktoc.common.dto.post.ZSetMember;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * redis操作Service
 *
 * @author huangqiang
 */
public interface RedisService {
    // 普通kv操作

    /**
     * 保存属性
     */
    void set(String key, Object value, long time);

    /**
     * 保存属性
     */
    void set(String key, Object value);

    /**
     * 获取属性
     */
    Object get(String key);

    /**
     * 删除属性
     */
    Boolean del(String key);

    /**
     * 批量删除属性
     */
    Long del(List<String> keys);

    /**
     * 设置过期时间
     */
    Boolean expire(String key, long time);

    /**
     * 获取过期时间
     */
    Long getExpire(String key);

    /**
     * 判断是否有该属性
     */
    Boolean hasKey(String key);

    /**
     * 按delta递增
     */
    Long incrBy(String key, long delta);

    /**
     * 按delta递减
     */
    Long decrBy(String key, long delta);

    /**
     * 批量获取属性
     *
     * @param keys 属性列表
     */
    List<Object> multiGet(List<String> keys);

    /**
     * 批量设置属性
     */
    void multiSet(Map<String, Object> dataMap);

    /**
     * 批量获取满足key模式的key
     *
     * @param pattern
     * @param count
     * @return
     */
    Set<String> scanKey(String pattern, int count);

    /**
     * 批量获取满足key模式的k-v
     *
     * @param key
     * @param count
     * @return
     */
    Map<String, Object> scanHashEntry(String key, int count);

    /**
     * 批量获取满足key模式的key
     *
     * @param pattern
     * @param count
     * @return
     */
    Cursor<String> scanBatch(String pattern, int count);
    // zset操作

    /**
     * 获取zset中指定score之间的元素，降序排列返回
     */
    List<ZSetMember> zSetRangeByScoreDesc(String key, double min, double max, int limit);

    /**
     * zset添加
     */
    void zSetAdd(String key, Object value, long score);

    /**
     * zset添加
     */
    void zSetAddBatch(String key, Map<String, Double> values);

    /**
     * zset中成员个数
     */
    Long zSetCard(String key);

    /**
     * zset删除指定区间成员
     */
    void zSetRemoveRange(String key, long start, long end);

    /**
     * zset删除成员
     */
    void zSetRemove(String key, Object value);

    /**
     * 是否在zset
     */
    boolean inZSet(String key, Object value);

    /**
     * zset全部成员
     */
    Set<Object> zSetMembers(String key);

    /**
     * zset区间成员个数
     */
    Long zSetCount(String key, double min, double max);

    /**
     * zset 成员分数
     */
    Double zSetScore(String key, Object value);

    /**
     * zset 成员排名
     */
    Long zSetReverseRank(String key, Object value);

    /**
     * zset 获得区间成员
     */
    List<ZSetMember> zSetReverseRangeWithScores(String key, long start, long end);

    /**
     * zset 获得指定score之间的成员
     */
    List<ZSetMember> zsetRangeByScoreWithScores(String key, double min, double max, long offset, long count);

    /**
     * zset 获得区间成员
     */
    List<ZSetMember> zSetRangeWithScores(String key, long start, long end);

    /**
     * zset 获得指定score之间的成员，降序排列返回
     */
    List<ZSetMember> zSetReverseRangeByScoreWithScores(String key, double min, double max, long offset, long count);

    // set操作

    /**
     * set删除
     */
    void setRemove(String key, Object... value);

    /**
     * set添加
     */
    void setAdd(String key, Object... value);

    /**
     * 获得set全部成员
     */
    Set<Object> setMembers(String key);

    /**
     * 是否在set中
     */
    boolean inSet(String key, Object value);

    /**
     * 向Set结构中添加属性
     */
    Long setAdd(String key, long time, Object... values);

    /**
     * 获取Set结构的长度
     */
    Long setSize(String key);

    // hash操作

    /**
     * 获取Hash结构中的属性
     */
    Object hGet(String key, String hashKey);

    /**
     * 向Hash结构中放入一个属性
     */
    Boolean hSet(String key, String hashKey, Object value, long time);

    /**
     * 向Hash结构中放入一个属性
     */
    void hSet(String key, String hashKey, Object value);

    /**
     * 直接获取整个Hash结构
     */
    Map<Object, Object> hGetAll(String key);

    /**
     * 直接设置整个Hash结构
     */
    Boolean hSetAll(String key, Map<String, Object> map, long time);

    /**
     * 直接设置整个Hash结构
     */
    void hSetAll(String key, Map<String, ?> map);

    /**
     * 删除Hash结构中的属性
     */
    Long hDel(String key, Object... hashKey);

    /**
     * 判断Hash结构中是否有该属性
     */
    Boolean hHasKey(String key, String hashKey);

    /**
     * Hash结构中属性递增
     */
    Long hIncrBy(String key, String hashKey, Long delta);

    /**
     * Hash结构中属性递减
     */
    Long hDecrBy(String key, String hashKey, Long delta);

    /**
     * 批量获取hash的值
     */
    Map<String, String> multiHashGet(List<String> members, Function<Object, String> keyBuilder);


    // List操作

    /**
     * 获取List结构的长度
     */
    Long listSize(String key);


    /**
     * 向List结构中添加属性
     */
    Long listPush(String key, Object value);

    /**
     * 向List结构中添加属性
     */
    Long listPush(String key, Object value, long time);

    /**
     * 向List结构中批量添加属性
     */
    Long listPushAll(String key, Object... values);

    /**
     * 向List结构中批量添加属性
     */
    Long listPushAll(String key, Long time, Object... values);

    // 原子操作

    /**
     * cas插入
     */
    Boolean setIfAbsent(String key, Object value, Duration duration);

    /**
     * 执行脚本
     *
     * @param script 脚本
     * @param keys   脚本中的key列表
     * @param arg    脚本中的参数
     */
    Long executeScript(RedisScript<Long> script, List<String> keys, Object... arg);

    /**
     * 执行回调。适用于需要在一个原子性的连接中执行有状态、有逻辑依赖、或需要复杂处理的命令。
     * 用于执行串行命令：必须等待上一个命令的结果，才能发起下一个命令。
     *
     * @param action 回调
     * @return 回调结果
     */
    Object executeAtomic(RedisCallback<Object> action);

    /**
     * 执行回调。将所有要执行的命令打包排队，然后一次性发送给 Redis 服务器，最后一次性接收所有结果，显著降低网络延迟。
     * 适用于执行一堆互相独立、没有依赖关系的命令。
     *
     * @param action 回调
     * @return 回调结果
     */
    List<Object> executePipelined(RedisCallback<Void> action);

    // 其它

    /**
     * 获取key的序列化方式
     */
    RedisSerializer<String> getKeySerializer();

    /**
     * 获取hash key的序列化方式
     */
    RedisSerializer<String> getHashKeySerializer();

    /**
     * 获取hash value的序列化方式
     */
    RedisSerializer<Object> getHashValueSerializer();

    /**
     * 获取value的序列化方式
     */
    RedisSerializer<Object> getValueSerializer();
}