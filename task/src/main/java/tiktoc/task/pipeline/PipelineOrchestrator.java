package tiktoc.task.pipeline;

import com.jd.platform.async.callback.IGroupCallback;
import com.jd.platform.async.executor.Async;
import com.jd.platform.async.wrapper.WorkerWrapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tiktoc.common.constant.VideoProcessStage;
import tiktoc.common.dto.video.ChunkProcessTask;
import tiktoc.common.dto.video.ChunkStatusUpdate;
import tiktoc.task.dao.VideoChunkUpdateStatusProvider;
import tiktoc.task.domain.ChunkProcessContext;
import tiktoc.task.domain.VideoProcessContext;
import tiktoc.task.utils.ChunkStatusManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 组装全部流水线，构建DAG图
 *
 * @author huangqiang 2025/4/19 下午5:02
 * @version 1.0
 * @since 1.0
 */
@Slf4j
@Component
public class PipelineOrchestrator {
    private final PreparePipeline preparePipeline;
    private final MetadataPipeline metadataPipeline;
    private final AudioPipeline audioPipeline;
    private final VideoPipeline videoPipeline;
    private final UpdateStatusPipeline updateStatusPipeline;
    private final VideoChunkUpdateStatusProvider videoChunkUpdateStatusProvider;
    private final ChunkStatusManager chunkStatusManager;

    @Value("${context.timeout.process-millisecond}")
    private long PROCESS_TIMEOUT = 10L * 60 * 1000;

    @Autowired
    public PipelineOrchestrator(PreparePipeline preparePipeline,
                                MetadataPipeline metadataPipeline,
                                AudioPipeline audioPipeline,
                                VideoPipeline videoPipeline,
                                UpdateStatusPipeline updateStatusPipeline,
                                VideoChunkUpdateStatusProvider videoChunkUpdateStatusProvider,
                                ChunkStatusManager chunkStatusManager) {
        this.preparePipeline = preparePipeline;
        this.metadataPipeline = metadataPipeline;
        this.audioPipeline = audioPipeline;
        this.videoPipeline = videoPipeline;
        this.updateStatusPipeline = updateStatusPipeline;
        this.videoChunkUpdateStatusProvider = videoChunkUpdateStatusProvider;
        this.chunkStatusManager = chunkStatusManager;
    }

    /**
     * 构建分片处理的DAG图
     */
    private WorkerWrapper<?, ?> buildDAG(ChunkProcessTask task) {
        long startTime = System.currentTimeMillis();
        // 构建视频处理上下文
        VideoProcessContext videoProcessContext = new VideoProcessContext(task.getVideoId(),
                task.getWatermark(),
                task.getChunkNum());
        // 分片处理上下文
        ChunkProcessContext chunkProcessContext = new ChunkProcessContext(videoProcessContext,
                task.getChunkId(),
                task.getChunkObjectName());
        videoProcessContext.registerChildContext(task.getChunkId(), chunkProcessContext);

        // 初始化任务流水线
        List<Map<WorkerEndpointName, Object>> preparePipelineWorker = this.preparePipeline
                .buildPipeline(chunkProcessContext, null);
        // 初始化任务流水线出口，作为后续视频、音频、元数据处理流水线的依赖
        List<Object> preparePipelineExit = List.of(preparePipelineWorker.get(1).get(WorkerEndpointName.VALIDATE_FILE_CHECKSUM));

        // 提取元数据流水线
        List<Map<WorkerEndpointName, Object>> metadataPipelineWorker = this.metadataPipeline
                .buildPipeline(chunkProcessContext, preparePipelineExit);

        // 音频处理流水线
        List<Map<WorkerEndpointName, Object>> audioPipelineWorker = this.audioPipeline.buildPipeline(chunkProcessContext,
                preparePipelineExit);


        // 视频处理流水线依赖初始化任务流水线以及音频处理流水线的音频编码任务
        List<Object> videoPipelineDependencies = new ArrayList<>();
        videoPipelineDependencies.add(preparePipelineExit.getFirst());
        videoPipelineDependencies.add(audioPipelineWorker.get(1).get(WorkerEndpointName.ENCODE_AUDIO));

        List<Map<WorkerEndpointName, Object>> videoPipelineWorker = this.videoPipeline.buildPipeline(chunkProcessContext,
                videoPipelineDependencies);

        // 更新状态流水线依赖元数据处理流水线、音频处理流水线的字幕上传任务以及视频处理流水线下全部分辨率视频上传任务
        List<Object> updateStatusPipelineDependencies = new ArrayList<>();
        updateStatusPipelineDependencies.addAll(videoPipelineWorker.get(1).values().stream().toList());
        updateStatusPipelineDependencies.add(metadataPipelineWorker.get(1).get(WorkerEndpointName.EXTRACT_METADATA));
        updateStatusPipelineDependencies.add(audioPipelineWorker.get(1).get(WorkerEndpointName.UPLOAD_SUBTITLE));
        List<Map<WorkerEndpointName, Object>> updateStatusPipelineWorker = updateStatusPipeline.buildPipeline(chunkProcessContext, updateStatusPipelineDependencies);

        log.info("Build DAG for {}-{}, cost time={}", task.getVideoId(), task.getChunkId(), System.currentTimeMillis() - startTime);
        // DAG入口
        return (WorkerWrapper<?, ?>) preparePipelineWorker.getFirst().get(WorkerEndpointName.CONFIGURE_PROCESS);

    }

    public void startPipeline(ChunkProcessTask task) {
        WorkerWrapper<?, ?> enterWorker = buildDAG(task);
        long startTime = System.currentTimeMillis();
        // 开始流水线执行
        Async.beginWorkAsync(PROCESS_TIMEOUT, new IGroupCallback() {
            @Override
            public void success(List<WorkerWrapper> workerWrappers) {
                long endTime = System.currentTimeMillis();
                log.info("Process success for {}-{}, cost time {}s", task.getVideoId(),
                        task.getChunkId(), (endTime - startTime) / 1000);
            }

            @Override
            public void failure(List<WorkerWrapper> workerWrappers, Exception e) {
                log.error("Process failed for {}-{}, err={}", task.getVideoId(), task.getChunkId(),
                        e.toString());
            }
        }, enterWorker);

        String chunkId = task.getChunkId();

        // 标记分片正在处理，跟新数据库及缓存
        chunkStatusManager.updateStatus(task.getVideoId(), chunkId,
                VideoProcessStage.CHUNK_PROCESSING);
        videoChunkUpdateStatusProvider
                .send(new ChunkStatusUpdate(chunkId,
                        VideoProcessStage.CHUNK_PROCESSING));
    }
}