package tiktoc.leaderboard.service;


/**
 * 聚合服务
 */
public interface AggregateService {
    /**
     * 聚合top成员
     */
    void aggregateLeader();

    /**
     * 聚合分位成员数
     */
    void aggregateQuantile();
}
