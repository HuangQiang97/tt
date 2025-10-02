package tiktoc.mbg.model;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public class LmsLeaderboardConfigExample {
    protected String orderByClause;

    protected boolean distinct;

    protected List<Criteria> oredCriteria;

    public LmsLeaderboardConfigExample() {
        oredCriteria = new ArrayList<>();
    }

    public void setOrderByClause(String orderByClause) {
        this.orderByClause = orderByClause;
    }

    public String getOrderByClause() {
        return orderByClause;
    }

    public void setDistinct(boolean distinct) {
        this.distinct = distinct;
    }

    public boolean isDistinct() {
        return distinct;
    }

    public List<Criteria> getOredCriteria() {
        return oredCriteria;
    }

    public void or(Criteria criteria) {
        oredCriteria.add(criteria);
    }

    public Criteria or() {
        Criteria criteria = createCriteriaInternal();
        oredCriteria.add(criteria);
        return criteria;
    }

    public Criteria createCriteria() {
        Criteria criteria = createCriteriaInternal();
        if (oredCriteria.size() == 0) {
            oredCriteria.add(criteria);
        }
        return criteria;
    }

    protected Criteria createCriteriaInternal() {
        Criteria criteria = new Criteria();
        return criteria;
    }

    public void clear() {
        oredCriteria.clear();
        orderByClause = null;
        distinct = false;
    }

    protected abstract static class GeneratedCriteria {
        protected List<Criterion> criteria;

        protected GeneratedCriteria() {
            super();
            criteria = new ArrayList<>();
        }

        public boolean isValid() {
            return criteria.size() > 0;
        }

        public List<Criterion> getAllCriteria() {
            return criteria;
        }

        public List<Criterion> getCriteria() {
            return criteria;
        }

        protected void addCriterion(String condition) {
            if (condition == null) {
                throw new RuntimeException("Value for condition cannot be null");
            }
            criteria.add(new Criterion(condition));
        }

        protected void addCriterion(String condition, Object value, String property) {
            if (value == null) {
                throw new RuntimeException("Value for " + property + " cannot be null");
            }
            criteria.add(new Criterion(condition, value));
        }

        protected void addCriterion(String condition, Object value1, Object value2, String property) {
            if (value1 == null || value2 == null) {
                throw new RuntimeException("Between values for " + property + " cannot be null");
            }
            criteria.add(new Criterion(condition, value1, value2));
        }

        public Criteria andIdIsNull() {
            addCriterion("id is null");
            return (Criteria) this;
        }

        public Criteria andIdIsNotNull() {
            addCriterion("id is not null");
            return (Criteria) this;
        }

        public Criteria andIdEqualTo(Long value) {
            addCriterion("id =", value, "id");
            return (Criteria) this;
        }

        public Criteria andIdNotEqualTo(Long value) {
            addCriterion("id <>", value, "id");
            return (Criteria) this;
        }

        public Criteria andIdGreaterThan(Long value) {
            addCriterion("id >", value, "id");
            return (Criteria) this;
        }

        public Criteria andIdGreaterThanOrEqualTo(Long value) {
            addCriterion("id >=", value, "id");
            return (Criteria) this;
        }

        public Criteria andIdLessThan(Long value) {
            addCriterion("id <", value, "id");
            return (Criteria) this;
        }

        public Criteria andIdLessThanOrEqualTo(Long value) {
            addCriterion("id <=", value, "id");
            return (Criteria) this;
        }

        public Criteria andIdIn(List<Long> values) {
            addCriterion("id in", values, "id");
            return (Criteria) this;
        }

        public Criteria andIdNotIn(List<Long> values) {
            addCriterion("id not in", values, "id");
            return (Criteria) this;
        }

        public Criteria andIdBetween(Long value1, Long value2) {
            addCriterion("id between", value1, value2, "id");
            return (Criteria) this;
        }

        public Criteria andIdNotBetween(Long value1, Long value2) {
            addCriterion("id not between", value1, value2, "id");
            return (Criteria) this;
        }

        public Criteria andRankIdIsNull() {
            addCriterion("rank_id is null");
            return (Criteria) this;
        }

        public Criteria andRankIdIsNotNull() {
            addCriterion("rank_id is not null");
            return (Criteria) this;
        }

        public Criteria andRankIdEqualTo(String value) {
            addCriterion("rank_id =", value, "rankId");
            return (Criteria) this;
        }

        public Criteria andRankIdNotEqualTo(String value) {
            addCriterion("rank_id <>", value, "rankId");
            return (Criteria) this;
        }

        public Criteria andRankIdGreaterThan(String value) {
            addCriterion("rank_id >", value, "rankId");
            return (Criteria) this;
        }

        public Criteria andRankIdGreaterThanOrEqualTo(String value) {
            addCriterion("rank_id >=", value, "rankId");
            return (Criteria) this;
        }

        public Criteria andRankIdLessThan(String value) {
            addCriterion("rank_id <", value, "rankId");
            return (Criteria) this;
        }

        public Criteria andRankIdLessThanOrEqualTo(String value) {
            addCriterion("rank_id <=", value, "rankId");
            return (Criteria) this;
        }

        public Criteria andRankIdLike(String value) {
            addCriterion("rank_id like", value, "rankId");
            return (Criteria) this;
        }

        public Criteria andRankIdNotLike(String value) {
            addCriterion("rank_id not like", value, "rankId");
            return (Criteria) this;
        }

        public Criteria andRankIdIn(List<String> values) {
            addCriterion("rank_id in", values, "rankId");
            return (Criteria) this;
        }

        public Criteria andRankIdNotIn(List<String> values) {
            addCriterion("rank_id not in", values, "rankId");
            return (Criteria) this;
        }

        public Criteria andRankIdBetween(String value1, String value2) {
            addCriterion("rank_id between", value1, value2, "rankId");
            return (Criteria) this;
        }

        public Criteria andRankIdNotBetween(String value1, String value2) {
            addCriterion("rank_id not between", value1, value2, "rankId");
            return (Criteria) this;
        }

        public Criteria andRankNameIsNull() {
            addCriterion("rank_name is null");
            return (Criteria) this;
        }

        public Criteria andRankNameIsNotNull() {
            addCriterion("rank_name is not null");
            return (Criteria) this;
        }

        public Criteria andRankNameEqualTo(String value) {
            addCriterion("rank_name =", value, "rankName");
            return (Criteria) this;
        }

        public Criteria andRankNameNotEqualTo(String value) {
            addCriterion("rank_name <>", value, "rankName");
            return (Criteria) this;
        }

        public Criteria andRankNameGreaterThan(String value) {
            addCriterion("rank_name >", value, "rankName");
            return (Criteria) this;
        }

        public Criteria andRankNameGreaterThanOrEqualTo(String value) {
            addCriterion("rank_name >=", value, "rankName");
            return (Criteria) this;
        }

        public Criteria andRankNameLessThan(String value) {
            addCriterion("rank_name <", value, "rankName");
            return (Criteria) this;
        }

        public Criteria andRankNameLessThanOrEqualTo(String value) {
            addCriterion("rank_name <=", value, "rankName");
            return (Criteria) this;
        }

        public Criteria andRankNameLike(String value) {
            addCriterion("rank_name like", value, "rankName");
            return (Criteria) this;
        }

        public Criteria andRankNameNotLike(String value) {
            addCriterion("rank_name not like", value, "rankName");
            return (Criteria) this;
        }

        public Criteria andRankNameIn(List<String> values) {
            addCriterion("rank_name in", values, "rankName");
            return (Criteria) this;
        }

        public Criteria andRankNameNotIn(List<String> values) {
            addCriterion("rank_name not in", values, "rankName");
            return (Criteria) this;
        }

        public Criteria andRankNameBetween(String value1, String value2) {
            addCriterion("rank_name between", value1, value2, "rankName");
            return (Criteria) this;
        }

        public Criteria andRankNameNotBetween(String value1, String value2) {
            addCriterion("rank_name not between", value1, value2, "rankName");
            return (Criteria) this;
        }

        public Criteria andStatusIsNull() {
            addCriterion("status is null");
            return (Criteria) this;
        }

        public Criteria andStatusIsNotNull() {
            addCriterion("status is not null");
            return (Criteria) this;
        }

        public Criteria andStatusEqualTo(Boolean value) {
            addCriterion("status =", value, "status");
            return (Criteria) this;
        }

        public Criteria andStatusNotEqualTo(Boolean value) {
            addCriterion("status <>", value, "status");
            return (Criteria) this;
        }

        public Criteria andStatusGreaterThan(Boolean value) {
            addCriterion("status >", value, "status");
            return (Criteria) this;
        }

        public Criteria andStatusGreaterThanOrEqualTo(Boolean value) {
            addCriterion("status >=", value, "status");
            return (Criteria) this;
        }

        public Criteria andStatusLessThan(Boolean value) {
            addCriterion("status <", value, "status");
            return (Criteria) this;
        }

        public Criteria andStatusLessThanOrEqualTo(Boolean value) {
            addCriterion("status <=", value, "status");
            return (Criteria) this;
        }

        public Criteria andStatusIn(List<Boolean> values) {
            addCriterion("status in", values, "status");
            return (Criteria) this;
        }

        public Criteria andStatusNotIn(List<Boolean> values) {
            addCriterion("status not in", values, "status");
            return (Criteria) this;
        }

        public Criteria andStatusBetween(Boolean value1, Boolean value2) {
            addCriterion("status between", value1, value2, "status");
            return (Criteria) this;
        }

        public Criteria andStatusNotBetween(Boolean value1, Boolean value2) {
            addCriterion("status not between", value1, value2, "status");
            return (Criteria) this;
        }

        public Criteria andTriggerEventsIsNull() {
            addCriterion("trigger_events is null");
            return (Criteria) this;
        }

        public Criteria andTriggerEventsIsNotNull() {
            addCriterion("trigger_events is not null");
            return (Criteria) this;
        }

        public Criteria andTriggerEventsEqualTo(String value) {
            addCriterion("trigger_events =", value, "triggerEvents");
            return (Criteria) this;
        }

        public Criteria andTriggerEventsNotEqualTo(String value) {
            addCriterion("trigger_events <>", value, "triggerEvents");
            return (Criteria) this;
        }

        public Criteria andTriggerEventsGreaterThan(String value) {
            addCriterion("trigger_events >", value, "triggerEvents");
            return (Criteria) this;
        }

        public Criteria andTriggerEventsGreaterThanOrEqualTo(String value) {
            addCriterion("trigger_events >=", value, "triggerEvents");
            return (Criteria) this;
        }

        public Criteria andTriggerEventsLessThan(String value) {
            addCriterion("trigger_events <", value, "triggerEvents");
            return (Criteria) this;
        }

        public Criteria andTriggerEventsLessThanOrEqualTo(String value) {
            addCriterion("trigger_events <=", value, "triggerEvents");
            return (Criteria) this;
        }

        public Criteria andTriggerEventsLike(String value) {
            addCriterion("trigger_events like", value, "triggerEvents");
            return (Criteria) this;
        }

        public Criteria andTriggerEventsNotLike(String value) {
            addCriterion("trigger_events not like", value, "triggerEvents");
            return (Criteria) this;
        }

        public Criteria andTriggerEventsIn(List<String> values) {
            addCriterion("trigger_events in", values, "triggerEvents");
            return (Criteria) this;
        }

        public Criteria andTriggerEventsNotIn(List<String> values) {
            addCriterion("trigger_events not in", values, "triggerEvents");
            return (Criteria) this;
        }

        public Criteria andTriggerEventsBetween(String value1, String value2) {
            addCriterion("trigger_events between", value1, value2, "triggerEvents");
            return (Criteria) this;
        }

        public Criteria andTriggerEventsNotBetween(String value1, String value2) {
            addCriterion("trigger_events not between", value1, value2, "triggerEvents");
            return (Criteria) this;
        }

        public Criteria andEntityTypeIsNull() {
            addCriterion("entity_type is null");
            return (Criteria) this;
        }

        public Criteria andEntityTypeIsNotNull() {
            addCriterion("entity_type is not null");
            return (Criteria) this;
        }

        public Criteria andEntityTypeEqualTo(String value) {
            addCriterion("entity_type =", value, "entityType");
            return (Criteria) this;
        }

        public Criteria andEntityTypeNotEqualTo(String value) {
            addCriterion("entity_type <>", value, "entityType");
            return (Criteria) this;
        }

        public Criteria andEntityTypeGreaterThan(String value) {
            addCriterion("entity_type >", value, "entityType");
            return (Criteria) this;
        }

        public Criteria andEntityTypeGreaterThanOrEqualTo(String value) {
            addCriterion("entity_type >=", value, "entityType");
            return (Criteria) this;
        }

        public Criteria andEntityTypeLessThan(String value) {
            addCriterion("entity_type <", value, "entityType");
            return (Criteria) this;
        }

        public Criteria andEntityTypeLessThanOrEqualTo(String value) {
            addCriterion("entity_type <=", value, "entityType");
            return (Criteria) this;
        }

        public Criteria andEntityTypeLike(String value) {
            addCriterion("entity_type like", value, "entityType");
            return (Criteria) this;
        }

        public Criteria andEntityTypeNotLike(String value) {
            addCriterion("entity_type not like", value, "entityType");
            return (Criteria) this;
        }

        public Criteria andEntityTypeIn(List<String> values) {
            addCriterion("entity_type in", values, "entityType");
            return (Criteria) this;
        }

        public Criteria andEntityTypeNotIn(List<String> values) {
            addCriterion("entity_type not in", values, "entityType");
            return (Criteria) this;
        }

        public Criteria andEntityTypeBetween(String value1, String value2) {
            addCriterion("entity_type between", value1, value2, "entityType");
            return (Criteria) this;
        }

        public Criteria andEntityTypeNotBetween(String value1, String value2) {
            addCriterion("entity_type not between", value1, value2, "entityType");
            return (Criteria) this;
        }

        public Criteria andDimensionKeysIsNull() {
            addCriterion("dimension_keys is null");
            return (Criteria) this;
        }

        public Criteria andDimensionKeysIsNotNull() {
            addCriterion("dimension_keys is not null");
            return (Criteria) this;
        }

        public Criteria andDimensionKeysEqualTo(String value) {
            addCriterion("dimension_keys =", value, "dimensionKeys");
            return (Criteria) this;
        }

        public Criteria andDimensionKeysNotEqualTo(String value) {
            addCriterion("dimension_keys <>", value, "dimensionKeys");
            return (Criteria) this;
        }

        public Criteria andDimensionKeysGreaterThan(String value) {
            addCriterion("dimension_keys >", value, "dimensionKeys");
            return (Criteria) this;
        }

        public Criteria andDimensionKeysGreaterThanOrEqualTo(String value) {
            addCriterion("dimension_keys >=", value, "dimensionKeys");
            return (Criteria) this;
        }

        public Criteria andDimensionKeysLessThan(String value) {
            addCriterion("dimension_keys <", value, "dimensionKeys");
            return (Criteria) this;
        }

        public Criteria andDimensionKeysLessThanOrEqualTo(String value) {
            addCriterion("dimension_keys <=", value, "dimensionKeys");
            return (Criteria) this;
        }

        public Criteria andDimensionKeysLike(String value) {
            addCriterion("dimension_keys like", value, "dimensionKeys");
            return (Criteria) this;
        }

        public Criteria andDimensionKeysNotLike(String value) {
            addCriterion("dimension_keys not like", value, "dimensionKeys");
            return (Criteria) this;
        }

        public Criteria andDimensionKeysIn(List<String> values) {
            addCriterion("dimension_keys in", values, "dimensionKeys");
            return (Criteria) this;
        }

        public Criteria andDimensionKeysNotIn(List<String> values) {
            addCriterion("dimension_keys not in", values, "dimensionKeys");
            return (Criteria) this;
        }

        public Criteria andDimensionKeysBetween(String value1, String value2) {
            addCriterion("dimension_keys between", value1, value2, "dimensionKeys");
            return (Criteria) this;
        }

        public Criteria andDimensionKeysNotBetween(String value1, String value2) {
            addCriterion("dimension_keys not between", value1, value2, "dimensionKeys");
            return (Criteria) this;
        }

        public Criteria andTimeGranularitiesIsNull() {
            addCriterion("time_granularities is null");
            return (Criteria) this;
        }

        public Criteria andTimeGranularitiesIsNotNull() {
            addCriterion("time_granularities is not null");
            return (Criteria) this;
        }

        public Criteria andTimeGranularitiesEqualTo(String value) {
            addCriterion("time_granularities =", value, "timeGranularities");
            return (Criteria) this;
        }

        public Criteria andTimeGranularitiesNotEqualTo(String value) {
            addCriterion("time_granularities <>", value, "timeGranularities");
            return (Criteria) this;
        }

        public Criteria andTimeGranularitiesGreaterThan(String value) {
            addCriterion("time_granularities >", value, "timeGranularities");
            return (Criteria) this;
        }

        public Criteria andTimeGranularitiesGreaterThanOrEqualTo(String value) {
            addCriterion("time_granularities >=", value, "timeGranularities");
            return (Criteria) this;
        }

        public Criteria andTimeGranularitiesLessThan(String value) {
            addCriterion("time_granularities <", value, "timeGranularities");
            return (Criteria) this;
        }

        public Criteria andTimeGranularitiesLessThanOrEqualTo(String value) {
            addCriterion("time_granularities <=", value, "timeGranularities");
            return (Criteria) this;
        }

        public Criteria andTimeGranularitiesLike(String value) {
            addCriterion("time_granularities like", value, "timeGranularities");
            return (Criteria) this;
        }

        public Criteria andTimeGranularitiesNotLike(String value) {
            addCriterion("time_granularities not like", value, "timeGranularities");
            return (Criteria) this;
        }

        public Criteria andTimeGranularitiesIn(List<String> values) {
            addCriterion("time_granularities in", values, "timeGranularities");
            return (Criteria) this;
        }

        public Criteria andTimeGranularitiesNotIn(List<String> values) {
            addCriterion("time_granularities not in", values, "timeGranularities");
            return (Criteria) this;
        }

        public Criteria andTimeGranularitiesBetween(String value1, String value2) {
            addCriterion("time_granularities between", value1, value2, "timeGranularities");
            return (Criteria) this;
        }

        public Criteria andTimeGranularitiesNotBetween(String value1, String value2) {
            addCriterion("time_granularities not between", value1, value2, "timeGranularities");
            return (Criteria) this;
        }

        public Criteria andCreateTimeIsNull() {
            addCriterion("create_time is null");
            return (Criteria) this;
        }

        public Criteria andCreateTimeIsNotNull() {
            addCriterion("create_time is not null");
            return (Criteria) this;
        }

        public Criteria andCreateTimeEqualTo(Date value) {
            addCriterion("create_time =", value, "createTime");
            return (Criteria) this;
        }

        public Criteria andCreateTimeNotEqualTo(Date value) {
            addCriterion("create_time <>", value, "createTime");
            return (Criteria) this;
        }

        public Criteria andCreateTimeGreaterThan(Date value) {
            addCriterion("create_time >", value, "createTime");
            return (Criteria) this;
        }

        public Criteria andCreateTimeGreaterThanOrEqualTo(Date value) {
            addCriterion("create_time >=", value, "createTime");
            return (Criteria) this;
        }

        public Criteria andCreateTimeLessThan(Date value) {
            addCriterion("create_time <", value, "createTime");
            return (Criteria) this;
        }

        public Criteria andCreateTimeLessThanOrEqualTo(Date value) {
            addCriterion("create_time <=", value, "createTime");
            return (Criteria) this;
        }

        public Criteria andCreateTimeIn(List<Date> values) {
            addCriterion("create_time in", values, "createTime");
            return (Criteria) this;
        }

        public Criteria andCreateTimeNotIn(List<Date> values) {
            addCriterion("create_time not in", values, "createTime");
            return (Criteria) this;
        }

        public Criteria andCreateTimeBetween(Date value1, Date value2) {
            addCriterion("create_time between", value1, value2, "createTime");
            return (Criteria) this;
        }

        public Criteria andCreateTimeNotBetween(Date value1, Date value2) {
            addCriterion("create_time not between", value1, value2, "createTime");
            return (Criteria) this;
        }

        public Criteria andUpdateTimeIsNull() {
            addCriterion("update_time is null");
            return (Criteria) this;
        }

        public Criteria andUpdateTimeIsNotNull() {
            addCriterion("update_time is not null");
            return (Criteria) this;
        }

        public Criteria andUpdateTimeEqualTo(Date value) {
            addCriterion("update_time =", value, "updateTime");
            return (Criteria) this;
        }

        public Criteria andUpdateTimeNotEqualTo(Date value) {
            addCriterion("update_time <>", value, "updateTime");
            return (Criteria) this;
        }

        public Criteria andUpdateTimeGreaterThan(Date value) {
            addCriterion("update_time >", value, "updateTime");
            return (Criteria) this;
        }

        public Criteria andUpdateTimeGreaterThanOrEqualTo(Date value) {
            addCriterion("update_time >=", value, "updateTime");
            return (Criteria) this;
        }

        public Criteria andUpdateTimeLessThan(Date value) {
            addCriterion("update_time <", value, "updateTime");
            return (Criteria) this;
        }

        public Criteria andUpdateTimeLessThanOrEqualTo(Date value) {
            addCriterion("update_time <=", value, "updateTime");
            return (Criteria) this;
        }

        public Criteria andUpdateTimeIn(List<Date> values) {
            addCriterion("update_time in", values, "updateTime");
            return (Criteria) this;
        }

        public Criteria andUpdateTimeNotIn(List<Date> values) {
            addCriterion("update_time not in", values, "updateTime");
            return (Criteria) this;
        }

        public Criteria andUpdateTimeBetween(Date value1, Date value2) {
            addCriterion("update_time between", value1, value2, "updateTime");
            return (Criteria) this;
        }

        public Criteria andUpdateTimeNotBetween(Date value1, Date value2) {
            addCriterion("update_time not between", value1, value2, "updateTime");
            return (Criteria) this;
        }
    }

    public static class Criteria extends GeneratedCriteria {
        protected Criteria() {
            super();
        }
    }

    public static class Criterion {
        private String condition;

        private Object value;

        private Object secondValue;

        private boolean noValue;

        private boolean singleValue;

        private boolean betweenValue;

        private boolean listValue;

        private String typeHandler;

        public String getCondition() {
            return condition;
        }

        public Object getValue() {
            return value;
        }

        public Object getSecondValue() {
            return secondValue;
        }

        public boolean isNoValue() {
            return noValue;
        }

        public boolean isSingleValue() {
            return singleValue;
        }

        public boolean isBetweenValue() {
            return betweenValue;
        }

        public boolean isListValue() {
            return listValue;
        }

        public String getTypeHandler() {
            return typeHandler;
        }

        protected Criterion(String condition) {
            super();
            this.condition = condition;
            this.typeHandler = null;
            this.noValue = true;
        }

        protected Criterion(String condition, Object value, String typeHandler) {
            super();
            this.condition = condition;
            this.value = value;
            this.typeHandler = typeHandler;
            if (value instanceof List<?>) {
                this.listValue = true;
            } else {
                this.singleValue = true;
            }
        }

        protected Criterion(String condition, Object value) {
            this(condition, value, null);
        }

        protected Criterion(String condition, Object value, Object secondValue, String typeHandler) {
            super();
            this.condition = condition;
            this.value = value;
            this.secondValue = secondValue;
            this.typeHandler = typeHandler;
            this.betweenValue = true;
        }

        protected Criterion(String condition, Object value, Object secondValue) {
            this(condition, value, secondValue, null);
        }
    }
}