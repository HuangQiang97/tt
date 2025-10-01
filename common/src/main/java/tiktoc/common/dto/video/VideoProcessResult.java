package tiktoc.common.dto.video;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import tiktoc.common.constant.VideoProcessStage;

import java.io.Serial;
import java.io.Serializable;

/**
 * 视频处理结果
 *
 * @author huangqiang
 * @version 1.0
 */

@Data
@NoArgsConstructor
@AllArgsConstructor
public class VideoProcessResult implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    // 视频Id
    private String videoId;
    // 处理状态
    private VideoProcessStage status;
}