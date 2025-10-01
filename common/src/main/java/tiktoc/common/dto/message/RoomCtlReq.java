package tiktoc.common.dto.message;

import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import tiktoc.common.constant.RoomCtlType;
import tiktoc.common.constant.RoomType;

import java.io.Serial;

/**
 * 连接控制指令
 *
 * @author huangqiang 2025/5/1 下午10:27
 * @version 1.0
 * @since 1.0
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class RoomCtlReq implements java.io.Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    // video/live/member
    @NotEmpty
    private RoomType type;
    // enter/exit
    @NotEmpty
    private RoomCtlType ops;
    // 连接所在comet
    private String serverId;
    // 连接对应成员ID
    private String memberId;
    // 连接对应key
    private String platformKey;
    // 连接所在房间ID
    private String room;
    // 幂等键，用于控制信令重试，保证控制信令不丢不重
    private String idempotentKey;
}