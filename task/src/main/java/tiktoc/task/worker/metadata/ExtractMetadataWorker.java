package tiktoc.task.worker.metadata;

import com.jd.platform.async.wrapper.WorkerWrapper;
import io.micrometer.core.annotation.Timed;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tiktoc.common.constant.ResultCode;
import tiktoc.common.exception.ApiException;
import tiktoc.common.service.RedisService;
import tiktoc.task.aop.CountedTask;
import tiktoc.task.cmd.CommandResult;
import tiktoc.task.config.ProcessConfig;
import tiktoc.task.constant.ProcessParamConstant;
import tiktoc.task.domain.ChunkProcessContext;
import tiktoc.task.worker.BaseWorker;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static tiktoc.task.cmd.CommandExecutor.executeCommand;

/**
 * 提取元数据并保存到Redis
 *
 * @author huangqiang
 * @version 1.0
 */
@Slf4j
@Component
public class ExtractMetadataWorker extends BaseWorker<ChunkProcessContext, Boolean> {
    private final ProcessConfig config;
    private final RedisService redisService;

    @Autowired
    public ExtractMetadataWorker(RedisService redisService, ProcessConfig config) {
        this.redisService = redisService;
        this.config = config;
    }

    @Override
    @Timed(value = "task.extract.metadata", description = "Time taken to extract metadata")
    @CountedTask("task.extract.metadata")
    public Boolean action(ChunkProcessContext context, Map<String, WorkerWrapper> allWrappers) {
        String videoId = context.getParameter(ProcessParamConstant.VIDEO_ID);
        String chunkId = context.getParameter(ProcessParamConstant.CHUNK_ID);
        log.info("Extracting metadata for {}-{}", videoId,
                chunkId);

        String videoPath = context.getParameter(ProcessParamConstant.CHUNK_DOWNLOAD_RAW_VIDEO_PATH);
        List<String> command = new ArrayList<>();
        command.add(config.ffprobePath);
        command.add("-v");
        command.add("quiet");
        command.add("-print_format");
        command.add("json");
        command.add("-show_format");
        command.add("-show_streams");
        command.add(videoPath);

        File workspace = new File(config.workspacePath);
        CommandResult result = executeCommand(workspace, command, 60);
        if (!result.sucess()) {
            log.error("Failed to extract metadata for {}-{}: {}", videoId, chunkId, result.error());
            throw new ApiException(ResultCode.EXTRACT_METADATA_FAILED);
        }
        String metaData = result.output();
        String key = config.VIDEO_METADATA_PREFIX + videoId + ":" + chunkId;
        redisService.set(key, metaData);
        log.info("Metadata extracted and saved to Redis for {}-{}", videoId, chunkId);
        return true;
    }
}
