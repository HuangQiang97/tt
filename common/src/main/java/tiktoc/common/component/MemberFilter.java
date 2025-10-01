package tiktoc.common.component;


import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RedissonClient;
import tiktoc.common.dto.common.BloomFilterEvent;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;

/**
 * 用户关注/点赞布隆过滤器
 */
@Slf4j
public class MemberFilter {
    private final Map<Long, RedissonBloomFilterAdapter> filter;
    private final RedissonClient redissonClient;
    private final BiFunction<Long, Long, String> keyBuilder;

    public MemberFilter(RedissonClient redissonClient, BiFunction<Long, Long, String> keyBuilder) {
        filter = new ConcurrentHashMap<>();
        this.redissonClient = redissonClient;
        this.keyBuilder = keyBuilder;
    }

    /**
     * 添加关联关系
     */
    public boolean add(Long fromId, Long toId) {
        RedissonBloomFilterAdapter filterAdapter = filter.get(fromId);
        if (filterAdapter == null) {
            return false;
        }
        String key = keyBuilder.apply(fromId, toId);
        return filterAdapter.add(key);
    }

    /**
     * 是否可能存在关联关系
     */
    public boolean mightContain(Long fromId, Long toId) {
        RedissonBloomFilterAdapter filterAdapter = filter.get(fromId);
        if (filterAdapter == null) {
            return true;
        }
        String key = keyBuilder.apply(fromId, toId);
        return filterAdapter.mightContain(key);
    }

    /**
     * 接受定时更新过滤器时间，更新布隆过滤器
     */
    public void update(BloomFilterEvent event) {
        String newFilterName = event.getFilterName();
        RedissonBloomFilterAdapter newFilter;
        switch (event.getActionType()) {
            // 第一次创建布隆过滤器
            case CREATED:
                newFilter = new RedissonBloomFilterAdapter(redissonClient);
                newFilter.initFilter(newFilterName);
                filter.put(event.getOwner(), newFilter);
                log.info("Create Bloom filter '{}'", newFilterName);
                break;
            // 正在更新过滤器，触发新旧过滤器双写
            case UPDATING:
                newFilter = filter.get(event.getOwner());
                if (newFilter == null) {
                    log.error("Bloom filter for owner {} not found, cannot update", event.getOwner());
                    break;
                }
                newFilter.beginRebuild(newFilterName);
                log.info("Update Bloom filter '{}'", newFilterName);
                break;
            // 新过滤器就绪，替换旧过滤器
            case REPLACE:
                newFilter = filter.get(event.getOwner());
                if (newFilter == null) {
                    log.error("Bloom filter for owner {} not found, cannot replace", event.getOwner());
                    break;
                }
                newFilter.replace();
                log.info("Replace Bloom filter '{}'", newFilterName);
                break;
            default:
                break;
        }
    }
}
