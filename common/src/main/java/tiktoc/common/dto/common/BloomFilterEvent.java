package tiktoc.common.dto.common;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;

/**
 * 布隆过滤器重建事件
 *
 * @author huangqiang 2025/5/19 下午1:34
 * @version 1.0
 * @since 1.0
 */

@Data
@AllArgsConstructor
@NoArgsConstructor
public class BloomFilterEvent implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    // 布隆过滤器类型 FOLLOW/LIKE
    private FilterType filterType;
    // 过滤器所有者ID，每个用户对应一个FOLLOW/LIKE过滤器
    private Long owner;
    // 过滤器名称
    private String filterName;
    // 过滤器事件类型 CREATED/UPDATING/REPLACE
    private ActionType actionType;
    // 事件发生事件
    private Instant timestamp;

    public enum ActionType {CREATED, UPDATING, REPLACE}

    public enum FilterType {FOLLOW, LIKE}

}