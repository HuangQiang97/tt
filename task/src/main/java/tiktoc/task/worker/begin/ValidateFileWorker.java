package tiktoc.task.worker.begin;

import com.jd.platform.async.wrapper.WorkerWrapper;
import io.micrometer.core.annotation.Timed;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tiktoc.task.config.ProcessConfig;
import tiktoc.task.constant.ProcessParamConstant;
import tiktoc.task.domain.ChunkProcessContext;
import tiktoc.task.worker.BaseWorker;

import java.util.Map;

/**
 * 2.验证文件完整性
 *
 * @author huangqiang
 */
@Slf4j
@Component
public class ValidateFileWorker extends BaseWorker<ChunkProcessContext, Boolean> {
    private final ProcessConfig config;

    @Autowired
    public ValidateFileWorker(ProcessConfig config) {
        this.config = config;
    }

    @Override
    @Timed(value = "task.validate.file", description = "Time taken to validate file")
    public Boolean action(ChunkProcessContext context, Map<String, WorkerWrapper> allWrappers) {
        String videoId = context.getParameter(ProcessParamConstant.VIDEO_ID);
        String chunkId = context.getParameter(ProcessParamConstant.CHUNK_ID);
        log.info("Validating file {}-{}-{}", videoId, chunkId, config.toString());
        // Simulate validation
        log.info("File validation passed for {}-{}", videoId, chunkId);
        return true;
    }
}