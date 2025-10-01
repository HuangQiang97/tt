package tiktoc.common.dto.video;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import tiktoc.common.constant.VideoProcessStage;

import java.io.Serial;
import java.io.Serializable;

/**
 * 更新分片处理结果
 *
 * @author huangqiang
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ChunkStatusUpdate implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    // 分片表主键Id
    private String chunkId;
    // 分片处理状态
    private VideoProcessStage status;

}