package tiktoc.common.dto.message;

import lombok.*;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 批量推送直播消息
 *
 * @author huangqiang 2025/4/27 下午5:21
 * @version 1.0
 * @since 1.0
 */
@Getter
@ToString
@EqualsAndHashCode
@NoArgsConstructor
@AllArgsConstructor
public class BatchBroadcastLiveRoomReq implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    // 目标room
    private String roomId;
    // 消息
    private List<BroadcastLiveRoomPayload> payloadList;
}