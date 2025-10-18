package tiktoc.task.pipeline;

import com.jd.platform.async.wrapper.WorkerWrapper;
import lombok.EqualsAndHashCode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tiktoc.common.util.VideoProcessUtil;
import tiktoc.task.constant.ProcessParamConstant;
import tiktoc.task.domain.ChunkProcessContext;
import tiktoc.task.domain.ProcessContext;
import tiktoc.task.worker.begin.DownloadVideoWorker;
import tiktoc.task.worker.begin.InitConfigWorker;
import tiktoc.task.worker.begin.ValidateFileWorker;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * 0.准备阶段流水线，完成配置初始化、文件验证和视频下载等工作
 *
 * @author huangqiang 2025/4/18 下午10:09
 * @version 1.0
 * @since 1.0
 */
@Service
@EqualsAndHashCode(callSuper = false)
public class PreparePipeline extends AbstractPipeline {
    private final InitConfigWorker initConfigWorker;
    private final ValidateFileWorker validateFileWorker;
    private final DownloadVideoWorker downloadVideoWorker;

    @Autowired
    public PreparePipeline(InitConfigWorker initConfigWorker, ValidateFileWorker validateFileWorker,
                           DownloadVideoWorker downloadVideoWorker) {
        this.initConfigWorker = initConfigWorker;
        this.validateFileWorker = validateFileWorker;
        this.downloadVideoWorker = downloadVideoWorker;
    }

    @Override
    public List<Map<WorkerEndpointName, Object>> buildPipeline(ProcessContext chunkProcessContext,
                                                               List<Object> dependencies) {
        // 流水线入口和出口
        List<Map<WorkerEndpointName, Object>> wrappers = new ArrayList<>(2);
        wrappers.add(new EnumMap<>(WorkerEndpointName.class));
        wrappers.add(new EnumMap<>(WorkerEndpointName.class));

        String chunkId = chunkProcessContext.getParameter(ProcessParamConstant.CHUNK_ID);
        String videoId = chunkProcessContext.getParameter(ProcessParamConstant.VIDEO_ID);

        // Init Config
        WorkerWrapper<ChunkProcessContext, ChunkProcessContext> configWrapper = new WorkerWrapper.Builder<ChunkProcessContext, ChunkProcessContext>()
                .worker(initConfigWorker)
                .callback(initConfigWorker)
                .id(VideoProcessUtil.builderWorkerId("Init_Process_Config", videoId, chunkId))
                .param((ChunkProcessContext) chunkProcessContext)
                .build();

        // download from minio
        WorkerWrapper<ChunkProcessContext, String> downloadWrapper = new WorkerWrapper.Builder<ChunkProcessContext, String>()
                .worker(downloadVideoWorker)
                .callback(downloadVideoWorker)
                .id(VideoProcessUtil.builderWorkerId("Download_Video_Chunk", videoId, chunkId))
                .param((ChunkProcessContext) chunkProcessContext)
                // 依赖配置初始化
                .depend(configWrapper)
                .build();

        // Validate File
        WorkerWrapper<ChunkProcessContext, Boolean> validateWrapper = new WorkerWrapper.Builder<ChunkProcessContext, Boolean>()
                .worker(validateFileWorker)
                .callback(validateFileWorker)
                .id(VideoProcessUtil.builderWorkerId("Validate_Chunk_Checksum", videoId, chunkId))
                // 依赖下载视频
                .depend(downloadWrapper)
                .param((ChunkProcessContext) chunkProcessContext)
                .build();
        // 入口
        wrappers.get(0).put(WorkerEndpointName.CONFIGURE_PROCESS, configWrapper);
        // 出口
        wrappers.get(1).put(WorkerEndpointName.VALIDATE_FILE_CHECKSUM, validateWrapper);
        return wrappers;
    }
}