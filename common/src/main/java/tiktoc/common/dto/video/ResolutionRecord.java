package tiktoc.common.dto.video;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;

/**
 * 分片某个视频分辨率处理结果
 *
 * @author huangqiang
 * @version 1.0
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class ResolutionRecord implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    // 视频封面上传地址
    private String coverUrl;
    // 视频上传地址
    private String videoUrl;
}