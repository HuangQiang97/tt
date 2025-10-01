package tiktoc.common.dto.message;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.io.Serial;
import java.io.Serializable;
import java.util.Date;

/**
 * 弹幕推送请求
 *
 * @author huangqiang 2025/4/23 下午10:18
 * @version 1.0
 * @since 1.0
 */
@EqualsAndHashCode(callSuper = true)
@Getter
@ToString
@NoArgsConstructor
public class BroadcastVideoRoomReq extends BroadcastLiveRoomReq implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    // 弹幕唯一标识
    private String uuid;
    // 发送人ID
    private Long memberId;
    // 弹幕在视频的发送时间
    private Integer sendAt;
    // 创建时间
    private Date createAt;

    public BroadcastVideoRoomReq(Long memberId, String roomId, int sendAt, String message, String uuid, Date createAt) {
        super(roomId, message);
        this.sendAt = sendAt;
        this.uuid = uuid;
        this.memberId = memberId;
        this.createAt = createAt;
    }
}