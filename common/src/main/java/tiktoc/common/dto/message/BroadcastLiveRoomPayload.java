package tiktoc.common.dto.message;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.io.Serial;
import java.io.Serializable;

/**
 * 推送room消息的载荷
 *
 * @author huangqiang 2025/4/30 下午4:13
 * @version 1.0
 * @since 1.0
 */

@Getter
@ToString
@EqualsAndHashCode
@NoArgsConstructor
public class BroadcastLiveRoomPayload implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    // 载荷
    private String msg;

    public BroadcastLiveRoomPayload(BroadcastLiveRoomReq req) {
        this.msg = req.getMsg();
    }
}