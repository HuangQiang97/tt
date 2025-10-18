package tiktoc.common.util;

/**
 * 根据弹幕视频id和时间构建key
 */
public class BulletMessageUtil {
    private static final String SPLITTER = ":";

    private BulletMessageUtil() {
    }

    public static String buildCacheKey(Long videoId, Integer minute) {
        if (videoId == null) {
            throw new IllegalArgumentException("Video ID and minute must not be null");
        }
        return videoId + SPLITTER + minute;
    }
}
