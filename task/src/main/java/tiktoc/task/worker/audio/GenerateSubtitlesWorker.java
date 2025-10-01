package tiktoc.task.worker.audio;

import com.jd.platform.async.wrapper.WorkerWrapper;
import io.micrometer.core.annotation.Timed;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.jetbrains.annotations.NotNull;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tiktoc.common.constant.ResultCode;
import tiktoc.common.exception.ApiException;
import tiktoc.common.util.VideoProcessUtil;
import tiktoc.task.aop.CountedTask;
import tiktoc.task.cmd.CommandResult;
import tiktoc.task.cmd.WhisperCommandBuilder;
import tiktoc.task.config.ProcessConfig;
import tiktoc.task.constant.ProcessParamConstant;
import tiktoc.task.domain.ChunkProcessContext;
import tiktoc.task.worker.BaseWorker;

import java.io.File;
import java.util.List;
import java.util.Map;

import static tiktoc.task.cmd.CommandExecutor.executeCommand;

/**
 * 1,生成字幕
 *
 * @author huangqiang
 */
@Slf4j
@Component
public class GenerateSubtitlesWorker extends BaseWorker<ChunkProcessContext, String> {
    private static final String SUBTITLE_FILE_EXTENSION = "srt";
    private final ProcessConfig config;

    @Autowired
    public GenerateSubtitlesWorker(ProcessConfig config) {
        this.config = config;
    }

    @SneakyThrows
    @Override
    @Timed(value = "task.generate.subtitles", description = "Time taken to generate subtitles")
    @CountedTask("task.generate.subtitles")
    public String action(@NotNull ChunkProcessContext context, Map<String, WorkerWrapper> allWrappers) {
        String videoId = context.getParameter(ProcessParamConstant.VIDEO_ID);
        String chunkId = context.getParameter(ProcessParamConstant.CHUNK_ID);
        log.info("Generating subtitles for {}-{}", videoId, chunkId);
        String encodedAudioFilePath = context.getParameter(ProcessParamConstant.CHUNK_ENCODED_AUDIO_PATH);
        String modelPath = config.workspacePath + config.whisperModelPath;
        String generatedSubtitleFilePath = VideoProcessUtil.buildVideoPath(config.workspacePath + config.subtitlesPathPrefix, SUBTITLE_FILE_EXTENSION, videoId, chunkId);
        String whisperPath = config.workspacePath + config.whisperPath;
        // 构建命令
        WhisperCommandBuilder builder = WhisperCommandBuilder.quickSrt(whisperPath, modelPath, encodedAudioFilePath, generatedSubtitleFilePath);
        List<String> command = builder.build();
        File workspace = new File(config.workspacePath);
        // 生成字幕
        CommandResult result = executeCommand(workspace, command, config.subtitleGenerateTimeout);
        if (!result.sucess()) {
            log.error("failed to generate srt file{}-{}-{}", videoId, chunkId, result.error());
            throw new ApiException(ResultCode.SUBTITLE_GENERATE_FAILED);
        }
        log.info("Subtitle generated successfully for {}-{}", videoId, chunkId);
        context.setParameter(ProcessParamConstant.CHUNK_GENERATED_SUBTITLE_PATH, generatedSubtitleFilePath);
        return generatedSubtitleFilePath;
    }
}