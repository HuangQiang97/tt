package tiktoc.follow.controller;


import com.alibaba.csp.sentinel.annotation.SentinelResource;
import com.alibaba.csp.sentinel.slots.block.BlockException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import tiktoc.common.constant.ResultCode;
import tiktoc.common.dto.common.CommonResult;
import tiktoc.follow.service.FollowService;
import tiktoc.follow.util.StpMemberUtil;

import java.util.List;
import java.util.Map;

/**
 * @author huangqiang 2025/5/18 下午12:39
 * @version 1.0
 * @since 1.0
 */
@Slf4j
@RestController
@RequestMapping("/relation")
public class FollowController {


    private final FollowService followService;


    @Autowired
    public FollowController(FollowService followService) {
        this.followService = followService;
    }

    /**
     * 关注用户
     */
    @PostMapping("/follow/{toId}")
    @SentinelResource(value = "followMemberApi", blockHandler = "handleFollowBlock")
    public CommonResult<String> follow(@PathVariable Long toId) {
        Object idObject = StpMemberUtil.getLoginId();
        if (idObject == null) {
            return CommonResult.validateFailed(ResultCode.UNAUTHORIZED);
        }
        Long fromId = Long.parseLong(String.valueOf(idObject));
        if (toId == null) {
            return CommonResult.validateFailed(ResultCode.ILLEGAL_PARAMETER);
        }

        if (fromId.equals(toId)) {
            return CommonResult.validateFailed(ResultCode.FOLLOW_SELF);
        }
        followService.follow(fromId, toId);
        return CommonResult.success();
    }

    /**
     * 取消关注用户
     */
    @DeleteMapping("/unfollow/{toId}")
    @SentinelResource(value = "unfollowMemberApi", blockHandler = "handleUnfollowBlock")
    public CommonResult<String> unFollow(@PathVariable Long toId) {

        Object idObject = StpMemberUtil.getLoginId();
        if (idObject == null) {
            return CommonResult.validateFailed(ResultCode.UNAUTHORIZED);
        }
        Long fromId = Long.parseLong(String.valueOf(idObject));

        if (fromId.equals(toId)) {
            return CommonResult.validateFailed(ResultCode.FOLLOW_SELF);
        }
        followService.unfollow(fromId, toId);
        return CommonResult.success();
    }

    /**
     * 批量查询关注状态
     */
    @PostMapping("/state")
    @SentinelResource(value = "followStateApi", blockHandler = "handleFollowStateBlock")
    public CommonResult<Map<Long, Boolean>> state(@RequestBody List<Long> toIds) {

        Object idObject = StpMemberUtil.getLoginId();
        if (idObject == null) {
            return CommonResult.validateFailed(ResultCode.UNAUTHORIZED);
        }
        Long fromId = Long.parseLong(String.valueOf(idObject));
        if (toIds == null || toIds.isEmpty()) {
            return CommonResult.validateFailed(ResultCode.ILLEGAL_PARAMETER);
        }
        Map<Long, Boolean> states = followService.isFollowingBatch(fromId, toIds);
        return CommonResult.success(states);
    }

    /**
     * 查询关注用户列表
     */
    @GetMapping("/following")
    @SentinelResource(value = "followingStateApi", blockHandler = "handleFollowingStateBlock")
    public CommonResult<List<Long>> following() {
        Object idObject = StpMemberUtil.getLoginId();
        if (idObject == null) {
            return CommonResult.validateFailed(ResultCode.UNAUTHORIZED);
        }
        Long fromId = Long.parseLong(String.valueOf(idObject));
        List<Long> followingIds = followService.following(fromId);
        return CommonResult.success(followingIds);
    }

    /**
     * 查询指定用户的关注用户列表
     */
    @GetMapping("/memberFollowing")
    @SentinelResource(value = "memberFollowingApi", blockHandler = "handleMemberFollowingBlock")
    public CommonResult<List<Long>> memberFollowing(Long memberId) {
        if (memberId == null || memberId == 0) {
            return CommonResult.validateFailed(ResultCode.ILLEGAL_PARAMETER);
        }
        List<Long> followingIds = followService.following(memberId);
        return CommonResult.success(followingIds);
    }

    /**
     * 查询粉丝列表
     */
    @GetMapping("/followed")
    @SentinelResource(value = "followedStateApi", blockHandler = "handleFollowedStateBlock")
    public CommonResult<List<Long>> followed() {
        Object idObject = StpMemberUtil.getLoginId();
        if (idObject == null) {
            return CommonResult.validateFailed(ResultCode.UNAUTHORIZED);
        }
        Long fromId = Long.parseLong(String.valueOf(idObject));
        List<Long> followedIds = followService.followed(fromId);
        return CommonResult.success(followedIds);
    }

    /**
     * 获取关注者数量
     */
    @GetMapping("/followed/count/{id}")
    public CommonResult<Integer> followedCount(@PathVariable Long id) {
        if (id == null) {
            return CommonResult.validateFailed(ResultCode.ILLEGAL_PARAMETER);
        }
        Integer count = followService.followedCount(id);
        return CommonResult.success(count);
    }

    /**
     * 获取关注数量
     */
    @GetMapping("/following/count/{id}")
    public CommonResult<Integer> followingCount(@PathVariable Long id) {
        if (id == null) {
            return CommonResult.validateFailed(ResultCode.ILLEGAL_PARAMETER);
        }
        Integer count = followService.followingCount(id);
        return CommonResult.success(count);
    }

    /**
     * followUserApi 的 Sentinel block handler
     */
    public CommonResult<String> handleFollowBlock(Long toId, BlockException ex) {
        log.warn("API /follow/{} blocked by Sentinel: {}", toId, ex.getClass().getSimpleName(), ex);
        return CommonResult.failed(HttpStatus.TOO_MANY_REQUESTS, ResultCode.FOLLOW_SERVER_BUSY);
    }

    /**
     * unfollowUserApi 的 Sentinel block handler
     */
    public CommonResult<String> handleUnfollowBlock(Long toId, BlockException ex) {
        log.warn("API /unfollow/{} blocked by Sentinel: {}", toId, ex.getClass().getSimpleName(), ex);
        return CommonResult.failed(HttpStatus.TOO_MANY_REQUESTS, ResultCode.UNFOLLOW_SERVER_BUSY);

    }

    /**
     * followStateApi 的 Sentinel block handler
     */
    public CommonResult<String> handleFollowStateBlock(Long toId, BlockException ex) {
        log.warn("API /state/{} blocked by Sentinel: {}", toId, ex.getClass().getSimpleName(), ex);
        return CommonResult.failed(HttpStatus.TOO_MANY_REQUESTS, ResultCode.FOLLOW_STATE_SERVER_BUSY);
    }

    /**
     * followingStateApi 的 Sentinel block handler
     */
    public CommonResult<String> handleFollowingStateBlock(BlockException ex) {
        log.warn("API /following blocked by Sentinel: {}", ex.getClass().getSimpleName(), ex);
        return CommonResult.failed(HttpStatus.TOO_MANY_REQUESTS, ResultCode.FOLLOWING_STATE_SERVER_BUSY);
    }

    /**
     * followedStateApi 的 Sentinel block handler
     */
    public CommonResult<String> handleFollowedStateBlock(BlockException ex) {
        log.warn("API /followed blocked by Sentinel: {}", ex.getClass().getSimpleName(), ex);
        return CommonResult.failed(HttpStatus.TOO_MANY_REQUESTS, ResultCode.FOLLOWED_STATE_SERVER_BUSY);
    }

    /**
     * followedStateApi 的 Sentinel block handler
     */
    public CommonResult<String> handleMemberFollowingBlock(BlockException ex) {
        log.warn("API /memberFollowing blocked by Sentinel: {}", ex.getClass().getSimpleName(), ex);
        return CommonResult.failed(HttpStatus.TOO_MANY_REQUESTS, ResultCode.FOLLOWING_STATE_SERVER_BUSY);
    }
}