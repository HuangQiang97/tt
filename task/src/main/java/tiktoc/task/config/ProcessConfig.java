package tiktoc.task.config;


import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import tiktoc.common.constant.CacheKeyPrefix;

import java.util.List;

/**
 * 视频处理配置类
 *
 * @author huangqiang
 * @version 1.0
 */
@Configuration
public class ProcessConfig {
    // 视频元数据redis key前缀
    public static final String VIDEO_METADATA_PREFIX = CacheKeyPrefix.VIDEO_METADATA_PREFIX;
    // 编码配置
    // 音频编码器
    @Value("${context.audio-encoder}")
    public String audioEncoder;
    // 音频格式
    @Value("${context.audio-format}")
    public String audioFormat;
    // 视频编码器
    @Value("${context.video-encoder}")
    public String videoEncoder;
    // 视频格式
    @Value("${context.video-format}")
    public String videoFormat;
    // 分辨率列表
    @Value("${context.resolutions}")
    public List<String> resolutions;
    // 音频超时
    @Value("${context.timeout.audio-encode}")
    public int audioEncodeTimeout;
    // 音频生成字幕超时
    @Value("${context.timeout.subtitle-generate}")
    public int subtitleGenerateTimeout;
    // 视频超时
    @Value("${context.timeout.video-encode}")
    public int videoEncodeTimeout;
    // 水印超时
    @Value("${context.timeout.add-watermark}")
    public int videoWatermarkTimeout;
    // 组装超时
    @Value("${context.timeout.assemble-video}")
    public int videoAssembleTimeout;
    // 生成封面
    @Value("${context.timeout.generate-cover}")
    public int generateCoverTimeout;
    // 文件保存配置
    // 文件路径前缀
    @Value("${context.base-path}")
    public String workspacePath;
    // 编码后音频文件夹
    @Value("${context.encoded-audio-dir}")
    public String encodedAudioPathPrefix;
    // 缩放后视频文件夹
    @Value("${context.scaled-video-dir}")
    public String scaledVideoPathPrefix;
    // 加水印视频文件夹
    @Value("${context.watermarked-video-dir}")
    public String watermarkedVideoPathPrefix;
    // 音频视频组合后视频文件夹
    @Value("${context.assembled-video-dir}")
    public String assembledVideoPathPrefix;
    // 字幕保存文件夹
    @Value("${context.subtitles-dir}")
    public String subtitlesPathPrefix;
    // 封面保存文件夹
    @Value("${context.cover-image-dir}")
    public String coverImagePathPrefix;
    // 下载文件夹
    @Value("${context.download-dir}")
    public String downloadPathPrefix;
    // 运行环境
    @Value("${context.ffmpeg-path}")
    public String ffmpegPath;
    @Value("${context.font-path}")
    public String fontPath;
    @Value("${context.ffprobe-path}")
    public String ffprobePath;
    // whisper配置
    @Value("${context.whisper-path}")
    public String whisperPath;
    @Value("${context.whisper-model}")
    public String whisperModelPath;
    // 文件上传配置
    @Value("${context.video-upload-prefix}")
    public String uploadVideoPrefix;
    @Value("${context.cover-upload-prefix}")
    public String uploadCoverPrefix;
    @Value("${context.subtitle-upload-prefix}")
    public String uploadSubtitlePrefix;
}