package tiktoc.common.dto.video;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;

/**
 * 分片处理任务
 *
 * @author huangqiang
 * @version 1.0
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ChunkProcessTask implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    // 视频表主键ID
    private String videoId;
    // 视频分片表主键ID
    private String chunkId;
    // 分片文件对象名
    private String chunkObjectName;
    // 水印
    private String watermark;
    // 分片总数
    private Integer chunkNum;
}