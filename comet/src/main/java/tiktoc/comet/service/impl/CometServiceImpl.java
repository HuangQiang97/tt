package tiktoc.comet.service.impl;

import com.google.common.hash.Hashing;
import lombok.extern.slf4j.Slf4j;
import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tiktoc.comet.bucket.LiveRoomBucket;
import tiktoc.comet.bucket.MemberBucket;
import tiktoc.comet.bucket.VideoRoomBucket;
import tiktoc.comet.config.BucketConfig;
import tiktoc.comet.service.CometService;
import tiktoc.common.api.OnlineCountService;
import tiktoc.common.constant.ResultCode;
import tiktoc.common.exception.ApiException;

import javax.annotation.PreDestroy;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 用于room在线人数定时上报和用户加入离开
 *
 * @author huangqiang 2025/4/29 下午8:07
 * @version 1.0
 * @since 1.0
 */
@Slf4j
@Component
public class CometServiceImpl implements CometService {

    private final VideoRoomBucket[] videoRoomBuckets;

    private final LiveRoomBucket[] liveRoomBuckets;

    private final MemberBucket[] memberBuckets;
    // 一个comet server包含多少个bucket
    private final int bucketCount;
    // 是否正在更新
    private final AtomicBoolean onlineProcRunning;
    // 是否正在关闭
    private final AtomicBoolean shuttingDown;

    // 远程上报接口
    @DubboReference(check = false, timeout = 5000)
    OnlineCountService onlineCountService;
    // 当前comet-server-id
    @Value("${spring.cloud.nacos.discovery.metadata.nacos.instanceId}")
    private String instanceId;

    @Autowired
    public CometServiceImpl(BucketConfig bucketConfig) {
        bucketCount = bucketConfig.bucketSize;
        videoRoomBuckets = new VideoRoomBucket[bucketCount];
        liveRoomBuckets = new LiveRoomBucket[bucketCount];
        memberBuckets = new MemberBucket[bucketCount];
        this.onlineProcRunning = new AtomicBoolean(false);
        this.shuttingDown = new AtomicBoolean(false);

        // 初始化各个bucket
        log.info("Initializing {} buckets for comet service", bucketCount);
        for (int i = 0; i < bucketCount; i++) {
            try {
                videoRoomBuckets[i] = new VideoRoomBucket(bucketConfig);
                liveRoomBuckets[i] = new LiveRoomBucket(bucketConfig);
                memberBuckets[i] = new MemberBucket(); // 修正：移除重复初始化
                log.debug("Initialized bucket {}/{}", i + 1, bucketCount);
            } catch (Exception e) {
                log.error("Failed to initialize bucket {}", i, e);
                throw new RuntimeException("Failed to initialize buckets", e);
            }
        }
        log.info("Successfully initialized all {} buckets", bucketCount);
    }

    /**
     * 根据用户key获取用户对应的bucketIdx
     *
     * @param key 用户key
     * @return 用户对应的bucket
     */
    private int hashBucketIndex(String key) {
        if (key == null || key.trim().isEmpty()) {
            log.warn("Hashing null/empty key, assigning to bucket 0");
            return 0;
        }
        try {
            int hashCode = Hashing.murmur3_32_fixed().hashString(key, StandardCharsets.UTF_8).asInt();
            int index = (hashCode & Integer.MAX_VALUE) % bucketCount;
            log.debug("Key '{}' hashed to bucket {}", key, index);
            return index;
        } catch (Exception e) {
            log.error("Error hashing key '{}', defaulting to bucket 0", key, e);
            return 0;
        }
    }

    @Override
    public VideoRoomBucket[] getVideoRoomBuckets() {
        return videoRoomBuckets;
    }

    @Override
    public LiveRoomBucket[] getLiveRoomBuckets() {
        return liveRoomBuckets;
    }

    @Override
    public MemberBucket[] getMemberBuckets() {
        return memberBuckets;
    }

    /**
     * 根据platformKey获取视频房间bucket
     */
    @Override
    public VideoRoomBucket hashVideoBucket(String platformKey) {
        if (platformKey == null || platformKey.trim().isEmpty()) {
            log.error("Empty platform key provided for video bucket");
            throw new ApiException(ResultCode.EMPTY_PLATFORM_KEY);
        }
        if (shuttingDown.get()) {
            log.warn("Service is shutting down, rejecting video bucket request");
            throw new ApiException(ResultCode.INTERNAL_SERVER_ERROR);
        }
        int index = hashBucketIndex(platformKey);
        return videoRoomBuckets[index];
    }

    /**
     * 根据platformKey获取直播房间bucket
     */
    @Override
    public LiveRoomBucket hashLiveBucket(String key) {
        if (key == null || key.trim().isEmpty()) {
            log.error("Empty key provided for live bucket");
            throw new ApiException(ResultCode.EMPTY_PLATFORM_KEY);
        }
        if (shuttingDown.get()) {
            log.warn("Service is shutting down, rejecting live bucket request");
            throw new ApiException(ResultCode.INTERNAL_SERVER_ERROR);
        }
        int index = hashBucketIndex(key);
        return liveRoomBuckets[index];
    }

    /**
     * 根据platformKey获取用户bucket
     */
    @Override
    public MemberBucket hashMemberBucket(String key) {
        if (key == null || key.trim().isEmpty()) {
            log.error("Empty key provided for member bucket");
            throw new ApiException(ResultCode.EMPTY_PLATFORM_KEY);
        }
        if (shuttingDown.get()) {
            log.warn("Service is shutting down, rejecting member bucket request");
            throw new ApiException(ResultCode.INTERNAL_SERVER_ERROR);
        }
        int index = hashBucketIndex(key);
        return memberBuckets[index];
    }

    /**
     * 启动在线人数统计任务，上报当前comet server上各个room的在线人数，
     * 获得全部comet server上各个room的在线人数
     */
    @Scheduled(initialDelayString = "${online.update.initialDelay}", fixedRateString = "${online.update.fixedRate}", timeUnit = TimeUnit.SECONDS)
    private void roomOnlineUpdateTask() {
        if (shuttingDown.get()) {
            log.info("Service is shutting down, skipping online update task");
            return;
        }

        if (!onlineProcRunning.compareAndSet(false, true)) {
            log.warn("OnlineProc task still running, skipping this execution.");
            return;
        }

        if (onlineCountService == null) {
            log.error("OnlineCountService RPC client is not available.");
            onlineProcRunning.set(false);
            return;
        }

        try {
            long startTime = System.currentTimeMillis();
            log.info("Starting onlineProc task...");

            // 汇总本地server下各个room人数
            Map<String, Integer> localRoomCounts = localCount();
            log.info("Local room counts collected: {} rooms", localRoomCounts.size());

            // 向logic-server上报本地人数，由logic-server汇总全部comet-server后下发到各个comet-server
            Map<String, Integer> globalRoomCounts = onlineCountService.reportOnline(this.instanceId, localRoomCounts);
            log.info("Received global room counts: {}", globalRoomCounts != null ? globalRoomCounts.size() : "null");

            // 更新本地bucket中的全局在线人数信息
            if (globalRoomCounts != null && !globalRoomCounts.isEmpty()) {
                updateAllBucketsWithGlobalCounts(globalRoomCounts);
                log.info("Updated buckets with global room counts.");
            } else {
                log.warn("Received null/empty global room counts from OnlineCountService.");
            }

            long duration = System.currentTimeMillis() - startTime;
            log.info("OnlineProc task completed in {} ms", duration);

        } catch (Exception e) {
            log.error("Error during onlineProc task execution", e);
        } finally {
            onlineProcRunning.set(false);
        }
    }

    /**
     * 更新所有bucket的全局在线人数
     */
    private void updateAllBucketsWithGlobalCounts(Map<String, Integer> globalRoomCounts) {
        try {
            for (VideoRoomBucket bucket : videoRoomBuckets) {
                if (bucket != null) {
                    bucket.updateGlobalRoomOnlineCount(globalRoomCounts);
                }
            }
            for (LiveRoomBucket bucket : liveRoomBuckets) {
                if (bucket != null) {
                    bucket.updateGlobalRoomOnlineCount(globalRoomCounts);
                }
            }
        } catch (Exception e) {
            log.error("Error updating buckets with global counts", e);
        }
    }

    /**
     * 汇总本地计数
     */
    private Map<String, Integer> localCount() {
        Map<String, Integer> localRoomCounts = new ConcurrentHashMap<>();

        // 汇总video room counts
        for (VideoRoomBucket bucket : videoRoomBuckets) {
            if (bucket != null) {
                mergeBucketCount(localRoomCounts, bucket.roomsCount());
            }
        }

        // 汇总live room counts
        for (LiveRoomBucket bucket : liveRoomBuckets) {
            if (bucket != null) {
                mergeBucketCount(localRoomCounts, bucket.roomsCount());
            }
        }

        log.debug("Local count aggregation completed: {} rooms", localRoomCounts.size());
        return localRoomCounts;
    }

    private void mergeBucketCount(Map<String, Integer> localCount, Map<String, Integer> bucketCount) {
        try {
            if (bucketCount != null && !bucketCount.isEmpty()) {
                bucketCount.forEach((roomId, count) -> {
                    if (roomId != null && count != null && count > 0) {
                        localCount.merge(roomId, count, Integer::sum);
                    }
                });
            }
        } catch (Exception e) {
            log.error("Error merging bucket counts: {}", e.getMessage(), e);
        }
    }


    /**
     * 优雅关闭服务
     */
    @PreDestroy
    public void shutdown() {
        if (shuttingDown.compareAndSet(false, true)) {
            log.info("Starting graceful shutdown of CometService...");

            // 等待正在运行的在线统计任务完成
            int maxWaitSeconds = 30;
            int waitedSeconds = 0;
            while (onlineProcRunning.get() && waitedSeconds < maxWaitSeconds) {
                try {
                    Thread.sleep(1000);
                    waitedSeconds++;
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
    }
}