package tiktoc.common.dto.post;


import lombok.Data;

import java.util.Date;

/**
 * post对象
 */
@Data
public class PostPublish {
    // 发布人
    private Long memberId;
    // 内容
    private String content;
    // postId
    private Long id;
    // 发布时间
    private Date createTime;
}