package tiktoc.task.worker.video;

import com.jd.platform.async.wrapper.WorkerWrapper;
import io.micrometer.core.annotation.Timed;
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
 * 3. 生成封面
 *
 * @author huangqiang
 */
@Slf4j
@Component
public class GenerateCoverWorker extends BaseWorker<ResolutionProcessContext, String> {
    private static final String COVER_IMAGE_FORMAT = "jpg";
    private final ProcessConfig config;

    @Autowired
    public GenerateCoverWorker(ProcessConfig config) {
        this.config = config;
    }

    @Override
    @Timed(value = "task.generate.cover", description = "Time taken to generate cover")
    @CountedTask("task.generate.cover")
    public String action(ResolutionProcessContext context, Map<String, WorkerWrapper> allWrappers) {
        String videoId = context.getParameter(ProcessParamConstant.VIDEO_ID);
        String chunkId = context.getParameter(ProcessParamConstant.CHUNK_ID);
        String resolution = context.getParameter(ProcessParamConstant.RESOLUTION_SIZE);
        String encodedVideoFilePath = context.getParameter(ProcessParamConstant.RESOLUTION_WATERMARKED_VIDEO_PATH);
        log.info("Generating cover for {}-{}{}", videoId, chunkId, resolution);

        String coverImageFilePath = VideoProcessUtil.buildVideoPath(config.coverImagePathPrefix, COVER_IMAGE_FORMAT, videoId, chunkId, resolution);
        List<String> command = new ArrayList<>();
        command.add(config.ffmpegPath);
        command.add("-i");
        command.add(encodedVideoFilePath);
        command.add("-vframes");
        command.add("1");
        command.add("-vf");
        command.add("select='gte(n,0)'");
        command.add("-y");
        command.add(coverImageFilePath);

        File workspace = new File(config.workspacePath);
        CommandResult result = executeCommand(workspace, command, config.generateCoverTimeout);

        if (!result.sucess()) {
            log.error("filed to generate cover{}{}: {}", videoId, chunkId, result.error());
            throw new ApiException(ResultCode.GENERATE_VIDEO_COVER_FAILED);
        }
        log.info("Cover generated successfully for {}-{}: {}", videoId, chunkId, coverImageFilePath);
        context.setParameter(ProcessParamConstant.RESOLUTION_COVER_IMAGE_PATH, coverImageFilePath);
        return coverImageFilePath;
    }
}
