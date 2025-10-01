package tiktoc.message.service;

import tiktoc.message.dto.CometInstance;
import tiktoc.message.dto.CometLoadBalanceInfo;

/**
 * 用户地理位置网络就近路由服务
 *
 * @author huangqiang 2025/4/23 下午2:35
 * @version 1.0
 * @since 1.0
 */
public interface CometDiscoveryService {
    /**
     * 按照地理位置和网络过滤可选服务器
     */
    CometInstance loadBalance(String serviceName, CometLoadBalanceInfo clientInfo);
}
