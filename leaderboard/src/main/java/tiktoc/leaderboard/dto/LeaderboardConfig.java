package tiktoc.leaderboard.dto;


import lombok.Data;
import tiktoc.common.constant.RankDimension;
import tiktoc.common.constant.RankEntry;
import tiktoc.common.constant.RankTimeGranularity;
import tiktoc.common.constant.RankTriggerEvent;

import java.io.Serial;
import java.io.Serializable;
import java.util.Set;

/**
 * 榜单配置
 */
@Data
public class LeaderboardConfig implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    private Long id;
    private String rankId;
    private String rankName;
    // 榜单成员类型=用户/主播
    private RankEntry entityType;
    // 触发事件=礼物/SC/弹幕
    private Set<RankTriggerEvent> triggerEvents;
    // 子榜单扩展字段=全区/分区/主播
    private RankDimension dimensionKey;
    // 扩展时间粒度=日/周/月/全部时间
    private Set<RankTimeGranularity> timeGranularity;

}