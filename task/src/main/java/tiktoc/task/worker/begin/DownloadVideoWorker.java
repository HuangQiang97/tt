package tiktoc.task.worker.begin;

import com.jd.platform.async.wrapper.WorkerWrapper;
import io.micrometer.core.annotation.Timed;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tiktoc.common.constant.ResultCode;
import tiktoc.common.exception.ApiException;
import tiktoc.task.aop.CountedTask;
import tiktoc.task.config.ProcessConfig;
import tiktoc.task.constant.ProcessParamConstant;
import tiktoc.task.domain.ChunkProcessContext;
import tiktoc.task.utils.MinioFileUtil;
import tiktoc.task.worker.BaseWorker;

import java.util.Map;

/**
 * 1.下载视频
 *
 * @author huangqiang
 * @version 1.0
 */
@Slf4j
@Component
public class DownloadVideoWorker extends BaseWorker<ChunkProcessContext, String> {
    private final ProcessConfig config;
    private final MinioFileUtil minioFileUtil;
    private final MeterRegistry meterRegistry;

    @Autowired
    public DownloadVideoWorker(MinioFileUtil minioFileUtil, ProcessConfig config, MeterRegistry meterRegistry) {
        this.minioFileUtil = minioFileUtil;
        this.config = config;
        this.meterRegistry = meterRegistry;
    }

    @Override
    @Timed(value = "task.download.raw", description = "Time taken to download raw files")
    @CountedTask("task.download.raw")
    public String action(ChunkProcessContext context, Map<String, WorkerWrapper> allWrappers) {
        // 开启分片处理计时器
        context.setSample(Timer.start(meterRegistry));

        String videoId = context.getParameter(ProcessParamConstant.VIDEO_ID);
        String chunkId = context.getParameter(ProcessParamConstant.CHUNK_ID);
        log.info("Downloading for {}-{}", videoId, chunkId);
        // 保存视频路径
        String rawVideoFilePath = config.downloadPathPrefix + videoId + "_" + chunkId;

        try {
            minioFileUtil.download(rawVideoFilePath, context.getParameter(ProcessParamConstant.CHUNK_OBJECT_NAME));
        } catch (Exception e) {
            log.error("Failed to download video {}-{}", videoId, chunkId, e);
            // 失败概念计数
            meterRegistry.counter(
                    "pipeline_tasks_processed_total",
                    "status", "failed",
                    "reason", e.getMessage()
            ).increment();
            throw new ApiException(ResultCode.MINIO_DOWNLOAD_FAILED);
        }
        log.info("Video downloaded successfully {}-{}", videoId, chunkId);
        meterRegistry.counter(
                "pipeline_tasks_processed_total",
                "status", "success",
                "reason", "none"
        ).increment();
        context.setParameter(ProcessParamConstant.CHUNK_DOWNLOAD_RAW_VIDEO_PATH, rawVideoFilePath);
        return context.getParameter(ProcessParamConstant.CHUNK_DOWNLOAD_RAW_VIDEO_PATH);
    }
}
