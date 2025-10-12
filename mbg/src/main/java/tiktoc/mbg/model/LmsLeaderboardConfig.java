package tiktoc.mbg.model;

import io.swagger.v3.oas.annotations.media.Schema;

import java.io.Serializable;
import java.util.Date;

public class LmsLeaderboardConfig implements Serializable {
    @Schema(title = "主键ID")
    private Long id;

    @Schema(title = "榜单业务唯一标识")
    private String rankId;

    @Schema(title = "榜单可读名称")
    private String rankName;

    @Schema(title = "榜单状态, 1:启用, 0:禁用")
    private Boolean status;

    @Schema(title = "触发榜单更新的事件类型列表")
    private String triggerEvents;

    @Schema(title = "榜单统计主体类型")
    private String entityType;

    @Schema(title = "构成子榜单的维度键列表")
    private String dimensionKeys;

    @Schema(title = "时间粒度列表")
    private String timeGranularities;

    @Schema(title = "创建时间")
    private Date createTime;

    @Schema(title = "最后更新时间")
    private Date updateTime;

    private static final long serialVersionUID = 1L;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getRankId() {
        return rankId;
    }

    public void setRankId(String rankId) {
        this.rankId = rankId;
    }

    public String getRankName() {
        return rankName;
    }

    public void setRankName(String rankName) {
        this.rankName = rankName;
    }

    public Boolean getStatus() {
        return status;
    }

    public void setStatus(Boolean status) {
        this.status = status;
    }

    public String getTriggerEvents() {
        return triggerEvents;
    }

    public void setTriggerEvents(String triggerEvents) {
        this.triggerEvents = triggerEvents;
    }

    public String getEntityType() {
        return entityType;
    }

    public void setEntityType(String entityType) {
        this.entityType = entityType;
    }

    public String getDimensionKeys() {
        return dimensionKeys;
    }

    public void setDimensionKeys(String dimensionKeys) {
        this.dimensionKeys = dimensionKeys;
    }

    public String getTimeGranularities() {
        return timeGranularities;
    }

    public void setTimeGranularities(String timeGranularities) {
        this.timeGranularities = timeGranularities;
    }

    public Date getCreateTime() {
        return createTime;
    }

    public void setCreateTime(Date createTime) {
        this.createTime = createTime;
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
        sb.append(", id=").append(id);
        sb.append(", rankId=").append(rankId);
        sb.append(", rankName=").append(rankName);
        sb.append(", status=").append(status);
        sb.append(", triggerEvents=").append(triggerEvents);
        sb.append(", entityType=").append(entityType);
        sb.append(", dimensionKeys=").append(dimensionKeys);
        sb.append(", timeGranularities=").append(timeGranularities);
        sb.append(", createTime=").append(createTime);
        sb.append(", updateTime=").append(updateTime);
        sb.append(", serialVersionUID=").append(serialVersionUID);
        sb.append("]");
        return sb.toString();
    }
}