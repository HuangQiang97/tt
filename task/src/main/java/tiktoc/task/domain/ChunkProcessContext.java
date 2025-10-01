package tiktoc.task.domain;

import lombok.Data;
import lombok.EqualsAndHashCode;
import tiktoc.task.constant.ProcessParamConstant;

/**
 * 分片处理上下文，保存分片级参数、父上下文，以及分辨率处理上下文
 *
 * @author huangqiang
 * @version 1.0
 */
@EqualsAndHashCode(callSuper = true)
@Data
public class ChunkProcessContext extends ProcessContext {

    public ChunkProcessContext(ProcessContext parentContext, String chunkId,
                               String objectName) {
        this.parentContext = parentContext;
        parameterMap.put(ProcessParamConstant.CHUNK_ID, chunkId);
        parameterMap.put(ProcessParamConstant.CHUNK_OBJECT_NAME, objectName);
        parameterMap.put(ProcessParamConstant.CHUNK_DOWNLOAD_RAW_VIDEO_PATH, "VOID");
        parameterMap.put(ProcessParamConstant.CHUNK_ENCODED_AUDIO_PATH, "VOID");
        parameterMap.put(ProcessParamConstant.CHUNK_GENERATED_SUBTITLE_PATH, "VOID");
        parameterMap.put(ProcessParamConstant.CHUNK_UPLOAD_SUBTITLE_URL, "VOID");
    }
}