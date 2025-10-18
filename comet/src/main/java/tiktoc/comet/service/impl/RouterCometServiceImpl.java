package tiktoc.comet.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.apache.dubbo.config.annotation.DubboService;
import tiktoc.comet.bucket.MemberBucket;
import tiktoc.comet.service.ChannelManageService;
import tiktoc.comet.service.CometService;
import tiktoc.common.api.RouterCometService;
import tiktoc.common.dto.message.PushMembersReq;
import tiktoc.common.dto.message.RoomCtlReq;

import java.util.concurrent.CompletableFuture;

/**
 * 需要支持路由的comet推送，如成员私信和room控制信令
 *
 * @author huangqiang 2025/5/6 下午5:16
 * @version 1.0
 * @since 1.0
 */
@Slf4j
@DubboService(protocol = "dubbo", parameters = {"nacos.instanceId", "srv-comet-1145141919810"})
public class RouterCometServiceImpl implements RouterCometService {
    private final CometService cometService;
    private final ChannelManageService channelManageService;

    public RouterCometServiceImpl(CometService cometService, ChannelManageService channelManageService) {
        this.cometService = cometService;
        this.channelManageService = channelManageService;
    }

    /**
     * 向指定成员推送消息
     */
    @Override
    public void pushMembers(PushMembersReq req) {
        if (!validatePushMembersRequest(req)) {
            return;
        }

        try {
            log.info("Pushing message to {} members: {}",
                    req.getSubKeys() != null ? req.getSubKeys().size() : 0, req.getMsg());

            MemberBucket[] buckets = cometService.getMemberBuckets();
            if (buckets == null || buckets.length == 0) {
                log.warn("No member buckets available for push");
                return;
            }

            // 并行推送到所有bucket
            CompletableFuture<Void>[] futures = new CompletableFuture[buckets.length];
            for (int i = 0; i < buckets.length; i++) {
                final MemberBucket bucket = buckets[i];
                futures[i] = CompletableFuture.runAsync(() -> {
                    try {
                        bucket.pushMember(req);
                    } catch (Exception e) {
                        log.error("Failed to push to member bucket", e);
                    }
                });
            }

            // 等待所有推送完成
            CompletableFuture.allOf(futures).join();

        } catch (Exception e) {
            log.error("Error during member push", e);
            throw e;
        }
    }

    /**
     * 房间控制信令
     */
    @Override
    public void roomOps(RoomCtlReq roomCtlReq) {
        if (!validateRoomCtlRequest(roomCtlReq)) {
            return;
        }
        try {

            if (channelManageService == null) {
                log.error("ChannelManageService is not available");
                throw new IllegalStateException("ChannelManageService not available");
            }
            channelManageService.channelOps(roomCtlReq);

        } catch (Exception e) {
            log.error("Error during room operation: {}", roomCtlReq, e);
            throw e;
        }
    }

    /**
     * 验证推送成员请求
     */
    private boolean validatePushMembersRequest(PushMembersReq req) {
        if (req == null) {
            log.warn("Received null PushMembersReq");
            return false;
        }

        if (req.getSubKeys() == null || req.getSubKeys().isEmpty()) {
            log.warn("PushMembersReq has null or empty subKeys");
            return false;
        }

        if (req.getMsg() == null || req.getMsg().trim().isEmpty()) {
            log.warn("PushMembersReq has null or empty message");
            return false;
        }

        return true;
    }

    /**
     * 验证房间控制请求
     */
    private boolean validateRoomCtlRequest(RoomCtlReq req) {
        if (req == null) {
            log.warn("Received null RoomCtlReq");
            return false;
        }

        if (req.getType() == null) {
            log.warn("RoomCtlReq has null or empty type");
            return false;
        }

        if (req.getRoom() == null || req.getRoom().trim().isEmpty()) {
            log.warn("RoomCtlReq has null or empty roomId");
            return false;
        }

        return true;
    }

}