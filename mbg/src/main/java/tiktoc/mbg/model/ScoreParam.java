package tiktoc.mbg.model;

import lombok.Getter;

import java.io.Serializable;

/**
 * 批量积分增量参数，用于批量 UPSERT
 */
@Getter
public class ScoreParam implements Serializable {
    private Long entityId;
    private Double score;

    public ScoreParam() {
    }

    public ScoreParam(Long entityId, Double score) {
        this.entityId = entityId;
        this.score = score;
    }

    public void setEntityId(Long entityId) {
        this.entityId = entityId;
    }

    public void setScore(Double score) {
        this.score = score;
    }
}
