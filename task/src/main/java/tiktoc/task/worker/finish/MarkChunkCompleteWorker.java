package tiktoc.task.worker.finish;

import com.jd.platform.async.wrapper.WorkerWrapper;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tiktoc.common.constant.ResultCode;
import tiktoc.common.constant.VideoProcessStage;
import tiktoc.common.dto.video.ChunkProcessResult;
import tiktoc.common.dto.video.ResolutionRecord;
import tiktoc.common.dto.video.VideoProcessResult;
import tiktoc.common.exception.ApiException;
import tiktoc.task.constant.ProcessParamConstant;
import tiktoc.task.dao.VideoChunkProcessResultProvider;
import tiktoc.task.dao.VideoProcessResultProvider;
import tiktoc.task.domain.ChunkProcessContext;
import tiktoc.task.domain.ProcessContext;
import tiktoc.task.domain.ResolutionProcessContext;
import tiktoc.task.utils.ChunkStatusManager;
import tiktoc.task.worker.BaseWorker;

import java.util.Map;


/**
 * 2. 标记分片处理完成
 *
 * @author huangqiang
 */
@Slf4j
@Component
public class MarkChunkCompleteWorker extends BaseWorker<ChunkProcessContext, Boolean> {

    private final ChunkStatusManager chunkStatusManager;
    private final VideoChunkProcessResultProvider videoChunkProcessResultProvider;
    private final VideoProcessResultProvider videoProcessResultProvider;
    private final MeterRegistry meterRegistry;

    @Autowired
    public MarkChunkCompleteWorker(ChunkStatusManager chunkStatusManager,
                                   VideoChunkProcessResultProvider videoChunkProcessResultProvider,
                                   VideoProcessResultProvider videoProcessResultProvider,
                                   MeterRegistry meterRegistry) {
        this.chunkStatusManager = chunkStatusManager;
        this.videoChunkProcessResultProvider = videoChunkProcessResultProvider;
        this.videoProcessResultProvider = videoProcessResultProvider;
        this.meterRegistry = meterRegistry;
    }

    @Override
    public Boolean action(ChunkProcessContext context, Map<String, WorkerWrapper> allWrappers) {
        // 分片处理耗时
        Timer.Sample sample = context.getSample();
        sample.stop(meterRegistry.timer("pipeline_process_chunk_task_e2e_duration_seconds"));

        String videoId = context.getParameter(ProcessParamConstant.VIDEO_ID);
        String chunkId = context.getParameter(ProcessParamConstant.CHUNK_ID);
        log.info("Marking segment {}-{}", videoId, chunkId);

        try {
            // 跟新Redis中分片状态
            chunkStatusManager.updateStatus(videoId, chunkId, VideoProcessStage.CHUNK_COMPLETED);

            // 发送分片处理结果
            ChunkProcessResult result = new ChunkProcessResult();
            result.setChunkId(chunkId);
            result.setSubtitleUrl(context.getParameter(ProcessParamConstant.CHUNK_UPLOAD_SUBTITLE_URL));

            for (Map.Entry<String, ProcessContext> resolutionEntry : context.getChildContextMap().entrySet()) {
                String resolution = resolutionEntry.getKey();
                ResolutionProcessContext value = (ResolutionProcessContext) resolutionEntry.getValue();
                result.getResolutionRecords().put(resolution, new ResolutionRecord(
                        value.getParameter(ProcessParamConstant.RESOLUTION_UPLOAD_COVER_URL),
                        value.getParameter(ProcessParamConstant.RESOLUTION_UPLOAD_VIDEO_URL)));
            }
            videoChunkProcessResultProvider.send(result);
            log.info("Segment {}-{} marked as complete and result sent", videoId, chunkId);

            // 检查是否所有分片都已完成
            if (chunkStatusManager.checkAllChunk(videoId)) {
                VideoProcessResult videoProcessResult = new VideoProcessResult(videoId, VideoProcessStage.VIDEO_COMPLETED);
                videoProcessResultProvider.send(videoProcessResult);
                log.info("All segments were done for {}", videoId);
            }
        } catch (Exception e) {
            log.error("Failed to mark segment {}-{} as complete: {}", videoId, chunkId, e.getMessage());
            throw new ApiException(ResultCode.MARK_CHUNK_FINISH_FAILED);
        }
        log.info("Segment {}-{} marked as complete", videoId, chunkId);
        return true;
    }
}
