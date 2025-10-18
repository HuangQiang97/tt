package tiktoc.comet.channel;

import io.netty.channel.Channel;
import lombok.extern.slf4j.Slf4j;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * live/video room用户连接
 */
@Slf4j
public class RoomMessageChannel extends MessageChannel {
    // 时间差阈值，用户观看时刻在发送时刻的前N秒内
    private static final int PUSH_THRESHOLD_SECONDS = 10;
    // video连接正在观看时点，单位秒
    private final AtomicInteger watchAt;

    public RoomMessageChannel(String memberId, String platformKey, Channel nettyChannel) {
        super(memberId, platformKey, nettyChannel);
        this.watchAt = new AtomicInteger(0);
    }

    /**
     * 是否需要向该channel推送消息
     * 用户观看时刻在发送时刻的前10秒内
     */
    public boolean needPush(int sendAt) {
        int currentWatchAt = watchAt.get();
        int aheadTime = sendAt - currentWatchAt;
        boolean shouldPush = aheadTime >= 0 && aheadTime < PUSH_THRESHOLD_SECONDS;

        if (log.isDebugEnabled()) {
            log.debug("Member {}-{} watch time: {}, send time: {}, ahead: {}s, should push: {}",
                    getMemberId(), getPlatformKey(), currentWatchAt, sendAt, aheadTime, shouldPush);
        }

        return shouldPush;
    }

    /**
     * 通过netty心跳上报更新watchAt
     */
    public void updateWatchTime(int newWatchAt) {
        int oldWatchAt = this.watchAt.getAndSet(newWatchAt);
        if (log.isDebugEnabled() && oldWatchAt != newWatchAt) {
            log.debug("Updated watch time for member {}-{}: {} -> {}",
                    getMemberId(), getPlatformKey(), oldWatchAt, newWatchAt);
        }
    }

    /**
     * 获取当前观看时间
     */
    public int getCurrentWatchTime() {
        return watchAt.get();
    }

    /**
     * 原子性地更新观看时间，只有当新时间大于当前时间时才更新
     */
    public boolean updateWatchTimeIfGreater(int newWatchAt) {
        return watchAt.updateAndGet(current -> Math.max(current, newWatchAt)) == newWatchAt;
    }

    // equals、hashCode只使用不变字段
    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) return false;
        return super.equals(o);
    }

    @Override
    public int hashCode() {
        return super.hashCode();
    }

    @Override
    public String toString() {
        return String.format("RoomMessageChannel{memberId='%s', platformKey='%s', ipAddress='%s', active=%s, watchAt=%d}",
                getMemberId(), getPlatformKey(), getIPAddress(), isActive(), watchAt.get());
    }
}
