package tiktoc.common.api;

import java.util.Map;

/**
 * comet本地在线人数上报
 *
 * @author huangqiang 2025/4/29 下午8:36
 * @version 1.0
 * @since 1.0
 */
public interface OnlineCountService {
    /**
     * 上报当前 comet 实例的本地在线数量，并返回聚合后的全局
     */
    Map<String, Integer> reportOnline(String server, Map<String, Integer> localCount);
}