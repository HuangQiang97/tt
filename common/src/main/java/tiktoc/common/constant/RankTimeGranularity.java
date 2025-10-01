package tiktoc.common.constant;

/**
 * 榜单时间粒度
 */
public enum RankTimeGranularity {
    // 全部时间
    ALL_TIME(),
    // 日
    DAILY(),
    // 周
    WEEKLY(),
    // 月
    MONTHLY(),
    // 场次
    SESSION(),

    RankTimeGranularity() {
    }
}
