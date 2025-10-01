package tiktoc.common.dto.follow;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.util.Date;

/**
 * 用户关注事件
 *
 * @author huangqiang 2025/5/18 下午3:19
 * @version 1.0
 * @since 1.0
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class FollowEvent implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;


    // 发起人
    private Long fromId;
    // 目标用户
    private Long toId;
    // 关注行为FOLLOW/UNFOLLOW
    private ActionType actionType;
    // 操作幂等键
    String idempotencyKey;
    // 操纵时间
    private Date timestamp;

    public enum ActionType {FOLLOW, UNFOLLOW}

    // 关注状态类型
    public enum StateType {
        // 单向
        FOLLOW((short) 0),
        // 双向好友
        FRIEND((short) 1);
        @Getter
        final short type;

        StateType(short type) {
            this.type = type;
        }

    }

}
