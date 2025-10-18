package tiktoc.comet.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.apache.dubbo.config.annotation.DubboService;
import tiktoc.comet.bucket.LiveRoomBucket;
import tiktoc.comet.bucket.MemberBucket;
import tiktoc.comet.bucket.VideoRoomBucket;
import tiktoc.comet.service.CometService;
import tiktoc.common.api.BroadcastCometService;
import tiktoc.common.dto.message.BatchBroadcastLiveRoomReq;
import tiktoc.common.dto.message.BatchBroadcastVideoRoomReq;
import tiktoc.common.dto.message.BroadcastReq;
import tiktoc.common.util.BrotilUtil;

import java.io.IOException;
import java.util.concurrent.CompletableFuture;

/**
 * 广播服务
 * 用于向video-room，live-room和全体用户广播消息
 *
 * @author huangqiang 2025/4/26 下午9:41
 * @version 1.0
 * @since 1.0
 */
@Slf4j
@DubboService(protocol = "dubbo")
public class BroadcastCometServiceImpl implements BroadcastCometService {

    private final CometService cometService;

    public BroadcastCometServiceImpl(CometService cometService) {
        this.cometService = cometService;
    }

    /**
     * 向指定video-room广播消息
     */
    @Override
    public void broadcastVideoRoom(byte[] req) throws IOException {
        if (req == null || req.length == 0) {
            log.warn("Received null or empty video room broadcast request");
            return;
        }


        try {
            BatchBroadcastVideoRoomReq payload = BrotilUtil.decompress(req, BatchBroadcastVideoRoomReq.class);
            if (payload == null) {
                log.warn("Failed to decompress video room broadcast payload");
                return;
            }


            VideoRoomBucket[] buckets = cometService.getVideoRoomBuckets();
            if (buckets == null || buckets.length == 0) {
                log.warn("No video room buckets available for broadcast");
                return;
            }

            // 并行广播到所有bucket
            CompletableFuture<Void>[] futures = new CompletableFuture[buckets.length];
            for (int i = 0; i < buckets.length; i++) {
                final VideoRoomBucket bucket = buckets[i];
                futures[i] = CompletableFuture.runAsync(() -> {
                    try {
                        bucket.broadcastRoom(payload);
                    } catch (Exception e) {
                        log.error("Failed to broadcast to video room bucket", e);
                    }
                });
            }

            // 等待所有广播完成
            CompletableFuture.allOf(futures).join();


        } catch (Exception e) {
            log.error("Error during video room broadcast", e);
            throw e;
        }
    }

    /**
     * 向指定live-room广播消息
     */
    @Override
    public void broadcastLiveRoom(byte[] req) throws IOException {
        if (req == null || req.length == 0) {
            log.warn("Received null or empty live room broadcast request");
            return;
        }

        try {
            BatchBroadcastLiveRoomReq payload = BrotilUtil.decompress(req, BatchBroadcastLiveRoomReq.class);
            if (payload == null) {
                log.warn("Failed to decompress live room broadcast payload");
                return;
            }

            LiveRoomBucket[] buckets = cometService.getLiveRoomBuckets();
            if (buckets == null || buckets.length == 0) {
                log.warn("No live room buckets available for broadcast");
                return;
            }

            // 并行广播到所有bucket
            CompletableFuture<Void>[] futures = new CompletableFuture[buckets.length];
            for (int i = 0; i < buckets.length; i++) {
                final LiveRoomBucket bucket = buckets[i];
                futures[i] = CompletableFuture.runAsync(() -> {
                    try {
                        bucket.broadcastRoom(payload);
                    } catch (Exception e) {
                        log.error("Failed to broadcast to live room bucket", e);
                    }
                });
            }

            // 等待所有广播完成
            CompletableFuture.allOf(futures).join();

        } catch (Exception e) {
            log.error("Error during live room broadcast", e);
            throw e;
        }
    }

    /**
     * 向所有用户广播消息
     */
    @Override
    public void broadcast(BroadcastReq req) {
        if (req == null || req.getMsg() == null || req.getMsg().trim().isEmpty()) {
            log.warn("Received null or empty global broadcast request");
            return;
        }

        try {

            MemberBucket[] buckets = cometService.getMemberBuckets();
            if (buckets == null || buckets.length == 0) {
                log.warn("No member buckets available for broadcast");
                return;
            }

            // 并行广播到所有bucket
            CompletableFuture<Void>[] futures = new CompletableFuture[buckets.length];
            for (int i = 0; i < buckets.length; i++) {
                final MemberBucket bucket = buckets[i];
                futures[i] = CompletableFuture.runAsync(() -> {
                    try {
                        bucket.broadcast(req);
                    } catch (Exception e) {
                        log.error("Failed to broadcast to member bucket", e);
                    }
                });
            }

            // 等待所有广播完成
            CompletableFuture.allOf(futures).join();

        } catch (Exception e) {
            log.error("Error during global broadcast", e);
            throw e;
        }
    }
}