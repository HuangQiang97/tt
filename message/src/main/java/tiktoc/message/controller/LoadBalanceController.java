package tiktoc.message.controller;

import com.alibaba.csp.sentinel.annotation.SentinelResource;
import com.alibaba.csp.sentinel.slots.block.BlockException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import tiktoc.common.constant.AuthCacheKey;
import tiktoc.common.constant.ResultCode;
import tiktoc.common.dto.member.MemberDto;
import tiktoc.common.exception.ApiException;
import tiktoc.message.dto.CometInstance;
import tiktoc.message.dto.CometLoadBalanceInfo;
import tiktoc.message.service.CometDiscoveryService;
import tiktoc.message.service.MemberDiscoveryCacheService;
import tiktoc.message.util.StpMemberUtil;

/**
 * 用户长连接服务器选择
 *
 * @author huangqiang 2025/4/23 下午3:43
 * @version 1.0
 * @since 1.0
 */
@Slf4j
@RestController
public class LoadBalanceController {
    private final CometDiscoveryService discoveryService;
    private final MemberDiscoveryCacheService cacheService;
    @Value("${comet.comet-service}")
    private String COMET_SERVICE_NAME;

    @Autowired
    public LoadBalanceController(CometDiscoveryService discoveryService, MemberDiscoveryCacheService cacheService) {
        this.discoveryService = discoveryService;
        this.cacheService = cacheService;
    }

    /**
     * 用户长连接服务器负载均衡选择接口
     */
    @GetMapping("/comet")
    @SentinelResource(value = "cometLoadBalanceApi", blockHandler = "handleCometLoadBalanceBlock")
    public CometInstance comet(@RequestBody CometLoadBalanceInfo info) {
        Object memberObject = StpMemberUtil.getSession().get(AuthCacheKey.STP_MEMBER_INFO);
        if (!(memberObject instanceof MemberDto memberDto)) {
            throw new ApiException(ResultCode.UNAUTHORIZED);
        }
        // 地理位置网络就近路由
        CometInstance cometInstance = discoveryService.loadBalance(COMET_SERVICE_NAME, info);
        // 用户所在comet信息加入缓存，用于点对点消息推送
        cacheService.cacheMemberCometConn(cometInstance.getServerId(), memberDto.getPlatformKey(), String.valueOf(memberDto.getMemberId()));
        return cometInstance;
    }

    /**
     * cometLoadBalanceApi 的 Sentinel block handler
     */
    public CometInstance handleCometLoadBalanceBlock(CometLoadBalanceInfo info, BlockException ex) {
        log.warn("API /comet blocked by Sentinel for {}: {}", info, ex.getClass().getSimpleName(), ex);
        return null;
    }
}