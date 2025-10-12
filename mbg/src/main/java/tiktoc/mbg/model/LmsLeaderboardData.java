package tiktoc.mbg.model;

import io.swagger.v3.oas.annotations.media.Schema;

import java.io.Serializable;
import java.util.Date;

public class LmsLeaderboardData implements Serializable {
    @Schema(title = "榜单业务唯一标识，leaderboard_config.rank_id")
    private String rankId;

    @Schema(title = "子榜单唯一键, 由维度和时间拼接而成")
    private String subRankKey;

    @Schema(title = "上榜实体ID")
    private Long entityId;

    @Schema(title = "当前总积分")
    private Double score;

    @Schema(title = "排名快照")
    private Integer rank;

    @Schema(title = "更新时间")
    private Date updateTime;

    private static final long serialVersionUID = 1L;

    public String getRankId() {
        return rankId;
    }

    public void setRankId(String rankId) {
        this.rankId = rankId;
    }

    public String getSubRankKey() {
        return subRankKey;
    }

    public void setSubRankKey(String subRankKey) {
        this.subRankKey = subRankKey;
    }

    public Long getEntityId() {
        return entityId;
    }

    public void setEntityId(Long entityId) {
        this.entityId = entityId;
    }

    public Double getScore() {
        return score;
    }

    public void setScore(Double score) {
        this.score = score;
    }

    public Integer getRank() {
        return rank;
    }

    public void setRank(Integer rank) {
        this.rank = rank;
    }

    public Date getUpdateTime() {
        return updateTime;
    }

    public void setUpdateTime(Date updateTime) {
        this.updateTime = updateTime;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append(getClass().getSimpleName());
        sb.append(" [");
        sb.append("Hash = ").append(hashCode());
        sb.append(", rankId=").append(rankId);
        sb.append(", subRankKey=").append(subRankKey);
        sb.append(", entityId=").append(entityId);
        sb.append(", score=").append(score);
        sb.append(", rank=").append(rank);
        sb.append(", updateTime=").append(updateTime);
        sb.append(", serialVersionUID=").append(serialVersionUID);
        sb.append("]");
        return sb.toString();
    }
}