package tiktoc.task.pipeline;

import com.jd.platform.async.wrapper.WorkerWrapper;
import lombok.EqualsAndHashCode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tiktoc.common.util.VideoProcessUtil;
import tiktoc.task.config.ProcessConfig;
import tiktoc.task.constant.ProcessParamConstant;
import tiktoc.task.domain.ChunkProcessContext;
import tiktoc.task.domain.ProcessContext;
import tiktoc.task.domain.ResolutionProcessContext;
import tiktoc.task.worker.finish.AssembleVideoWorker;
import tiktoc.task.worker.finish.UploadVideoWorker;
import tiktoc.task.worker.video.*;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * 1.视频处理流水线，完成视频内容验证、分辨率转换、添加水影、生成并上传封面图、组装音视频和封面，并上传视频等工作
 *
 * @author huangqiang 2025/4/18 下午10:10
 * @version 1.0
 * @since 1.0
 */
@Service
@EqualsAndHashCode(callSuper = false)
public class VideoPipeline extends AbstractPipeline {
    private static final String UPLOAD_VIDEO = "Upload_Video_";
    private static final String UPLOAD_COVER = "Upload_Cover_";
    private final ProcessConfig config;
    private final ValidateVideoContentWorker validateVideoContentWorker;
    private final EncodeVideoWorker encodeVideoWorker;
    private final AddWatermarkWorker addWatermarkWorker;
    private final GenerateCoverWorker generateCoverWorker;
    private final UploadCoverWorker uploadCoverWorker;
    private final AssembleVideoWorker assembleVideoWorker;
    private final UploadVideoWorker uploadVideoWorker;

    @Autowired
    public VideoPipeline(ProcessConfig config,
                         ValidateVideoContentWorker validateVideoContentWorker,
                         EncodeVideoWorker encodeVideoWorker,
                         AddWatermarkWorker addWatermarkWorker,
                         GenerateCoverWorker generateCoverWorker,
                         UploadCoverWorker uploadCoverWorker,
                         AssembleVideoWorker assembleVideoWorker,
                         UploadVideoWorker uploadVideoWorker) {
        this.config = config;
        this.validateVideoContentWorker = validateVideoContentWorker;
        this.encodeVideoWorker = encodeVideoWorker;
        this.addWatermarkWorker = addWatermarkWorker;
        this.generateCoverWorker = generateCoverWorker;
        this.uploadCoverWorker = uploadCoverWorker;
        this.assembleVideoWorker = assembleVideoWorker;
        this.uploadVideoWorker = uploadVideoWorker;
    }

    @Override
    public List<Map<WorkerEndpointName, Object>> buildPipeline(ProcessContext parentContext,
                                                               List<Object> dependencies) {
        List<Map<WorkerEndpointName, Object>> wrappers = new ArrayList<>(2);
        wrappers.add(new EnumMap<>(WorkerEndpointName.class));
        wrappers.add(new EnumMap<>(WorkerEndpointName.class));
        String videoId = parentContext.getParameter(ProcessParamConstant.VIDEO_ID);
        String chunkId = parentContext.getParameter(ProcessParamConstant.CHUNK_ID);

        // Validate Video Content
        WorkerWrapper<ChunkProcessContext, Boolean> validateVideoContentWrapper = new WorkerWrapper.Builder<ChunkProcessContext, Boolean>()
                .worker(validateVideoContentWorker)
                .param((ChunkProcessContext) parentContext)
                .callback(validateVideoContentWorker)
                // 依赖于PreparePipeline 的输出
                .depend((WorkerWrapper<?, ?>) dependencies.get(0))
                .id(VideoProcessUtil.builderWorkerId("Validate_Video_Content", videoId, chunkId))
                .build();

        // 处理全部分辨率
        for (String resolution : config.resolutions) {
            ResolutionProcessContext resolutionProcessContext = new ResolutionProcessContext(
                    (ChunkProcessContext) parentContext, resolution);
            parentContext.registerChildContext(resolution, resolutionProcessContext);

            // Encode Video
            WorkerWrapper<ResolutionProcessContext, String> encodeVideoWrapper = new WorkerWrapper.Builder<ResolutionProcessContext, String>()
                    .worker(encodeVideoWorker)
                    .callback(encodeVideoWorker)
                    .id(VideoProcessUtil.builderWorkerId("Encode_Video", videoId, chunkId, resolution))
                    // 依赖于ValidateVideoContentWorker
                    .depend(validateVideoContentWrapper)
                    .param(resolutionProcessContext)
                    .build();

            // Add Watermark
            WorkerWrapper<ResolutionProcessContext, String> addWatermarkWrapper = new WorkerWrapper.Builder<ResolutionProcessContext, String>()
                    .worker(addWatermarkWorker)
                    .callback(addWatermarkWorker)
                    .id(VideoProcessUtil.builderWorkerId("Add_Watermark", videoId, chunkId, resolution))
                    // 依赖于EncodeVideoWorker
                    .depend(encodeVideoWrapper)
                    .param(resolutionProcessContext)
                    .build();

            // Generate Cover
            WorkerWrapper<ResolutionProcessContext, String> generateCoverWrapper = new WorkerWrapper.Builder<ResolutionProcessContext, String>()
                    .worker(generateCoverWorker)
                    .callback(generateCoverWorker)
                    .id(VideoProcessUtil.builderWorkerId("Generate_Cover", videoId, chunkId, resolution))
                    // 依赖于EncodeVideoWorker
                    .depend(addWatermarkWrapper)
                    .param(resolutionProcessContext)
                    .build();

            // upload Cover
            WorkerWrapper<ResolutionProcessContext, String> uploadCoverWrapper = new WorkerWrapper.Builder<ResolutionProcessContext, String>()
                    .worker(uploadCoverWorker)
                    .callback(uploadCoverWorker)
                    .id(VideoProcessUtil.builderWorkerId("Upload_Cover", videoId, chunkId, resolution))
                    // 依赖于GenerateCoverWorker
                    .depend(generateCoverWrapper)
                    .param(resolutionProcessContext)
                    .build();

            // Assemble Video
            WorkerWrapper<ResolutionProcessContext, String> assembleVideoWrapper = new WorkerWrapper.Builder<ResolutionProcessContext, String>()
                    .worker(assembleVideoWorker)
                    .callback(assembleVideoWorker)
                    .id(VideoProcessUtil.builderWorkerId("Assemble_Video", videoId, chunkId, resolution))
                    .param(resolutionProcessContext)
                    // 依赖于AudioPipeline的音频编码和AddWatermarkWorker
                    .depend((WorkerWrapper<?, ?>) dependencies.get(1))
                    .depend(addWatermarkWrapper)
                    .build();

            // Upload Video
            WorkerWrapper<ResolutionProcessContext, String> uploadVideoWrapper = new WorkerWrapper.Builder<ResolutionProcessContext, String>()
                    .worker(uploadVideoWorker)
                    .callback(uploadVideoWorker)
                    .id(VideoProcessUtil.builderWorkerId(UPLOAD_VIDEO, videoId, chunkId, resolution))
                    // 依赖于AssembleVideoWorker
                    .depend(assembleVideoWrapper)
                    .param(resolutionProcessContext)
                    .build();
            // 出口
            wrappers.get(1).put(WorkerEndpointName.fromName(UPLOAD_VIDEO + resolution), uploadVideoWrapper);
            wrappers.get(1).put(WorkerEndpointName.fromName(UPLOAD_COVER + resolution), uploadCoverWrapper);
        }
        // 入口
        wrappers.get(0).put(WorkerEndpointName.VALIDATE_VIDEO_CONTENT, validateVideoContentWrapper);
        return wrappers;
    }
}