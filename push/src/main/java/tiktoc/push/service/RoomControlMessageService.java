package tiktoc.push.service;

import org.springframework.beans.factory.DisposableBean;
import tiktoc.common.dto.message.RoomCtlReq;

/**
 * 房间控制消息处理器
 *
 * @author huangqiang
 */
public interface RoomControlMessageService extends DisposableBean {
    // 消费room控制信令
    void roomCtl(RoomCtlReq payload);
}
