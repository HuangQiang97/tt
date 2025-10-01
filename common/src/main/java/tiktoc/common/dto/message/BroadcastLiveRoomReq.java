package tiktoc.common.dto.message;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.io.Serial;
import java.io.Serializable;

/**
 * 直播room消息
 *
 * @author huangqiang 2025/4/30 下午4:15
 * @version 1.0
 * @since 1.0
 */

@Getter
@ToString
@EqualsAndHashCode(callSuper = false)
@NoArgsConstructor
public class BroadcastLiveRoomReq implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    // 目标room
    private String room;
    // 载荷
    private String msg;


    public BroadcastLiveRoomReq(String roomId, String message) {
        this.msg = message;
        this.room = roomId;
    }
}