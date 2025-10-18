package tiktoc.task.pipeline;

import com.jd.platform.async.wrapper.WorkerWrapper;
import lombok.EqualsAndHashCode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tiktoc.common.util.VideoProcessUtil;
import tiktoc.task.constant.ProcessParamConstant;
import tiktoc.task.domain.ChunkProcessContext;
import tiktoc.task.domain.ProcessContext;
import tiktoc.task.worker.audio.EncodeAudioWorker;
import tiktoc.task.worker.audio.GenerateSubtitlesWorker;
import tiktoc.task.worker.audio.UploadSubtitlesWorker;
import tiktoc.task.worker.audio.ValidateAudioContentWorker;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * 1.语音处理流水线，完成音频内容验证、音频编码、字幕生成和字幕上传等工作
 *
 * @author huangqiang 2025/4/18 下午10:11
 * @version 1.0
 * @since 1.0
 */
@Service
@EqualsAndHashCode(callSuper = false)
public class AudioPipeline extends AbstractPipeline {
    private final ValidateAudioContentWorker validateAudioContentWorker;
    private final EncodeAudioWorker encodeAudioWorker;
    private final GenerateSubtitlesWorker generateSubtitlesWorker;
    private final UploadSubtitlesWorker uploadSubtitlesWorker;

    @Autowired
    public AudioPipeline(ValidateAudioContentWorker validateAudioContentWorker,
                         EncodeAudioWorker encodeAudioWorker,
                         GenerateSubtitlesWorker generateSubtitlesWorker,
                         UploadSubtitlesWorker uploadSubtitlesWorker) {
        this.validateAudioContentWorker = validateAudioContentWorker;
        this.encodeAudioWorker = encodeAudioWorker;
        this.generateSubtitlesWorker = generateSubtitlesWorker;
        this.uploadSubtitlesWorker = uploadSubtitlesWorker;
    }

    @Override
    public List<Map<WorkerEndpointName, Object>> buildPipeline(ProcessContext chunkProcessContext,
                                                               List<Object> dependencies) {
        String chunkId = chunkProcessContext.getParameter(ProcessParamConstant.CHUNK_ID);
        String videoId = chunkProcessContext.getParameter(ProcessParamConstant.VIDEO_ID);
        // 流水线入口和出口
        List<Map<WorkerEndpointName, Object>> wrappers = new ArrayList<>(2);
        wrappers.add(new EnumMap<>(WorkerEndpointName.class));
        wrappers.add(new EnumMap<>(WorkerEndpointName.class));

        // Validate Audio Content
        WorkerWrapper<ChunkProcessContext, Boolean> validateAudioContentWrapper = new WorkerWrapper.Builder<ChunkProcessContext, Boolean>()
                .worker(validateAudioContentWorker)
                .callback(validateAudioContentWorker)
                .param((ChunkProcessContext) chunkProcessContext)
                .id(VideoProcessUtil.builderWorkerId("Validate_Audio_Content", videoId, chunkId))
                // 依赖于parentContext流水线的输出
                .depend((WorkerWrapper<?, ?>) dependencies.getFirst())
                .build();

        // Encode Audio
        WorkerWrapper<ChunkProcessContext, String> encodeAudioWrapper = new WorkerWrapper.Builder<ChunkProcessContext, String>()
                .worker(encodeAudioWorker)
                .callback(encodeAudioWorker)
                .param((ChunkProcessContext) chunkProcessContext)
                .id(VideoProcessUtil.builderWorkerId("Encode_Audio", videoId, chunkId))
                // 依赖于ValidateAudioContentWorker
                .depend(validateAudioContentWrapper)
                .build();

        // Generate Subtitles
        WorkerWrapper<ChunkProcessContext, String> generateSubtitlesWrapper = new WorkerWrapper.Builder<ChunkProcessContext, String>()
                .worker(generateSubtitlesWorker)
                .callback(generateSubtitlesWorker)
                .param((ChunkProcessContext) chunkProcessContext)
                .id(VideoProcessUtil.builderWorkerId("Generate_Subtitles", videoId, chunkId))
                // 依赖于EncodeAudioWorker
                .depend(encodeAudioWrapper)
                .build();

        // Upload Subtitles
        WorkerWrapper<ChunkProcessContext, String> uploadSubtitlesWrapper = new WorkerWrapper.Builder<ChunkProcessContext, String>()
                .worker(uploadSubtitlesWorker)
                .callback(uploadSubtitlesWorker)
                .param((ChunkProcessContext) chunkProcessContext)
                .id(VideoProcessUtil.builderWorkerId("Upload_Subtitles", videoId, chunkId))
                // 依赖于GenerateSubtitlesWorker
                .depend(generateSubtitlesWrapper)
                .build();
        // 入口
        wrappers.get(0).put(WorkerEndpointName.VALIDATE_AUDIO_CONTENT, validateAudioContentWrapper);
        // 出口
        wrappers.get(1).put(WorkerEndpointName.ENCODE_AUDIO, encodeAudioWrapper);
        wrappers.get(1).put(WorkerEndpointName.UPLOAD_SUBTITLE, uploadSubtitlesWrapper);
        return wrappers;
    }
}