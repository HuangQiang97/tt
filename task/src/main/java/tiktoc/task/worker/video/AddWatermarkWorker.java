package tiktoc.task.worker.video;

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
 * 2. 添加水印
 *
 * @author huangqiang
 */
@Slf4j
@Component
public class AddWatermarkWorker extends BaseWorker<ResolutionProcessContext, String> {
    private final ProcessConfig config;

    @Autowired
    public AddWatermarkWorker(ProcessConfig config) {
        this.config = config;
    }

    @Override
    @Timed(value = "task.add.watermark", description = "Time taken to add watermark")
    @CountedTask("task.add.watermark")
    public String action(ResolutionProcessContext context, Map<String, WorkerWrapper> allWrappers) {
        String videoId = context.getParameter(ProcessParamConstant.VIDEO_ID);
        String chunkId = context.getParameter(ProcessParamConstant.CHUNK_ID);
        String resolution = context.getParameter(ProcessParamConstant.RESOLUTION_SIZE);
        // 输入视频路径
        String encodedVideoFilePath = context.getParameter(ProcessParamConstant.RESOLUTION_ENCODED_VIDEO_PATH);
        log.info("Adding watermark to {}-{}{}", videoId, chunkId, resolution);
        // 水印文本
        String watermarkText = context.getParameter(ProcessParamConstant.VIDEO_WATERMARK_TEXT);
        // 输出路径
        String watermarkedPath = VideoProcessUtil.buildVideoPath(config.watermarkedVideoPathPrefix, config.videoFormat, resolution, chunkId, resolution);

        List<String> command = buildCommand(encodedVideoFilePath, watermarkText, watermarkedPath);
        File workspace = new File(config.workspacePath);
        CommandResult result = executeCommand(workspace, command, config.videoWatermarkTimeout);

        if (!result.sucess()) {
            log.error("Failed to add watermark{}-{}: {}", videoId, chunkId, result.error());
            throw new ApiException(ResultCode.ADD_WATERMARK_FAILED);
        }
        log.info("Watermark added successfully for {}-{}: {}", videoId, chunkId, watermarkedPath);
        context.setParameter(ProcessParamConstant.RESOLUTION_WATERMARKED_VIDEO_PATH, watermarkedPath);
        return watermarkedPath;
    }

    private @NotNull List<String> buildCommand(String encodedVideoPath, String watermarkText, String watermarkedPath) {
        List<String> command = new ArrayList<>();
        command.add(config.ffmpegPath);
        command.add("-i");
        command.add(encodedVideoPath);
        command.add("-vf");
        String drawtextFilter = String.format(
                "drawtext=fontfile='%s':text='%s':x=W-tw-10:y=H-th-10:fontsize=24:fontcolor=white@0.8:shadowcolor=black@0.6:shadowx=2:shadowy=2",
                config.fontPath.replace("'", "\\'"),
                watermarkText.replace("'", "\\'"));
        command.add(drawtextFilter);
        command.add("-c:a");
        command.add("copy");
        command.add("-c:v");
        command.add("libx264");
        command.add("-preset");
        command.add("fast");
        command.add("-crf");
        command.add("23");
        command.add("-pix_fmt");
        command.add("yuv420p");
        command.add("-y");
        command.add(watermarkedPath);
        return command;
    }
}