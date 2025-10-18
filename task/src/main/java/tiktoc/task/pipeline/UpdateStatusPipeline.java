package tiktoc.task.pipeline;

import com.jd.platform.async.wrapper.WorkerWrapper;
import lombok.EqualsAndHashCode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tiktoc.common.util.VideoProcessUtil;
import tiktoc.task.constant.ProcessParamConstant;
import tiktoc.task.domain.ChunkProcessContext;
import tiktoc.task.domain.ProcessContext;
import tiktoc.task.worker.finish.MarkChunkCompleteWorker;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * 2.标记完成流水线，完成标记分片处理完成的工作
 *
 * @author huangqiang 2025/4/18 下午10:11
 * @version 1.0
 * @since 1.0
 */
@Service
@EqualsAndHashCode(callSuper = false)
public class UpdateStatusPipeline extends AbstractPipeline {
    private final MarkChunkCompleteWorker markChunkCompleteWorker;

    @Autowired
    public UpdateStatusPipeline(MarkChunkCompleteWorker markChunkCompleteWorker) {
        this.markChunkCompleteWorker = markChunkCompleteWorker;
    }

    @Override
    public List<Map<WorkerEndpointName, Object>> buildPipeline(ProcessContext parent,
                                                               List<Object> dependencies) {
        String videoId = parent.getParameter(ProcessParamConstant.VIDEO_ID);
        String chunkId = parent.getParameter(ProcessParamConstant.CHUNK_ID);
        // 流水线入口和出口
        List<Map<WorkerEndpointName, Object>> wrappers = new ArrayList<>(2);
        wrappers.add(new EnumMap<>(WorkerEndpointName.class));
        wrappers.add(new EnumMap<>(WorkerEndpointName.class));

        WorkerWrapper<ChunkProcessContext, Boolean> markChunkCompleteWrapper = new WorkerWrapper.Builder<ChunkProcessContext, Boolean>()
                .worker(markChunkCompleteWorker)
                .callback(markChunkCompleteWorker)
                .param((ChunkProcessContext) parent)
                .id(VideoProcessUtil.builderWorkerId("Mark_Chunk_Complete", videoId, chunkId))
                // 依赖于全部分辨率的视频和封面上传、视频元数据提取，以及字幕上传
                .depend(dependencies.toArray(new WorkerWrapper[0]))
                .build();
        // 入口
        wrappers.get(0).put(WorkerEndpointName.MARK_CHUNK_COMPLETE, markChunkCompleteWrapper);
        // 出口
        wrappers.get(1).put(WorkerEndpointName.MARK_CHUNK_COMPLETE, markChunkCompleteWrapper);
        return wrappers;
    }
}