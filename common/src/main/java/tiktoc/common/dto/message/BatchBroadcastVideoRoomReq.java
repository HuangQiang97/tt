package tiktoc.common.dto.message;

import lombok.*;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 批量推送视频弹幕请求
 *
 * @author huangqiang 2025/5/2 下午8:29
 * @version 1.0
 * @since 1.0
 */
@Getter
@ToString
@EqualsAndHashCode
@NoArgsConstructor
@AllArgsConstructor
public class BatchBroadcastVideoRoomReq implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    // 目标room
    private String roomId;
    // 消息
    private List<BroadcastVideoRoomPayload> payloadList;

}