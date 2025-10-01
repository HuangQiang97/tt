package tiktoc.common.dto.post;

import lombok.Data;

import java.util.List;

/**
 * 时间线展示vo
 */
@Data
public class FeedResponse {
    // 当前页面展示内容
    private List<PostView> posts;
    // 当前批次post最小发送时间，作为下一页请求的最大post发送时间，类似分页参数
    private Long nextTimestamp;
}