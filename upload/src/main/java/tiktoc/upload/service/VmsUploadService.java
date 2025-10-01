package tiktoc.upload.service;

import tiktoc.common.dto.video.ChunkProcessResult;
import tiktoc.common.dto.video.ChunkStatusUpdate;
import tiktoc.common.dto.video.VideoProcessResult;
import tiktoc.upload.domain.UploadVideoResponse;

/**
 * 视频上传
 *
 * @author huangqiang
 * @version 1.0
 */
public interface VmsUploadService {
    /**
     * 上传视频请求
     */
    UploadVideoResponse uploadVideo(Long memberId, String md5, Integer chunkNum);

    /**
     * 更新分片处理状态
     */
    void updateChunkState(ChunkStatusUpdate result);

    /**
     * 标志分片处理完成
     */
    void completeChunkProcess(ChunkProcessResult result);

    /**
     * 标志视频全部分片处理完成
     */
    void completeVideoProcess(VideoProcessResult result);
}
