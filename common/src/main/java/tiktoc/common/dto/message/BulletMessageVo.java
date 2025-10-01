package tiktoc.common.dto.message;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;

/**
 * 弹幕展示对象
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class BulletMessageVo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    // 弹幕id
    private String id;
    // 内容
    private String content;
    // 展示时间
    private Integer messageAt;
}
