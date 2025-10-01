package tiktoc.common.dto.message;

import lombok.*;

import java.io.Serial;
import java.io.Serializable;

/**
 * 全员广播请求
 *
 * @author huangqiang 2025/4/30 下午4:37
 * @version 1.0
 * @since 1.0
 */
@Getter
@ToString
@EqualsAndHashCode
@NoArgsConstructor
@AllArgsConstructor
public class BroadcastReq implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    // 消息
    private String msg;
    // 幂等键，广播消息会两个消费者组同时消费，用户可能收到两次相同的消息，需要幂等键去重
    private String idempotentKey;
}