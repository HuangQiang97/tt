package tiktoc.task.domain;

import lombok.Data;
import lombok.EqualsAndHashCode;
import tiktoc.task.constant.ProcessParamConstant;

/**
 * 视频层级处理上下文，保存视频级参数以及分片上下文
 *
 * @author huangqiang
 * @version 1.0
 */
@EqualsAndHashCode(callSuper = true)
@Data
public class VideoProcessContext extends ProcessContext {
    public VideoProcessContext(String videoId, String watermarkText, Integer chunkNo) {
        this.parentContext = null;
        parameterMap.put(ProcessParamConstant.VIDEO_ID, videoId);
        parameterMap.put(ProcessParamConstant.VIDEO_WATERMARK_TEXT, watermarkText);
        parameterMap.put(ProcessParamConstant.VIDEO_CHUNK_NUM, String.valueOf(chunkNo));
    }
}