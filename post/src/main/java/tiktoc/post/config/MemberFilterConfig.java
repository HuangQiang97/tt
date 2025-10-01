package tiktoc.post.config;

import org.redisson.api.RedissonClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tiktoc.common.component.MemberFilter;
import tiktoc.common.util.PostLikeUtil;

/**
 * 初始化点赞布隆过滤器
 */
@Configuration
public class MemberFilterConfig {
    @Bean
    public MemberFilter memberLikeFilter(RedissonClient redissonClient) {
        return new MemberFilter(redissonClient, PostLikeUtil::buildLikeKey);
    }
}
