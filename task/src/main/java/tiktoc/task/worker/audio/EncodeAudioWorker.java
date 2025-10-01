package tiktoc.task.worker.audio;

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
import tiktoc.task.domain.ChunkProcessContext;
import tiktoc.task.worker.BaseWorker;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static tiktoc.task.cmd.CommandExecutor.executeCommand;

/**
 * 1. 音频文件编码
 *
 * @author huangqiang
 */
@Slf4j
@Component
public class EncodeAudioWorker extends BaseWorker<ChunkProcessContext, String> { // Output: encoded audio path
    private final ProcessConfig config;

    @Autowired
    public EncodeAudioWorker(ProcessConfig config) {
        this.config = config;
    }

    @Timed(value = "task.encode.audio", description = "Time taken to encode audio files")
    @Override
    @CountedTask("task.encode.audio")
    public String action(ChunkProcessContext context, Map<String, WorkerWrapper> allWrappers) {
        String videoId = context.getParameter(ProcessParamConstant.VIDEO_ID);
        String chunkId = context.getParameter(ProcessParamConstant.CHUNK_ID);
        log.info("Encoding audio for {}-{}", videoId, chunkId);
        // 视频路径
        String rawVideoFilePath = context.getParameter(ProcessParamConstant.CHUNK_DOWNLOAD_RAW_VIDEO_PATH);
        // 音频格式
        String audioFormat = config.audioFormat;
        String ffmpegPath = config.ffmpegPath;
        // 音频输出路径
        String encodedAudioFilePath = VideoProcessUtil.buildVideoPath(config.encodedAudioPathPrefix, config.audioFormat, videoId, chunkId);
        List<String> command = new ArrayList<>();
        command.add(ffmpegPath);
        command.add("-i");
        command.add(rawVideoFilePath);
        command.add("-vn");
        command.add("-f");
        command.add(audioFormat);
        command.add("-y");
        command.add(encodedAudioFilePath);
        File workspace = new File(config.workspacePath);
        CommandResult result = executeCommand(workspace, command, config.audioEncodeTimeout);

        if (!result.sucess()) {
            log.error("filed to encode audio{}-{}-{}", videoId, chunkId, result.error());
            throw new ApiException(ResultCode.AUDIO_ENCODE_FAILED);
        }
        log.info("Audio encoded successfully {}-{}", videoId, chunkId);
        context.setParameter(ProcessParamConstant.CHUNK_ENCODED_AUDIO_PATH, encodedAudioFilePath);
        return encodedAudioFilePath;
    }
}
