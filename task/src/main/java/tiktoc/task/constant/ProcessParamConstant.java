package tiktoc.task.constant;

/**
 * 视频处理参数名称
 *
 * @author huangqiang 2025/4/18 下午11:00
 * @version 1.0
 * @since 1.0
 */
public class ProcessParamConstant {
    // 视频层次参数
    // 水印文本
    public static final String VIDEO_WATERMARK_TEXT = "WATERMARK_TEXT";
    // 视频ID
    public static final String VIDEO_ID = "VIDEO_ID";
    // 视频分片数量
    public static final String VIDEO_CHUNK_NUM = "VIDEO_CHUNK_NUM";

    // 分片层次参数
    // 分片ID
    public static final String CHUNK_ID = "CHUNK_ID";
    // 分片对应的minio对象名称
    public static final String CHUNK_OBJECT_NAME = "CHUNK_OBJECT_NAME";
    // 原始分片路径
    public static final String CHUNK_DOWNLOAD_RAW_VIDEO_PATH = "DOWNLOAD_VIDEO_PATH";
    // 分片音频保存路径
    public static final String CHUNK_ENCODED_AUDIO_PATH = "ENCODED_AUDIO_PATH";
    // 分片字幕保存路径
    public static final String CHUNK_GENERATED_SUBTITLE_PATH = "GENERATED_SUBTITLE_PATH";
    // 分片字幕上传路径
    public static final String CHUNK_UPLOAD_SUBTITLE_URL = "UPLOAD_SUBTITLE_URL";


    // 分辨率层次参数
    // 分辨率大小
    public static final String RESOLUTION_SIZE = "RESOLUTION";
    // 编码后视频路径
    public static final String RESOLUTION_ENCODED_VIDEO_PATH = "ENCODED_VIDEO_PATH";
    // 封面图片路径
    public static final String RESOLUTION_COVER_IMAGE_PATH = "COVER_IMAGE_PATH";
    // 水印后视频路径
    public static final String RESOLUTION_WATERMARKED_VIDEO_PATH = "WATERMARKED_VIDEO_PATH";
    // 组装后视频路径
    public static final String RESOLUTION_ASSEMBLED_VIDEO_PATH = "ASSEMBLED_VIDEO_PATH";
    // 上传视频URL
    public static final String RESOLUTION_UPLOAD_VIDEO_URL = "UPLOAD_VIDEO_URL";
    // 上传封面图片URL
    public static final String RESOLUTION_UPLOAD_COVER_URL = "UPLOAD_COVER_URL";

    private ProcessParamConstant() {

    }
}