package tiktoc.task.worker.video;

import com.jd.platform.async.wrapper.WorkerWrapper;
import io.micrometer.core.annotation.Timed;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tiktoc.common.constant.ResultCode;
import tiktoc.common.exception.ApiException;
import tiktoc.common.util.VideoProcessUtil;
import tiktoc.task.config.ProcessConfig;
import tiktoc.task.constant.ProcessParamConstant;
import tiktoc.task.domain.ResolutionProcessContext;
import tiktoc.task.utils.MinioFileUtil;
import tiktoc.task.worker.BaseWorker;

import java.util.Map;

/**
 * 4. 上传封面
 *
 * @author huangqiang
 * @version 1.0
 */
@Slf4j
@Component
public class UploadCoverWorker extends BaseWorker<ResolutionProcessContext, String> { // Output: uploaded video URL/path
    private static final String COVER_IMAGE_FORMAT = "jpg";
    private static final String COVER_IMAGE_CONTENT_TYPE = "image/jpeg";
    private final ProcessConfig config;
    private final MinioFileUtil minioFileUtil;

    @Autowired
    public UploadCoverWorker(MinioFileUtil minioFileUtil, ProcessConfig config) {
        this.minioFileUtil = minioFileUtil;
        this.config = config;
    }

    @Override
    @Timed(value = "task.upload.cover", description = "Time taken to upload cover")
    public String action(ResolutionProcessContext context, Map<String, WorkerWrapper> allWrappers) {
        String videoId = context.getParameter(ProcessParamConstant.VIDEO_ID);
        String chunkId = context.getParameter(ProcessParamConstant.CHUNK_ID);
        String resolution = context.getParameter(ProcessParamConstant.RESOLUTION_SIZE);
        String coverImageFilePath = context.getParameter(ProcessParamConstant.RESOLUTION_COVER_IMAGE_PATH);
        log.info("Uploading cover  for {}-{}-{}", videoId, chunkId, resolution);

        String uploadObjectName = VideoProcessUtil.buildVideoPath(config.uploadCoverPrefix, COVER_IMAGE_FORMAT, videoId, chunkId, resolution);
        try {
            String uploadCoverUrl =
                    minioFileUtil.upload(config.workspacePath + coverImageFilePath, uploadObjectName, COVER_IMAGE_CONTENT_TYPE);
            context.setParameter(ProcessParamConstant.RESOLUTION_UPLOAD_COVER_URL, uploadCoverUrl);
        } catch (Exception e) {
            log.error("filed to upload cover {}-{}-{}: {}", videoId, chunkId, resolution, e.getMessage());
            throw new ApiException(ResultCode.MINIO_UPLOAD_FAILED);
        }
        return context.getParameter(ProcessParamConstant.RESOLUTION_UPLOAD_COVER_URL);
    }
}
