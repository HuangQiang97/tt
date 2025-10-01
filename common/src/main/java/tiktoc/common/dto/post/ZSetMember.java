package tiktoc.common.dto.post;

import lombok.Getter;

/**
 * zset成员
 */
@Getter
public class ZSetMember {
    Long value;
    Double score;

    public ZSetMember(Long value, Double score) {
        this.value = value;
        this.score = score;
    }
}
