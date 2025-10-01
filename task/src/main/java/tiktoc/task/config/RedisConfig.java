package tiktoc.task.config;

import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Configuration;
import tiktoc.common.config.BaseRedisConfig;

/**
 * Redis配置类
 *
 * @author huangqiang
 * @version 1.0
 */
@EnableCaching
@Configuration
public class RedisConfig extends BaseRedisConfig {

}
