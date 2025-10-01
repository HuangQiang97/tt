package tiktoc.task.worker.audio;

import com.jd.platform.async.wrapper.WorkerWrapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tiktoc.common.constant.ResultCode;
import tiktoc.common.exception.ApiException;
import tiktoc.common.util.VideoProcessUtil;
import tiktoc.task.config.ProcessConfig;
import tiktoc.task.constant.ProcessParamConstant;
import tiktoc.task.domain.ChunkProcessContext;
import tiktoc.task.utils.MinioFileUtil;
import tiktoc.task.worker.BaseWorker;

import java.util.Map;

/**
 * 2,上传字幕文件
 *
 * @author huangqiang
 */
@Slf4j
@Component
public class UploadSubtitlesWorker extends BaseWorker<ChunkProcessContext, String> { // Output: uploaded subtitle
    private static final String SUBTITLE_FILE_EXTENSION = "srt";
    private static final String SUBTITLE_CONTENT_TYPE = "text/plain";
    private final ProcessConfig config;
    private final MinioFileUtil minioFileUtil;

    @Autowired
    public UploadSubtitlesWorker(MinioFileUtil minioFileUtil, ProcessConfig config) {
        this.minioFileUtil = minioFileUtil;
        this.config = config;
    }

    @Override
    public String action(ChunkProcessContext context, Map<String, WorkerWrapper> allWrappers) {
        String videoId = context.getParameter(ProcessParamConstant.VIDEO_ID);
        String chunkId = context.getParameter(ProcessParamConstant.CHUNK_ID);
        String subtitleFilePath = context.getParameter(ProcessParamConstant.CHUNK_GENERATED_SUBTITLE_PATH);
        log.info("Uploading subtitle file {}-{}", videoId, chunkId);
        String uploadObjectName = VideoProcessUtil.buildVideoPath(config.uploadSubtitlePrefix, SUBTITLE_FILE_EXTENSION, videoId, chunkId);
        try {
            context.setParameter(ProcessParamConstant.CHUNK_UPLOAD_SUBTITLE_URL,
                    minioFileUtil.upload(subtitleFilePath, uploadObjectName, SUBTITLE_CONTENT_TYPE));
        } catch (Exception e) {
            log.error("filed to upload subtitle {}-{}", videoId, chunkId, e);
            throw new ApiException(ResultCode.MINIO_UPLOAD_FAILED);
        }
        log.info("Subtitle file uploaded successfully {}-{}", videoId, chunkId);
        return context.getParameter(ProcessParamConstant.CHUNK_UPLOAD_SUBTITLE_URL);
    }
}