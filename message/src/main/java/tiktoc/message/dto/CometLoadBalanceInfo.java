package tiktoc.message.dto;

/**
 * 用户长连接服务器负载均衡信息
 *
 * @param zone   大区
 * @param region 省市
 * @param isp    服务商
 * @author huangqiang 2025/4/24 下午7:55
 * @version 1.0
 * @since 1.0
 */

public record CometLoadBalanceInfo(String zone, String region, String isp) {
}