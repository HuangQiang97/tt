package tiktoc.task.pipeline;

import lombok.Data;
import tiktoc.task.domain.ProcessContext;

import java.util.List;
import java.util.Map;

/**
 * 抽象流水线
 */
@Data
public abstract class AbstractPipeline {
    /**
     * 传入流水线全部依赖、父上下文，返回当前流水线入口/出口worker
     */
    public abstract List<Map<WorkerEndpointName, Object>> buildPipeline(ProcessContext parent,
                                                                        List<Object> dependencies);
}
