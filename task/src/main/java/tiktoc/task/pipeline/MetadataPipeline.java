package tiktoc.task.pipeline;

import com.jd.platform.async.wrapper.WorkerWrapper;
import lombok.EqualsAndHashCode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tiktoc.common.util.VideoProcessUtil;
import tiktoc.task.constant.ProcessParamConstant;
import tiktoc.task.domain.ChunkProcessContext;
import tiktoc.task.domain.ProcessContext;
import tiktoc.task.worker.metadata.ExtractMetadataWorker;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * @author huangqiang 2025/4/18 下午10:10
 * @version 1.0
 * @since 1.0
 */
@Service
@EqualsAndHashCode(callSuper = false)
public class MetadataPipeline extends AbstractPipeline {
    private final ExtractMetadataWorker extractMetadataWorker;

    @Autowired
    public MetadataPipeline(ExtractMetadataWorker extractMetadataWorker) {
        this.extractMetadataWorker = extractMetadataWorker;
    }

    @Override
    public List<Map<WorkerEndpointName, Object>> buildPipeline(ProcessContext parentContext,
                                                               List<Object> dependencies) {
        // 流水线入口和出口
        List<Map<WorkerEndpointName, Object>> wrappers = new ArrayList<>(2);
        wrappers.add(new EnumMap<>(WorkerEndpointName.class));
        wrappers.add(new EnumMap<>(WorkerEndpointName.class));

        String chunkId = parentContext.getParameter(ProcessParamConstant.CHUNK_ID);
        String videoId = parentContext.getParameter(ProcessParamConstant.VIDEO_ID);

        // Extract Metadata
        WorkerWrapper<ChunkProcessContext, Boolean> extractMetadataWrapper = new WorkerWrapper.Builder<ChunkProcessContext, Boolean>()
                .worker(extractMetadataWorker)
                .callback(extractMetadataWorker)
                .id(VideoProcessUtil.builderWorkerId("Extract_Metadata", videoId, chunkId))
                // 依赖于ParentPipeline的输出
                .depend((WorkerWrapper<?, ?>) dependencies.getFirst())
                .param((ChunkProcessContext) parentContext).build();
        // 入口
        wrappers.get(0).put(WorkerEndpointName.EXTRACT_METADATA, extractMetadataWrapper);
        // 出口
        wrappers.get(1).put(WorkerEndpointName.EXTRACT_METADATA, extractMetadataWrapper);
        return wrappers;
    }
}