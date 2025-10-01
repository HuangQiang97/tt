package tiktoc.common.api;

import tiktoc.common.dto.member.HeartBeatDto;

/**
 * 心跳检查服务入口
 */
public interface HeartBeatService {
    /**
     * 添加心跳定时检查任务。
     */
    void addHeartBeat(HeartBeatDto heartBeatDto);
}