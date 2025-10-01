package tiktoc.common.dto.post;


import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * post交互
 */
@Data
public class PostInteractionDto implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    // 交互类型 VIEW/LIKE/COMMENT/FORWARD
    private InteractionType type;
    // 交互者ID
    private Long memberId;
    // 交互的post ID
    private Long postId;
    // 交互的时间戳
    private long timestamp;

    // 用于承载动态内容、评论内容等额外信息
    private Object payload;

    public enum InteractionType {
        VIEW,
        LIKE,
        COMMENT,
        FORWARD
    }
}