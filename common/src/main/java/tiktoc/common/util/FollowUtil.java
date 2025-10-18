package tiktoc.common.util;

/**
 * 根据关注双方id，构建key
 */
public class FollowUtil {
    private static final String FOLLOW_SPLITTER = "->";
    private static final String BUCKET_SPLITTER = ":";

    private FollowUtil() {
    }

    public static String buildFollowKey(Long member0, Long member1) {
        return member0 + FOLLOW_SPLITTER + member1;
    }

    public static String buildKeyPattern(Long member0) {
        return member0 + FOLLOW_SPLITTER + "%";
    }

    public static Long extractMember0(String key) {
        if (key == null || !key.contains(FOLLOW_SPLITTER)) {
            return null;
        }
        String[] parts = key.split(FOLLOW_SPLITTER);
        if (parts.length < 2) {
            return null;
        }
        return Long.parseLong(parts[0]);
    }

    public static Long extractMember1(String key) {
        if (key == null || !key.contains(FOLLOW_SPLITTER)) {
            return null;
        }
        String[] parts = key.split(FOLLOW_SPLITTER);
        if (parts.length < 2) {
            return null;
        }
        return Long.parseLong(parts[1]);
    }

    public static String buildBucketKey(String baseKey, int idx) {
        return baseKey + BUCKET_SPLITTER + idx;
    }
}
