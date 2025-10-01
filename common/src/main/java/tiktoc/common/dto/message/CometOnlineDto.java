package tiktoc.common.dto.message;


import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.util.Map;

/**
 * comet在线人数统计
 *
 * @author huangqiang 2025/5/4 下午9:17
 * @version 1.0
 * @since 1.0
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class CometOnlineDto implements java.io.Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    private String server;
    // 本地任务统计
    private Map<String, Integer> roomCount;
    // 更新时间
    private Long updated;
}
