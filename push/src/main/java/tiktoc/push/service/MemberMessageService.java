package tiktoc.push.service;

import org.springframework.beans.factory.DisposableBean;
import tiktoc.common.dto.message.PushMembersReq;

/**
 * 成员消息处理器
 *
 * @author huangqiang
 */
public interface MemberMessageService extends DisposableBean {
    /**
     * 推送到成员
     */
    void pushMembers(PushMembersReq payload);
}
