package tiktoc.common.dto.member;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;

/**
 * 心跳包数据传输对象
 *
 * @author huangqiang 2025/5/7 上午11:01
 * @version 1.0
 * @since 1.0
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class HeartBeatDto implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;
    // 所在comet
    private String cometId;
    // 用户
    private String memberId;
    // 平台标识key
    private String platformKey;
}