package tiktoc.common.constant;

/**
 * 视频处理阶段常量类
 *
 * @author huangqiang
 */
public enum VideoProcessStage {
    // 分片处理初始化
    CHUNK_INIT(0),
    // 分片上传中
    CHUNK_UPLOADING(1),
    // 分片上传完成
    CHUNK_UPLOADED(2),
    // 分片处理进行中
    CHUNK_PROCESSING(3),
    // 分片处理完成
    CHUNK_COMPLETED(4),
    // 视频处理初始化
    VIDEO_INIT(5),
    // 视频全部分片处理完成
    VIDEO_COMPLETED(6);


    public final int code;

    VideoProcessStage(int code) {
        this.code = code;
    }
}
