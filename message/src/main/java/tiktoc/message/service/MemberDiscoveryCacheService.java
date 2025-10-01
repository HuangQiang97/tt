package tiktoc.message.service;

import java.util.List;
import java.util.Map;

/**
 * 用户发现服务缓存
 *
 * @author huangqiang 2025/5/6 上午10:42
 * @version 1.0
 * @since 1.0
 */
public interface MemberDiscoveryCacheService {
    /**
     * 保存用户所在comet-serverId
     */
    void cacheMemberCometConn(String cometId, String platformKey, String memberId);

    /**
     * 根据 memberIds 列表，批量从 Redis 获取 用户所在comet-serverId
     */
    Map<String, String> getKeysByMemberIds(List<String> memberIds);
}
