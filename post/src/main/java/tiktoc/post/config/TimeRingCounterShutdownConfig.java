package tiktoc.post.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Configuration;
import tiktoc.common.component.TimeRingCounter;

import javax.annotation.PreDestroy;

/**
 * TimeRingCounter资源释放配置
 * 确保应用关闭时正确释放线程池资源
 */
@Slf4j
@Configuration
public class TimeRingCounterShutdownConfig {

    private final TimeRingCounter viewTimeCounter;
    private final TimeRingCounter likeTimeCounter;
    private final TimeRingCounter commentTimeCounter;
    private final TimeRingCounter forwardTimeCounter;

    @Autowired
    public TimeRingCounterShutdownConfig(
            @Qualifier("viewTimeCounter") TimeRingCounter viewTimeCounter,
            @Qualifier("likeTimeCounter") TimeRingCounter likeTimeCounter,
            @Qualifier("commentTimeCounter") TimeRingCounter commentTimeCounter,
            @Qualifier("forwardTimeCounter") TimeRingCounter forwardTimeCounter) {
        this.viewTimeCounter = viewTimeCounter;
        this.likeTimeCounter = likeTimeCounter;
        this.commentTimeCounter = commentTimeCounter;
        this.forwardTimeCounter = forwardTimeCounter;
    }

    @PreDestroy
    public void shutdown() {
        log.info("Shutting down TimeRingCounters...");
        try {
            viewTimeCounter.close();
            likeTimeCounter.close();
            commentTimeCounter.close();
            forwardTimeCounter.close();
            log.info("All TimeRingCounters shutdown completed");
        } catch (Exception e) {
            log.error("Error during TimeRingCounters shutdown", e);
        }
    }
}
