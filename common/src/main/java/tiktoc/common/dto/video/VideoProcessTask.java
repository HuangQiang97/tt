package tiktoc.common.dto.video;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;

/**
 * 视频处理任务
 *
 * @author huangqiang
 * @version 1.0
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class VideoProcessTask implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    // 视频表主键ID
    private String videoId;
    // 水印
    private String watermark;
    // 分片总数
    private Integer chunkNum;
}