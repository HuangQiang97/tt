package tiktoc.task.worker.video;

import com.jd.platform.async.wrapper.WorkerWrapper;
import io.micrometer.core.annotation.Timed;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tiktoc.common.constant.ResultCode;
import tiktoc.common.exception.ApiException;
import tiktoc.common.util.VideoProcessUtil;
import tiktoc.task.aop.CountedTask;
import tiktoc.task.cmd.CommandResult;
import tiktoc.task.config.ProcessConfig;
import tiktoc.task.constant.ProcessParamConstant;
import tiktoc.task.domain.ResolutionProcessContext;
import tiktoc.task.worker.BaseWorker;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static tiktoc.task.cmd.CommandExecutor.executeCommand;

/**
 * 1. 视频编码
 *
 * @author huangqiang
 */
@Component
@Slf4j
public class EncodeVideoWorker extends BaseWorker<ResolutionProcessContext, String> {
    private final ProcessConfig config;
    private final MeterRegistry meterRegistry;

    @Autowired
    public EncodeVideoWorker(ProcessConfig config, MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
        this.config = config;
    }

    @Override
    @Timed(value = "task.encode.video", description = "Time taken to encode video")
    @CountedTask("task.encode.video")
    public String action(ResolutionProcessContext context, Map<String, WorkerWrapper> allWrappers) {
        // 开启分辨率处理计时器
        context.setSample(Timer.start(meterRegistry));

        String videoId = context.getParameter(ProcessParamConstant.VIDEO_ID);
        String chunkId = context.getParameter(ProcessParamConstant.CHUNK_ID);
        String resolution = context.getParameter(ProcessParamConstant.RESOLUTION_SIZE);
        log.info("Encoding video for {}-{}{}", videoId, chunkId, resolution);

        String encodedVideoFilePath = VideoProcessUtil.buildVideoPath(config.scaledVideoPathPrefix, config.videoFormat, videoId, chunkId, resolution);
        String rawVideoFilePath = context.getParameter(ProcessParamConstant.CHUNK_DOWNLOAD_RAW_VIDEO_PATH);

        List<String> command = new ArrayList<>();
        command.add(config.ffmpegPath);
        command.add("-i");
        command.add(rawVideoFilePath);
        command.add("-vf");
        command.add("scale=-1:" + resolution + ":flags=lanczos");
        command.add("-y");
        command.add(encodedVideoFilePath);
        File workspace = new File(config.workspacePath);
        CommandResult result = executeCommand(workspace, command, config.videoAssembleTimeout);
        if (!result.sucess()) {
            log.error("Failed to encode video{}-{}: {}", videoId, chunkId, result.error());
            throw new ApiException(ResultCode.ENCODE_VIDEO_FAILED);
        }
        log.info("Video encoded successfully for {}-{}: {}", videoId, chunkId, encodedVideoFilePath);
        context.setParameter(ProcessParamConstant.RESOLUTION_ENCODED_VIDEO_PATH, encodedVideoFilePath);
        return encodedVideoFilePath;
    }
}
