package tiktoc.common.dto.video;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/**
 * 块处理结果
 *
 * @author huangqiang
 * @version 1.0
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ChunkProcessResult implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    // 分片主键
    private String chunkId;
    // 上传的字幕地址
    private String subtitleUrl;
    // 各个分辨率处理结果
    private Map<String, ResolutionRecord> resolutionRecords = new HashMap<>();
}
