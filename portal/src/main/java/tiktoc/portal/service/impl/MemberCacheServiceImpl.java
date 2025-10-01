package tiktoc.portal.service.impl;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tiktoc.common.constant.CacheKeyPrefix;
import tiktoc.common.service.RedisService;
import tiktoc.mbg.model.UmsMember;
import tiktoc.portal.service.MemberCacheService;

/**
 * UmsMemberCacheService实现类
 *
 * @author huangqiang
 */
@Service
public class MemberCacheServiceImpl implements MemberCacheService {
    private final RedisService redisService;
    @Value("${redis.expire.common}")
    private Long redisExpire;
    @Value("${redis.expire.authCode}")
    private Long redisExpireAuthCode;

    @Autowired
    public MemberCacheServiceImpl(RedisService redisService) {
        this.redisService = redisService;
    }

    @Override
    public void delMember(Long memberId) {
        String key = CacheKeyPrefix.LOGIN_MEMBER_PREFIX + memberId;
        redisService.del(key);
    }

    @Override
    public UmsMember getMember(Long memberId) {
        String key = CacheKeyPrefix.LOGIN_MEMBER_PREFIX + memberId;
        Object result = redisService.get(key);
        if (result instanceof UmsMember member) {
            return member;
        }
        return null;
    }

    @Override
    public void setMember(UmsMember member) {
        String key = CacheKeyPrefix.LOGIN_MEMBER_PREFIX + member.getId();
        redisService.set(key, member, redisExpire);
    }

    @Override
    public void setAuthCode(String telephone, String authCode) {
        String key = CacheKeyPrefix.AUTH_CODE_PREFIX + telephone;
        redisService.set(key, authCode, redisExpireAuthCode);
    }

    @Override
    public String getAuthCode(String telephone) {
        String key = CacheKeyPrefix.AUTH_CODE_PREFIX + telephone;
        Object result = redisService.get(key);
        if (result instanceof String authCode) {
            return authCode;
        }
        return "";
    }

}
