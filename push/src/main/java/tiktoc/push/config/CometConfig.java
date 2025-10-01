package tiktoc.push.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

/**
 * 消息推送队列队列数和每个队列消费者协程数
 *
 * @author huangqiang 2025/4/23 下午10:00
 * @version 1.0
 * @since 1.0
 */
@Configuration
public class CometConfig {
    // 缓存队列数
    @Value("${comet.routine-size}")
    public int chanSize;
    // 每个缓存队列容量
    @Value("${comet.routine-chan}")
    public int chanCap;

}