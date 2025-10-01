package tiktoc.task.worker.finish;

import com.jd.platform.async.wrapper.WorkerWrapper;
import io.micrometer.core.annotation.Timed;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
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
 * 1. 上传视频
 *
 * @author huangqiang
 */
@Component
@Slf4j
public class UploadVideoWorker extends BaseWorker<ResolutionProcessContext, String> { // Output: uploaded video URL/path
    private static final String VIDEO_CONTENT_TYPE = "video/";
    private final ProcessConfig config;
    private final MinioFileUtil minioFileUtil;
    private final MeterRegistry meterRegistry;

    @Autowired
    public UploadVideoWorker(MinioFileUtil minioFileUtil, ProcessConfig config, MeterRegistry meterRegistry) {
        this.minioFileUtil = minioFileUtil;
        this.config = config;
        this.meterRegistry = meterRegistry;
    }

    @Override
    @Timed(value = "task.upload.video", description = "Time taken to upload video")
    public String action(ResolutionProcessContext context, Map<String, WorkerWrapper> allWrappers) {

        String assembledVideoPath = context.getParameter(ProcessParamConstant.RESOLUTION_ASSEMBLED_VIDEO_PATH);
        String videoId = context.getParameter(ProcessParamConstant.VIDEO_ID);
        String chunkId = context.getParameter(ProcessParamConstant.CHUNK_ID);
        String resolution = context.getParameter(ProcessParamConstant.RESOLUTION_SIZE);
        log.info("Uploading assembled video  for {}-{}-{}", videoId, chunkId, resolution);
        String uploadedPath = VideoProcessUtil.buildVideoPath(config.uploadVideoPrefix, config.videoFormat, videoId, chunkId, resolution);
        try {
            String uploadVideoUrl = minioFileUtil.upload(config.workspacePath + assembledVideoPath, uploadedPath,
                    VIDEO_CONTENT_TYPE + config.videoFormat);
            context.setParameter(ProcessParamConstant.RESOLUTION_UPLOAD_VIDEO_URL, uploadVideoUrl);
        } catch (Exception e) {
            log.error("filed to upload video {}-{}-{}: {}", videoId, chunkId, resolution, e.getMessage());
            throw new ApiException(ResultCode.MINIO_UPLOAD_FAILED);
        }
        // 分辨率处理耗时
        Timer.Sample sample = context.getSample();
        sample.stop(meterRegistry.timer("pipeline_process_resolution_" + resolution + "_task_e2e_duration_seconds"));

        return context.getParameter(ProcessParamConstant.RESOLUTION_UPLOAD_VIDEO_URL);
    }
}
