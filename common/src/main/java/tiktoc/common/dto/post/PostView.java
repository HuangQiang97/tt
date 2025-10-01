package tiktoc.common.dto.post;

import lombok.Builder;
import lombok.Data;

import java.util.Map;

@Builder
@Data
public class PostView {
    private Long id;
    private Long memberId;
    private String content;
    private Map<PostInteractionDto.InteractionType, Integer> counter;
    private Long timestamp;
    private Boolean liked;
}
