package tiktoc.leaderboard.config;

import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Configuration;
import tiktoc.common.config.BaseRedisConfig;

/**
 * Redis相关配置
 *
 * @author huangqiang
 */
@EnableCaching
@Configuration
public class RedisConfig extends BaseRedisConfig {

}
