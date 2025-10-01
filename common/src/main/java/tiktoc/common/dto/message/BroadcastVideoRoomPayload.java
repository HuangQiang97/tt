package tiktoc.common.dto.message;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.io.Serial;
import java.io.Serializable;

/**
 * 批量推送的弹幕载荷
 *
 * @author huangqiang 2025/4/27 下午5:44
 * @version 1.0
 * @since 1.0
 */

@EqualsAndHashCode(callSuper = true)
@Getter
@ToString
@NoArgsConstructor
public class BroadcastVideoRoomPayload extends BroadcastLiveRoomPayload implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    // 弹幕在视频的发送时间
    private Integer sendAt;
    // 弹幕id
    private String uuid;


    public BroadcastVideoRoomPayload(BroadcastVideoRoomReq req) {
        super(req);
        this.sendAt = req.getSendAt();
        this.uuid = req.getUuid();
    }
}