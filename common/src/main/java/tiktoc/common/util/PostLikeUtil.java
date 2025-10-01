package tiktoc.common.util;

/**
 * 根据post交互的用户id、postId，构建key
 */
public class PostLikeUtil {
    private static final String likeSplitter = "->";

    public static String buildKeyPattern(Long member0) {
        return member0 + likeSplitter + "%";
    }

    public static String buildLikeKey(Long memberId, Long postId) {
        return memberId + likeSplitter + postId;
    }
}
