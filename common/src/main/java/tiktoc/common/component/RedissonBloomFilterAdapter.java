package tiktoc.common.component;


import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RBloomFilter;
import org.redisson.api.RedissonClient;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * RedissonBloom适配器
 *
 * @author huangqiang 2025/5/18 下午4:45
 * @version 1.0
 * @since 1.0
 */

@Slf4j
public class RedissonBloomFilterAdapter {
    private final RedissonClient redissonClient;
    // 是否正在重建布隆过滤器
    private final AtomicBoolean rebuilding = new AtomicBoolean(false);
    private RBloomFilter<String> bloomFilter;
    // 新布隆过滤器，用于重建
    private RBloomFilter<String> nextBloomFilter;

    public RedissonBloomFilterAdapter(RedissonClient redissonClient) {
        this.redissonClient = redissonClient;
        rebuilding.set(false);
    }

    /**
     * 初始化布隆过滤器
     */
    public void initFilter(String name) {
        bloomFilter = createFilter(name);
        log.info("Initialized Bloom filter with name: {}", name);
    }

    /**
     * 构建新过滤器，开始双写
     */
    public void beginRebuild(String name) {
        nextBloomFilter = createFilter(name);
        rebuilding.set(true);
        log.info("Started rebuilding Bloom filter from '{}' to '{}'", bloomFilter.getName(), nextBloomFilter.getName());
    }

    /**
     * 替换当前布隆过滤器为新构建的过滤器
     */
    public synchronized void replace() {
        RBloomFilter<String> oldBloomFilter = this.bloomFilter;
        this.bloomFilter = nextBloomFilter;
        oldBloomFilter.delete();
        rebuilding.set(false);
        log.info("Replaced Bloom filter '{}' with '{}'", oldBloomFilter.getName(), this.bloomFilter.getName());
    }


    public boolean add(String value) {
        boolean result = bloomFilter.add(value);
        // 如果正在重建，开启双写
        if (rebuilding.get()) {
            nextBloomFilter.add(value);
        }
        return result;
    }

    public boolean mightContain(String value) {
        return bloomFilter.contains(value);
    }

    /**
     * 从redis获得布隆过滤器，过滤器的创建由更新任务完成，此处直接获取使用
     */
    private RBloomFilter<String> createFilter(String filterName) {
        RBloomFilter<String> newBloomFilter = redissonClient.getBloomFilter(filterName);
        if (newBloomFilter == null || !newBloomFilter.isExists()) {
            log.error("Bloom filter '{}' does not exist.", filterName);
            return null;
        }
        log.info("Getting Bloom filter with name: {}", filterName);
        return newBloomFilter;
    }

}