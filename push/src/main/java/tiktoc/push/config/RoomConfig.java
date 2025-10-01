package tiktoc.push.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

/**
 * room消息推送配置
 *
 * @author huangqiang 2025/4/24 下午9:44
 * @version 1.0
 * @since 1.0
 */
@Configuration
public class RoomConfig {
    // 批量推送消息数
    @Value("${room.batch}")
    public int roomBatch;
    // 批量推送最大时间间隔
    @Value("${room.signal}")
    public int roomSignal;
    // room最大空闲时间
    @Value("${room.idle}")
    public int roomIdle;
    // 超时线程等待时间
    @Value("${room.wait-time}")
    public int waitTime;
}