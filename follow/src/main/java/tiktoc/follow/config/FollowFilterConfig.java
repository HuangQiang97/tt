package tiktoc.follow.config;

import org.redisson.api.RedissonClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tiktoc.common.component.MemberFilter;
import tiktoc.common.util.FollowUtil;

/**
 * 初始化关注布隆过滤器
 */
@Configuration
public class FollowFilterConfig {
    @Bean
    public MemberFilter memberFollowFilter(RedissonClient redissonClient) {
        return new MemberFilter(redissonClient, FollowUtil::buildFollowKey);
    }
}
