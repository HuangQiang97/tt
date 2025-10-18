package tiktoc.message.controller;

import com.alibaba.csp.sentinel.annotation.SentinelResource;
import com.alibaba.csp.sentinel.slots.block.BlockException;
import lombok.extern.slf4j.Slf4j;
import org.apache.logging.log4j.util.Strings;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import tiktoc.common.constant.AuthCacheKey;
import tiktoc.common.constant.PushMessageType;
import tiktoc.common.constant.ResultCode;
import tiktoc.common.dto.common.CommonResult;
import tiktoc.common.dto.member.MemberDto;
import tiktoc.common.dto.message.BulletMessageVo;
import tiktoc.common.dto.message.PushMessageReq;
import tiktoc.common.dto.message.RoomCtlReq;
import tiktoc.common.exception.ApiException;
import tiktoc.message.service.PullVideoMessageService;
import tiktoc.message.service.impl.PushMessageServiceImpl;
import tiktoc.message.util.StpMemberUtil;

import java.util.List;

/**
 * 用户发送和接受消息接口
 *
 * @author huangqiang 2025/4/23 下午4:04
 * @version 1.0
 * @since 1.0
 */
@Slf4j
@RestController
@RequestMapping("/msg")
public class MessageController {
    PushMessageServiceImpl pushMessageServiceImpl;
    PullVideoMessageService pullVideoMessageService;

    @Autowired
    public MessageController(PushMessageServiceImpl pushMessageServiceImpl, PullVideoMessageService pullVideoMessageService) {
        this.pushMessageServiceImpl = pushMessageServiceImpl;
        this.pullVideoMessageService = pullVideoMessageService;
    }

    @PostMapping("/video")
    @SentinelResource(value = "pushVideoRoomApi", blockHandler = "handlePushVideoRoomBlock")
    public CommonResult<Boolean> pushVideoRoom(@RequestBody PushMessageReq payload) {
        Object idObject = StpMemberUtil.getLoginId();
        if (idObject == null) {
            return CommonResult.validateFailed(ResultCode.UNAUTHORIZED);
        }
        Long memberId = Long.parseLong(String.valueOf(idObject));
        payload.setMemberId(memberId);
        if (!payload.getType().equals(PushMessageType.PUSH_MSG_VIDEO_ROOM)
                || payload.getRoom() == null
                || payload.getMessageAt() == null
                || Strings.isBlank(payload.getMsg())) {
            log.error("pushVideoRoom failed, payload is invalid: {}", payload);
            return CommonResult.validateFailed(ResultCode.ILLEGAL_PARAMETER);
        }
        pushMessageServiceImpl.pushVideoRoom(payload);
        return CommonResult.success(true);
    }

    @PostMapping("/live")
    @SentinelResource(value = "pushLiveRoomApi", blockHandler = "handlePushLiveRoomBlock")
    public CommonResult<Boolean> pushLiveRoom(@RequestBody PushMessageReq payload) {
        Object idObject = StpMemberUtil.getLoginId();
        if (idObject == null) {
            return CommonResult.validateFailed(ResultCode.UNAUTHORIZED);
        }
        if (!payload.getType().equals(PushMessageType.PUSH_MSG_LIVE_ROOM)
                || payload.getRoom() == null
                || Strings.isBlank(payload.getMsg())
        ) {
            log.error("pushLiveRoom failed, payload is invalid: {}", payload);
            return CommonResult.validateFailed(ResultCode.ILLEGAL_PARAMETER);
        }

        pushMessageServiceImpl.pushLiveRoom(payload);
        return CommonResult.success(true);
    }

    @PostMapping("/member")
    @SentinelResource(value = "pushMembersApi", blockHandler = "handlePushMembersBlock")
    public CommonResult<Boolean> pushMembers(@RequestBody PushMessageReq payload) {
        Object idObject = StpMemberUtil.getLoginId();
        if (idObject == null) {
            return CommonResult.validateFailed(ResultCode.UNAUTHORIZED);
        }
        Long memberId = Long.parseLong(String.valueOf(idObject));
        payload.setMemberId(memberId);
        if (!payload.getType().equals(PushMessageType.PUSH_MSG_PRIVATE)
                || payload.getRecipients() == null || payload.getRecipients().isEmpty()
                || Strings.isBlank(payload.getMsg())
        ) {
            log.error("pushMembers failed, payload is invalid: {}", payload);
            return CommonResult.validateFailed(ResultCode.ILLEGAL_PARAMETER);
        }
        pushMessageServiceImpl.pushMembers(payload);
        return CommonResult.success(true);
    }

    @PostMapping("/broadcast")
    @SentinelResource(value = "broadcastApi", blockHandler = "handleBroadcastBlock")
    public CommonResult<Boolean> broadcast(@RequestBody PushMessageReq payload) {
        Object idObject = StpMemberUtil.getLoginId();
        if (idObject == null) {
            return CommonResult.validateFailed(ResultCode.UNAUTHORIZED);
        }
        if (!payload.getType().equals(PushMessageType.PUSH_MSG_BROADCAST)
                || Strings.isBlank(payload.getMsg())
                || payload.getSpeed() == null) {
            log.error("broadcast failed, payload is invalid: {}", payload);
            return CommonResult.validateFailed(ResultCode.ILLEGAL_PARAMETER);
        }
        pushMessageServiceImpl.broadcast(payload);
        return CommonResult.success(true);
    }


    @GetMapping("/video")
    @SentinelResource(value = "getMessagesAtApi", blockHandler = "handleGetMessagesAtBlock")
    public CommonResult<List<BulletMessageVo>> getMessagesAt(@RequestParam Long videoId, @RequestParam Integer messageAt) {
        if (videoId == null || videoId <= 0 || messageAt == null || messageAt < 0) {
            log.error("pullMessagesByVideoAndTime failed, videoId/messageAt is invalid: {}/{}", videoId, messageAt);
            return CommonResult.validateFailed(ResultCode.ILLEGAL_PARAMETER);
        }

        List<BulletMessageVo> messages = pullVideoMessageService.getMessagesAt(videoId, messageAt);
        return CommonResult.success(messages);
    }

    @PostMapping("/ctl")
    @SentinelResource(value = "roomCtlApi", blockHandler = "handleRoomCtlBlock")
    public CommonResult<Boolean> roomCtl(@RequestBody RoomCtlReq ctlReq) {
        if (ctlReq == null) {
            log.error("roomCtl failed, ctlReq is null");
            return CommonResult.validateFailed(ResultCode.ILLEGAL_PARAMETER);
        }
        if (ctlReq.getType() == null || ctlReq.getOps() == null || ctlReq.getRoom() == null) {
            log.error("roomCtl failed, ctlReq is invalid: {}/{}/{}", ctlReq.getType(), ctlReq.getOps(), ctlReq.getRoom());
            return CommonResult.validateFailed(ResultCode.ILLEGAL_PARAMETER);
        }
        Object memberObject = StpMemberUtil.getSession().get(AuthCacheKey.STP_MEMBER_INFO);
        if (!(memberObject instanceof MemberDto dto)) {
            throw new ApiException(ResultCode.UNAUTHORIZED);
        }
        pushMessageServiceImpl.roomCtl(ctlReq, dto);
        return CommonResult.success(true);
    }

    /**
     * pushVideoRoomApi 的 Sentinel block handler
     */
    public CommonResult<Boolean> handlePushVideoRoomBlock(PushMessageReq payload, BlockException ex) {
        log.warn("API /msg/video blocked by Sentinel: {}{}{}", ex.getClass().getSimpleName(), ex, payload);
        return CommonResult.failed(HttpStatus.TOO_MANY_REQUESTS, ResultCode.FOLLOW_SERVER_BUSY);
    }

    /**
     * pushLiveRoomApi 的 Sentinel block handler
     */
    public CommonResult<Boolean> handlePushLiveRoomBlock(PushMessageReq payload, BlockException ex) {
        log.warn("API /msg/live blocked by Sentinel: {}{}{}", ex.getClass().getSimpleName(), ex, payload);
        return CommonResult.failed(HttpStatus.TOO_MANY_REQUESTS, ResultCode.FOLLOW_SERVER_BUSY);
    }

    /**
     * pushMembersApi 的 Sentinel block handler
     */
    public CommonResult<Boolean> handlePushMembersBlock(PushMessageReq payload, BlockException ex) {
        log.warn("API /msg/member blocked by Sentinel: {}{}{}", ex.getClass().getSimpleName(), ex, payload);
        return CommonResult.failed(HttpStatus.TOO_MANY_REQUESTS, ResultCode.FOLLOW_SERVER_BUSY);
    }

    /**
     * broadcastApi 的 Sentinel block handler
     */
    public CommonResult<Boolean> handleBroadcastBlock(PushMessageReq payload, BlockException ex) {
        log.warn("API /msg/broadcast blocked by Sentinel: {}{}{}", ex.getClass().getSimpleName(), ex, payload);
        return CommonResult.failed(HttpStatus.TOO_MANY_REQUESTS, ResultCode.FOLLOW_SERVER_BUSY);
    }

    /**
     * getMessagesAtApi 的 Sentinel block handler
     */
    public CommonResult<List<BulletMessageVo>> handleGetMessagesAtBlock(Long videoId, Integer messageAt, BlockException ex) {
        log.warn("API /msg/video GET blocked by Sentinel, videoId: {}, messageAt: {}, exception: {}",
                videoId, messageAt, ex.getClass().getSimpleName(), ex);
        return CommonResult.failed(HttpStatus.TOO_MANY_REQUESTS, ResultCode.FOLLOW_SERVER_BUSY);
    }

    /**
     * roomCtl 的 Sentinel block handler
     */
    public CommonResult<Boolean> handleRoomCtlBlock(PushMessageReq payload, BlockException ex) {
        log.warn("API /msg/roomCtl blocked by Sentinel: {}{}{}", ex.getClass().getSimpleName(), ex, payload);
        return CommonResult.failed(HttpStatus.TOO_MANY_REQUESTS, ResultCode.FOLLOW_SERVER_BUSY);
    }
}