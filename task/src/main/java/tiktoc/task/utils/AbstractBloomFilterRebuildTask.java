package tiktoc.task.utils;

import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RBloomFilter;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import tiktoc.common.component.RedissonBloomFilterAdapter;
import tiktoc.common.dto.common.BloomFilterEvent;
import tiktoc.common.service.RedisService;
import tiktoc.task.dao.FilterEventUpdateProvider;

import javax.annotation.PostConstruct;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;

/**
 * 布隆过滤器重建任务的抽象模板类
 */
@Slf4j
public abstract class AbstractBloomFilterRebuildTask<T> {

    protected final RedissonClient redissonClient;
    protected final RedisService redisService;
    protected final FilterEventUpdateProvider filterEventProvider;
    private final Map<Long, RedissonBloomFilterAdapter> filter;

    @Value("${tasks.rebuild-bloom-filter.batch-size}")
    private int BATCH_SIZE = 1000;


    protected AbstractBloomFilterRebuildTask(RedissonClient redissonClient, RedisService redisService, FilterEventUpdateProvider filterEventProvider) {
        this.redissonClient = redissonClient;
        this.redisService = redisService;
        this.filterEventProvider = filterEventProvider;
        filter = new ConcurrentHashMap<>();
    }


    /**
     * Spring容器初始化后，执行首次布隆过滤器的创建和加载。
     */
    @PostConstruct
    public void initialize() {
        log.info("[{}] Starting initial Bloom Filter creation...", getFilterType());
        initFilter();
    }

    /**
     * 每日定时执行重建任务。
     */
    @Scheduled(cron = "${tasks.rebuild-bloom-filter.cron}")
    public void scheduledRebuild() {
        log.info("[{}] Starting scheduled Bloom Filter rebuild task...", getFilterType());
        rebuildFilter();
    }

    private void initFilter() {
        // 定义处理完成后发送 CREATED 事件
        BiConsumer<Long, String> onCompleteAction = (fromId, filterName) ->
                sendChangeEvent(fromId, filterName, BloomFilterEvent.ActionType.CREATED);

        processFilterUpdate((id, name) -> {
        }, onCompleteAction);
        log.info("[{}] Successfully initialized and activated new Bloom Filter", getFilterType());

    }

    /**
     * 重建布隆过滤器的核心逻辑
     */
    private void rebuildFilter() {

        // 定义新过滤器创建时发送 UPDATING 事件，订阅者开启新请求双写到新老过滤器
        BiConsumer<Long, String> onCreationAction = (fromId, filterName) ->
                sendChangeEvent(fromId, filterName, BloomFilterEvent.ActionType.UPDATING);

        // 定义处理完成后发送 REPLACE 事件，订阅者使用新过滤器替换老过滤器
        BiConsumer<Long, String> onCompleteAction = (fromId, filterName) ->
                sendChangeEvent(fromId, filterName, BloomFilterEvent.ActionType.REPLACE);

        processFilterUpdate(onCreationAction, onCompleteAction);

        log.info("[{}] Successfully rebuilt and activated new Bloom Filter", getFilterType());
    }

    /**
     * 处理过滤器的更新逻辑，按批次加载数据，填充到布隆过滤器中
     */
    private void processFilterUpdate(BiConsumer<Long, String> onNewFilterCreated, BiConsumer<Long, String> onProcessingComplete) {
        Map<Long, String> filterNames = new HashMap<>();
        int batchCount = 1;

        while (true) {
            // 分页查询
            List<T> data = loadData(BATCH_SIZE, batchCount);

            for (T record : data) {
                long fromId = getFromId(record);
                String toId = String.valueOf(getToId(record));

                RedissonBloomFilterAdapter filterAdapter = filter.computeIfAbsent(fromId, key -> {
                    // 如果用户的过滤器不存在，则创建
                    String newFilterName = generateNewFilterName(key);
                    createNewBloomFilter(newFilterName);

                    RedissonBloomFilterAdapter adapter = new RedissonBloomFilterAdapter(redissonClient);
                    adapter.initFilter(newFilterName);
                    filterNames.put(key, newFilterName);

                    onNewFilterCreated.accept(key, newFilterName);

                    return adapter;
                });
                // 加入过滤器
                filterAdapter.add(toId);
            }
            // 读取结束
            if (data.size() < BATCH_SIZE) {
                log.info("[{}] No more data found. Stopping batch processing.", getFilterType());
                break;
            }
            batchCount++;
        }

        log.info("[{}] Finished writing data to new Bloom Filter.", getFilterType());

        for (Map.Entry<Long, String> nameEntry : filterNames.entrySet()) {
            onProcessingComplete.accept(nameEntry.getKey(), nameEntry.getValue());
        }
    }

    /**
     * 加载用于构建过滤器的数据。
     */
    protected abstract List<T> loadData(int batchSize, int batchCount);

    /**
     * 获得用户关注/post点赞的发起方，如发起关注或点赞的用户ID
     */
    protected abstract long getFromId(T record);

    /**
     * 获得用户关注/post点赞的接受方，如被关注或被点赞的postId
     */
    protected abstract long getToId(T record);


    /**
     * 获取当前过滤器的类型（用于日志和事件）
     */
    protected abstract BloomFilterEvent.FilterType getFilterType();

    /**
     * 获取期望插入的元素数量
     */
    protected abstract long getExpectedInsertions();

    /**
     * 获取期望的误判率
     */
    protected abstract double getFalseProbability();


    private RBloomFilter<String> createNewBloomFilter(String filterName) {
        RBloomFilter<String> newFilter = redissonClient.getBloomFilter(filterName);
        // tryInit 是原子操作，仅在过滤器不存在时才会进行初始化
        boolean initialized = newFilter.tryInit(getExpectedInsertions(), getFalseProbability());
        if (initialized) {
            log.info("[{}] New Bloom filter '{}' initialized successfully.", getFilterType(), filterName);
        } else {
            log.warn("[{}] Bloom filter '{}' already existed. Using existing instance.", getFilterType(), filterName);
        }
        return newFilter;
    }

    /**
     * 生成新的过滤器名称，格式为：类型:时间戳:UUID
     */
    private String generateNewFilterName(long id) {
        // 格式: 类型:时间戳:UUID
        return getFilterType().name() + ":" + id + ":" + Instant.now().toEpochMilli();
    }

    /**
     * 发送过滤器状态变更事件，触发下游相关动作
     */
    private void sendChangeEvent(long owner, String filterName, BloomFilterEvent.ActionType actionType) {
        BloomFilterEvent event = new BloomFilterEvent(getFilterType(), owner, filterName, actionType, Instant.now());
        filterEventProvider.send(event);
        log.info("[{}] Sent MQ event for action: {}", getFilterType(), actionType);
    }
}
