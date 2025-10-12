package tiktoc.mbg.model;

import java.io.Serializable;

/**
 * 批量积分增量参数，用于批量 UPSERT
 */
public class ScoreIncrementParam implements Serializable {
    private Long entityId;
    private Double scoreIncrement; // 使用 Long 避免溢出

    public ScoreIncrementParam() {
    }

    public ScoreIncrementParam(Long entityId, Double scoreIncrement) {
        this.entityId = entityId;
        this.scoreIncrement = scoreIncrement;
    }

    public Long getEntityId() {
        return entityId;
    }

    public void setEntityId(Long entityId) {
        this.entityId = entityId;
    }

    public Double getScoreIncrement() {
        return scoreIncrement;
    }

    public void setScoreIncrement(Double scoreIncrement) {
        this.scoreIncrement = scoreIncrement;
    }
}
