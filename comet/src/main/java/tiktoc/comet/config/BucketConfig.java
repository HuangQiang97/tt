package tiktoc.comet.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

/**
 * bucket config
 *
 * @author huangqiang 2025/4/28 下午8:22
 * @version 1.0
 * @since 1.0
 */
@Configuration
public class BucketConfig {
    // 一个comet server包含多少个bucket
    @Value("${bucket.size}")
    public int bucketSize;
    // bucket内推送消息的线程数
    @Value("${bucket.routine-amount}")
    public int routineSize;
    // 消息缓冲队列容量
    @Value("${bucket.routine-size}")
    public int msgChanCap;
    // 定时清理周期
    @Value("${bucket.cleanup-interval}")
    public long cleanupIntervalMs;
    // 每轮清理最多尝试删除的channel数量
    @Value("${bucket.cleanup-scan-limit}")
    public int cleanupScanLimit;
}