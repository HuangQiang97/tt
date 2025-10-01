package tiktoc.task.worker.begin;

import com.jd.platform.async.wrapper.WorkerWrapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tiktoc.task.config.ProcessConfig;
import tiktoc.task.constant.ProcessParamConstant;
import tiktoc.task.domain.ChunkProcessContext;
import tiktoc.task.worker.BaseWorker;

import java.util.Map;

/**
 * 0.初始化配置
 *
 * @author huangqiang
 */
@Slf4j
@Component
public class InitConfigWorker extends BaseWorker<ChunkProcessContext, ChunkProcessContext> {
    private final ProcessConfig config;

    @Autowired
    public InitConfigWorker(ProcessConfig config) {
        this.config = config;
    }

    @Override
    public ChunkProcessContext action(ChunkProcessContext context, Map<String, WorkerWrapper> allWrappers) {
        log.info("Initializing config for {}-{}-{}", context.getParameter(ProcessParamConstant.VIDEO_ID),
                context.getParameter(ProcessParamConstant.CHUNK_ID), config.toString());
        // Simulate loading config based on chunkId
        log.info("Loaded config: {}", config);
        return context;
    }
}