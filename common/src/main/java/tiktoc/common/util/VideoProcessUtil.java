package tiktoc.common.util;

/**
 * 视频处理工具类
 */
public class VideoProcessUtil {

    private VideoProcessUtil() {
    }

    public static String buildVideoPath(String workspacePath, String fileType, String... parts) {
        if (parts == null || parts.length == 0) {
            throw new IllegalArgumentException("At least one part must be provided");
        }
        StringBuilder pathBuilder = new StringBuilder(workspacePath);
        for (String part : parts) {
            if (part == null || part.isEmpty()) {
                throw new IllegalArgumentException("Part cannot be null or empty");
            }
            pathBuilder.append(part).append("_");
        }
        pathBuilder.deleteCharAt(pathBuilder.length() - 1);
        pathBuilder.append(".").append(fileType);
        return pathBuilder.toString();
    }

    public static String builderWorkerId(String prefix, String... parts) {
        if (parts == null || parts.length == 0) {
            throw new IllegalArgumentException("At least one part must be provided");
        }
        StringBuilder idBuilder = new StringBuilder(prefix);
        for (String part : parts) {
            if (part == null || part.isEmpty()) {
                throw new IllegalArgumentException("Part cannot be null or empty");
            }
            idBuilder.append("_").append(part);
        }
        return idBuilder.toString();

    }
}
