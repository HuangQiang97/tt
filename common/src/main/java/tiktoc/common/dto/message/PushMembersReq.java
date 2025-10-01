package tiktoc.common.dto.message;

import lombok.*;
import tiktoc.common.constant.PushMessageType;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 私信
 *
 * @author huangqiang 2025/4/30 下午4:36
 * @version 1.0
 * @since 1.0
 */
@Getter
@ToString
@EqualsAndHashCode(callSuper = false)
@NoArgsConstructor
public class PushMembersReq implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    // 目标comet
    private String serverId;
    // 收件人平台标识key
    private List<String> subKeys;
    // 载荷
    private String msg;
    // 消息类型：默认普通私信消息， 伪直播room消息， 伪视频房间消息
    @Setter
    private PushMessageType type = PushMessageType.PUSH_MSG_PRIVATE;
    // 伪直播间或视频房间的房间号，在type为伪直播room消息， 伪视频房间消息时使用
    @Setter
    private String room = null;
    // 弹幕展示时间，只在伪视频房间消息时使用
    @Setter
    private Integer messageAt = 0;

    public PushMembersReq(String serverId, List<String> subKeys, String msg) {
        this.msg = msg;
        this.serverId = serverId;
        this.subKeys = subKeys;
    }
}