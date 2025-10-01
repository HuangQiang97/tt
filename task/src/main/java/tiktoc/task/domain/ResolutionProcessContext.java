package tiktoc.task.domain;

import lombok.Data;
import lombok.EqualsAndHashCode;
import tiktoc.task.constant.ProcessParamConstant;

/**
 * 分辨率处理上下文，保存分辨率级参数以及父上下文
 *
 * @author huangqiang
 * @version 1.0
 */

@EqualsAndHashCode(callSuper = true)
@Data
public class ResolutionProcessContext extends ProcessContext {

    public ResolutionProcessContext(ChunkProcessContext chunkProcessContext, String resolution) {
        parentContext = chunkProcessContext;
        parameterMap.put(ProcessParamConstant.RESOLUTION_SIZE, resolution);
        parameterMap.put(ProcessParamConstant.RESOLUTION_ENCODED_VIDEO_PATH, "VOID");
        parameterMap.put(ProcessParamConstant.RESOLUTION_COVER_IMAGE_PATH, "VOID");
        parameterMap.put(ProcessParamConstant.RESOLUTION_WATERMARKED_VIDEO_PATH, "VOID");
        parameterMap.put(ProcessParamConstant.RESOLUTION_ASSEMBLED_VIDEO_PATH, "VOID");
        parameterMap.put(ProcessParamConstant.RESOLUTION_UPLOAD_VIDEO_URL, "VOID");
        parameterMap.put(ProcessParamConstant.RESOLUTION_UPLOAD_COVER_URL, "VOID");
    }
}