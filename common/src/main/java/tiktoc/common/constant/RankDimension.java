package tiktoc.common.constant;

/**
 * 子榜单扩展维度
 */
public enum RankDimension {
    // 全区榜单，无扩展维度
    OVERALL(),
    // 分区榜单扩展维度
    PARTITION(),
    // 主播榜单扩展维度
    BROADCASTER();

    RankDimension() {
    }
}
