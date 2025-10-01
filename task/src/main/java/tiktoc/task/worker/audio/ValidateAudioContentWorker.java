package tiktoc.task.worker.audio;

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
 * 0. 音频内容验证
 *
 * @author huangqiang
 */
@Slf4j
@Component
public class ValidateAudioContentWorker extends BaseWorker<ChunkProcessContext, Boolean> {
    private final ProcessConfig config;

    @Autowired
    public ValidateAudioContentWorker(ProcessConfig config) {
        this.config = config;
    }

    @Override
    @Timed(value = "task.validate.audio", description = "Time taken to validate audio content")
    public Boolean action(ChunkProcessContext context, Map<String, WorkerWrapper> allWrappers) {
        String videoId = context.getParameter(ProcessParamConstant.VIDEO_ID);
        String chunkId = context.getParameter(ProcessParamConstant.CHUNK_ID);
        log.info("Validating audio content for {}-{}-{}", videoId, chunkId, config.toString());
        // Simulate audio validation
        log.info("Audio content validation passed for {}-{}", videoId, chunkId);
        return true;
    }
}