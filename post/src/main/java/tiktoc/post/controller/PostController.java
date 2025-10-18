package tiktoc.post.controller;

import com.alibaba.csp.sentinel.annotation.SentinelResource;
import com.alibaba.csp.sentinel.slots.block.BlockException;
import lombok.extern.slf4j.Slf4j;
import org.apache.logging.log4j.util.Strings;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import tiktoc.common.constant.ResultCode;
import tiktoc.common.dto.common.CommonResult;
import tiktoc.common.dto.post.FeedResponse;
import tiktoc.common.dto.post.PostInteractionDto;
import tiktoc.common.dto.post.PostPublish;
import tiktoc.common.dto.post.PostView;
import tiktoc.post.service.PostFeedService;
import tiktoc.post.service.PostInteractionService;
import tiktoc.post.service.PostPublishService;
import tiktoc.post.service.PostViewService;
import tiktoc.post.utils.StpMemberUtil;

import java.util.List;

/**
 * 发布、阅读post
 */
@Slf4j
@RestController
@RequestMapping("/post")
public class PostController {
    private final PostViewService viewService;
    private final PostFeedService feedService;
    private final PostPublishService publishService;
    private final PostInteractionService interactionService;

    @Autowired
    public PostController(PostViewService viewService, PostFeedService feedService,
                          PostPublishService publishService, PostInteractionService interactionService) {
        this.publishService = publishService;
        this.interactionService = interactionService;
        this.viewService = viewService;
        this.feedService = feedService;
    }

    /**
     * 发布帖子
     */
    @PostMapping("/publish")
    @SentinelResource(value = "publishPostApi", blockHandler = "handlePublishPostBlock")
    public CommonResult<Long> publish(@RequestBody String content) {
        Object idObject = StpMemberUtil.getLoginId();
        if (idObject == null) {
            return CommonResult.validateFailed(ResultCode.UNAUTHORIZED);
        }
        Long memberId = Long.parseLong(String.valueOf(idObject));
        if (Strings.isBlank(content)) {
            return CommonResult.validateFailed(ResultCode.EMPTY_POST_CONTENT);
        }
        PostPublish dto = new PostPublish();
        dto.setMemberId(memberId);
        dto.setContent(content);
        long postId = publishService.publish(dto);
        return CommonResult.success(postId);
    }

    /**
     * 与帖子交互
     */
    @PostMapping(value = "/interaction", consumes = "application/json")
    @SentinelResource(value = "postInteractionApi", blockHandler = "handlePostInteractionBlock")
    public CommonResult<Boolean> interaction(@RequestBody PostInteractionDto dto) {
        if (dto.getPostId() == null) {
            return CommonResult.failed(HttpStatus.BAD_REQUEST, ResultCode.ILLEGAL_PARAMETER);
        }
        if (dto.getType() == null) {
            return CommonResult.failed(HttpStatus.BAD_REQUEST, ResultCode.ILLEGAL_PARAMETER);
        }
        Object idObject = StpMemberUtil.getLoginId();
        if (idObject == null) {
            return CommonResult.validateFailed(ResultCode.UNAUTHORIZED);
        }
        Long memberId = Long.parseLong(String.valueOf(idObject));
        dto.setMemberId(memberId);
        interactionService.sendEvent(dto);
        return CommonResult.success(true);
    }

    /**
     * 获得帖子
     */
    @GetMapping("/{id}")
    @SentinelResource(value = "getPostApi", blockHandler = "handleGetPostBlock")
    public CommonResult<PostView> getPost(@PathVariable Long id) {
        if (id == null) {
            return CommonResult.failed(HttpStatus.BAD_REQUEST, ResultCode.ILLEGAL_PARAMETER);
        }
        Object idObject = StpMemberUtil.getLoginId();
        if (idObject == null) {
            return CommonResult.validateFailed(ResultCode.UNAUTHORIZED);
        }
        Long memberId = Long.parseLong(String.valueOf(idObject));
        PostView vo = viewService.postView(id, memberId);
        return CommonResult.success(vo);
    }

    /**
     * 时间线
     */
    @GetMapping("/feed")
    @SentinelResource(value = "postFeedApi", blockHandler = "handlePostFeedBlock")
    public CommonResult<FeedResponse> feed(@RequestParam Long timestamp) {
        if (timestamp == null || timestamp < 0) {
            timestamp = Long.MAX_VALUE;
        }
        Object idObject = StpMemberUtil.getLoginId();
        if (idObject == null) {
            return CommonResult.validateFailed(ResultCode.UNAUTHORIZED);
        }
        Long memberId = Long.parseLong(String.valueOf(idObject));
        FeedResponse response = feedService.feed(memberId, timestamp);
        return CommonResult.success(response);
    }

    /**
     * 未读计数
     */
    @GetMapping("/unread")
    @SentinelResource(value = "postUnreadApi", blockHandler = "handlePostUnreadBlock")
    public CommonResult<Integer> unreadCount() {
        Object idObject = StpMemberUtil.getLoginId();
        if (idObject == null) {
            return CommonResult.validateFailed(ResultCode.UNAUTHORIZED);
        }
        Long memberId = Long.parseLong(String.valueOf(idObject));
        Integer unread = feedService.unreadCount(memberId);
        return CommonResult.success(unread);
    }

    /**
     * 进入目标用户主页
     */
    @GetMapping("/homepage")
    @SentinelResource(value = "postHomepageApi", blockHandler = "handlePostHomepageBlock")
    public CommonResult<List<PostView>> homepage(@RequestParam Long targetMember, @RequestParam Long maxTimestamp) {
        if (maxTimestamp == null) {
            maxTimestamp = Long.MAX_VALUE;
        }
        Object idObject = StpMemberUtil.getLoginId();
        if (idObject == null) {
            return CommonResult.validateFailed(ResultCode.UNAUTHORIZED);
        }
        Long memberId = Long.parseLong(String.valueOf(idObject));
        if (targetMember == null) {
            targetMember = memberId;
        }
        return CommonResult.success(viewService.postViewHomepage(targetMember, maxTimestamp));
    }

    /**
     * postPublishApi 的 Sentinel block handler
     */
    public CommonResult<String> handlePublishPostBlock(PostPublish dto, BlockException ex) {
        log.warn("API /post/publish blocked by Sentinel: {}{}{}", ex.getClass().getSimpleName(), ex, dto);
        return CommonResult.failed(HttpStatus.TOO_MANY_REQUESTS, ResultCode.FOLLOW_SERVER_BUSY);
    }

    /**
     * postInteractionApi 的 Sentinel block handler
     */
    public CommonResult<Boolean> handlePostInteractionBlock(PostInteractionDto dto, BlockException ex) {
        log.warn("API /post/interaction blocked by Sentinel: {}{}{}", ex.getClass().getSimpleName(), ex, dto);
        return CommonResult.failed(HttpStatus.TOO_MANY_REQUESTS, ResultCode.FOLLOW_SERVER_BUSY);
    }

    /**
     * getPostApi 的 Sentinel block handler
     */
    public CommonResult<PostView> handleGetPostBlock(Long id, BlockException ex) {
        log.warn("API /post/{} blocked by Sentinel: {}", id, ex.getClass().getSimpleName(), ex);
        return CommonResult.failed(HttpStatus.TOO_MANY_REQUESTS, ResultCode.FOLLOW_SERVER_BUSY);
    }

    /**
     * postFeedApi 的 Sentinel block handler
     */
    public CommonResult<FeedResponse> handlePostFeedBlock(Long timestamp, BlockException ex) {
        log.warn("API /post/feed blocked by Sentinel: {}{}{}", ex.getClass().getSimpleName(), ex, timestamp);
        return CommonResult.failed(HttpStatus.TOO_MANY_REQUESTS, ResultCode.FOLLOW_SERVER_BUSY);
    }

    /**
     * postUnreadApi 的 Sentinel block handler
     */
    public CommonResult<Integer> handlePostUnreadBlock(BlockException ex) {
        log.warn("API /post/unread blocked by Sentinel: {}", ex.getClass().getSimpleName(), ex);
        return CommonResult.failed(HttpStatus.TOO_MANY_REQUESTS, ResultCode.FOLLOW_SERVER_BUSY);
    }

    /**
     * postHomepageApi 的 Sentinel block handler
     */
    public CommonResult<List<PostView>> handlePostHomepageBlock(Long targetMember, Long maxTimestamp, BlockException ex) {
        log.warn("API /post/homepage blocked by Sentinel: {}{}{}{}", ex.getClass().getSimpleName(), ex, targetMember, maxTimestamp);
        return CommonResult.failed(HttpStatus.TOO_MANY_REQUESTS, ResultCode.FOLLOW_SERVER_BUSY);
    }

}