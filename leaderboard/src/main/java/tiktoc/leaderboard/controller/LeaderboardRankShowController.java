package tiktoc.leaderboard.controller;

import com.alibaba.csp.sentinel.annotation.SentinelResource;
import com.alibaba.csp.sentinel.slots.block.BlockException;
import lombok.extern.slf4j.Slf4j;
import org.apache.logging.log4j.util.Strings;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tiktoc.common.constant.ResultCode;
import tiktoc.common.dto.common.CommonResult;
import tiktoc.common.dto.leaderboard.LeaderboardMemberVo;
import tiktoc.leaderboard.service.RankShowService;
import tiktoc.leaderboard.util.StpMemberUtil;

import java.util.List;

/**
 * 榜单展示相关接口，展示榜单top成员，以及查询当前用户排名
 */
@Slf4j
@RestController
@RequestMapping("/leaderboard")
public class LeaderboardRankShowController {

    private final RankShowService showService;

    @Autowired
    public LeaderboardRankShowController(RankShowService showService) {
        this.showService = showService;
    }

    /**
     * 获取指定榜单的top成员
     */
    @GetMapping("/leader")
    @SentinelResource(value = "leaderApi", blockHandler = "handleLeaderBlock")
    public CommonResult<List<LeaderboardMemberVo>> leader(String rankId, String subKey) {
        if (Strings.isBlank(rankId) || Strings.isBlank(subKey)) {
            return CommonResult.validateFailed(ResultCode.ILLEGAL_PARAMETER);
        }
        return CommonResult.success(showService.topLeader(rankId, subKey));
    }

    /**
     * 获取当前用户在指定榜单上前后用户
     */
    @GetMapping("/selfRank")
    @SentinelResource(value = "selfRankApi", blockHandler = "handleSelfRankBlock")
    public CommonResult<List<LeaderboardMemberVo>> selfRank(String rankId, String subKey) {
        Object idObject = StpMemberUtil.getLoginId();
        if (idObject == null) {
            return CommonResult.validateFailed(ResultCode.UNAUTHORIZED);
        }
        Long memberId = Long.parseLong(String.valueOf(idObject));
        if (Strings.isBlank(rankId) || Strings.isBlank(subKey)) {
            return CommonResult.validateFailed(ResultCode.ILLEGAL_PARAMETER);
        }
        return CommonResult.success(showService.selfRank(memberId, rankId, subKey));
    }

    /**
     * 获取当前用户在指定榜单上前后用户
     */
    @GetMapping("/selfAppropriateRank")
    @SentinelResource(value = "selfAppropriateRankApi", blockHandler = "handleSelfAppropriateRankBlock")
    public CommonResult<String> selfAppropriateRank(String rankId, String subKey) {
        Object idObject = StpMemberUtil.getLoginId();
        if (idObject == null) {
            return CommonResult.validateFailed(ResultCode.UNAUTHORIZED);
        }
        Long memberId = Long.parseLong(String.valueOf(idObject));
        if (Strings.isBlank(rankId) || Strings.isBlank(subKey)) {
            return CommonResult.validateFailed(ResultCode.ILLEGAL_PARAMETER);
        }
        return CommonResult.success(showService.selfAppropriateRank(memberId, rankId, subKey));
    }

    /**
     * handleLeaderBlock 的 Sentinel block handler
     */
    public CommonResult<String> handleLeaderBlock(Long toId, BlockException ex) {
        log.warn("API /follow/{} blocked by Sentinel: {}", toId, ex.getClass().getSimpleName(), ex);
        return CommonResult.failed(HttpStatus.TOO_MANY_REQUESTS, ResultCode.FOLLOW_SERVER_BUSY);
    }

    /**
     * handleLeaderBlock 的 Sentinel block handler
     */
    public CommonResult<String> handleSelfRankBlock(Long toId, BlockException ex) {
        log.warn("API /unfollow/{} blocked by Sentinel: {}", toId, ex.getClass().getSimpleName(), ex);
        return CommonResult.failed(HttpStatus.TOO_MANY_REQUESTS, ResultCode.UNFOLLOW_SERVER_BUSY);

    }

    /**
     * handleLeaderBlock 的 Sentinel block handler
     */
    public CommonResult<String> handleSelfAppropriateRankBlock(Long toId, BlockException ex) {
        log.warn("API /unfollow/{} blocked by Sentinel: {}", toId, ex.getClass().getSimpleName(), ex);
        return CommonResult.failed(HttpStatus.TOO_MANY_REQUESTS, ResultCode.UNFOLLOW_SERVER_BUSY);

    }
}
