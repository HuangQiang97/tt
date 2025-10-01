package tiktoc.task.worker.finish;

import com.jd.platform.async.wrapper.WorkerWrapper;
import io.micrometer.core.annotation.Timed;
import lombok.extern.slf4j.Slf4j;
import org.jetbrains.annotations.NotNull;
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
 * 0. 组装视频和音频以及封面
 *
 * @author huangqiang
 */
@Component
@Slf4j
public class AssembleVideoWorker extends BaseWorker<ResolutionProcessContext, String> { // Output: assembled video path
    private final ProcessConfig config;

    @Autowired
    public AssembleVideoWorker(ProcessConfig config) {
        this.config = config;
    }

    @Override
    @Timed(value = "task.assemble.video", description = "Time taken to assemble video")
    @CountedTask("task.assemble.video")
    public String action(ResolutionProcessContext context, Map<String, WorkerWrapper> allWrappers) {

        String watermarkedVideoFilePath = context.getParameter(ProcessParamConstant.RESOLUTION_WATERMARKED_VIDEO_PATH);
        String encodedAudioFilePath = context.getParameter(ProcessParamConstant.CHUNK_ENCODED_AUDIO_PATH);
        String videoId = context.getParameter(ProcessParamConstant.VIDEO_ID);
        String chunkId = context.getParameter(ProcessParamConstant.CHUNK_ID);
        String resolution = context.getParameter(ProcessParamConstant.RESOLUTION_SIZE);

        log.info("Assembling video for {}-{}-{}", videoId, chunkId, resolution);

        String assembledFilePath = VideoProcessUtil.buildVideoPath(config.assembledVideoPathPrefix, config.videoFormat, videoId, chunkId, resolution);
        List<String> command = buildCommand(watermarkedVideoFilePath, encodedAudioFilePath, assembledFilePath);

        File workspace = new File(config.workspacePath);
        CommandResult result = executeCommand(workspace, command, config.videoAssembleTimeout);

        if (!result.sucess()) {
            log.error("filed to assemble video {}-{}-{}: {}", videoId, chunkId, resolution, result.error());
            throw new ApiException(ResultCode.ASSEMBLE_VIDEO_FAILED);
        }
        log.info("Video assembled successfully for {}-{}-{}: {}", videoId, chunkId, resolution, assembledFilePath);
        context.setParameter(ProcessParamConstant.RESOLUTION_ASSEMBLED_VIDEO_PATH, assembledFilePath);
        return assembledFilePath;
    }

    private @NotNull List<String> buildCommand(String watermarkedVideoPath, String encodedAudioPath,
                                               String assembledPath) {
        List<String> command = new ArrayList<>();
        command.add(config.ffmpegPath);
        command.add("-i");
        command.add(watermarkedVideoPath);
        command.add("-i");
        command.add(encodedAudioPath);
        command.add("-c:v");
        command.add("copy");
        command.add("-c:a");
        command.add("aac");
        command.add("-map");
        command.add("0");
        command.add("-map");
        command.add("1");
        command.add("-y");
        command.add(assembledPath);
        return command;
    }
}
