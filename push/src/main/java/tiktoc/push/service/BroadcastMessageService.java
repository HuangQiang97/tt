package tiktoc.push.service;

import org.springframework.beans.factory.DisposableBean;
import tiktoc.common.dto.message.BroadcastReq;

/**
 * 广播消息处理器
 *
 * @author huangqiang
 */
public interface BroadcastMessageService extends DisposableBean {
    /**
     * 全体广播
     */
    void broadcast(BroadcastReq payload);
}
