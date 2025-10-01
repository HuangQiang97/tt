package tiktoc.mbg.model;

import java.io.Serializable;

public class LmsLeaderboardRule implements Serializable {
    private Long id;

    private static final long serialVersionUID = 1L;
    private Long giftId;
    private String rankDimension;
    private Integer value;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getGiftId() {
        return giftId;
    }

    public void setGiftId(Long giftId) {
        this.giftId = giftId;
    }

    public String getRankDimension() {
        return rankDimension;
    }

    public void setRankDimension(String rankDimension) {
        this.rankDimension = rankDimension;
    }

    public Integer getValue() {
        return value;
    }

    public void setValue(Integer value) {
        this.value = value;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append(getClass().getSimpleName());
        sb.append(" [");
        sb.append("Hash = ").append(hashCode());
        sb.append(", id=").append(id);
        sb.append(", giftId=").append(giftId);
        sb.append(", rankDimension=").append(rankDimension);
        sb.append(", value=").append(value);
        sb.append(", serialVersionUID=").append(serialVersionUID);
        sb.append("]");
        return sb.toString();
    }
}