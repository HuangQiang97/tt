package tiktoc.message.service.impl;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tiktoc.common.constant.CacheKeyPrefix;
import tiktoc.common.service.RedisService;
import tiktoc.message.service.MemberDiscoveryCacheService;

import java.util.List;
import java.util.Map;

/**
 * 用户发现服务缓存
 *
 * @author huangqiang 2025/5/6 上午10:42
 * @version 1.0
 * @since 1.0
 */
@Service
public class MemberDiscoveryCacheServiceImpl implements MemberDiscoveryCacheService {
    private final RedisService redisService;

    @Autowired
    public MemberDiscoveryCacheServiceImpl(RedisService redisService) {
        this.redisService = redisService;
    }

    @Override
    public void cacheMemberCometConn(String cometId, String platformKey, String memberId) {
        String key = CacheKeyPrefix.MEMBER_COMET_CONN_PREFIX + memberId;
        redisService.hSet(key, platformKey, cometId);
    }

    /**
     * 根据 memberIds 列表，批量从 Redis 获取 用户所在comet-serverId
     */
    @Override
    public Map<String, String> getKeysByMemberIds(List<String> memberIds) {

        return redisService.multiHashGet(memberIds, (memberId) -> CacheKeyPrefix.MEMBER_COMET_CONN_PREFIX + memberId);
    }

}