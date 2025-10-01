package tiktoc.follow.dao;


import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.NonTransientDataAccessException;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.annotation.RetryableTopic;
import org.springframework.kafka.retrytopic.DltStrategy;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.retry.annotation.Backoff;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tiktoc.common.constant.MqTopic;
import tiktoc.common.dto.follow.FollowEvent;
import tiktoc.common.util.FollowUtil;
import tiktoc.mbg.mapper.UmsFollowedMapper;
import tiktoc.mbg.mapper.UmsFollowingMapper;
import tiktoc.mbg.model.UmsFollowed;
import tiktoc.mbg.model.UmsFollowedExample;
import tiktoc.mbg.model.UmsFollowing;
import tiktoc.mbg.model.UmsFollowingExample;

import java.util.Date;
import java.util.List;

/**
 * 消费关注事件，更新数据库中关注关系相关数据
 * 支持单向关注和双向好友关系
 *
 * @author huangqiang 2025/5/18 下午7:19
 * @version 1.0
 * @since 1.0
 */
@Slf4j
@Component
public class FollowEventDatabaseConsumer {

    private final UmsFollowingMapper umsFollowingMapper;
    private final UmsFollowedMapper umsFollowedMapper;

    @Autowired
    public FollowEventDatabaseConsumer(UmsFollowingMapper umsFollowingMapper, UmsFollowedMapper umsFollowedMapper) {
        this.umsFollowingMapper = umsFollowingMapper;
        this.umsFollowedMapper = umsFollowedMapper;
    }

    // 通过 RetryableTopic 实现自动重试和死信队列 (DLT)
    @RetryableTopic(
            attempts = "4",
            backoff = @Backoff(delay = 1000, multiplier = 2, maxDelay = 5000),
            include = {DataAccessException.class, NonTransientDataAccessException.class},
            dltStrategy = DltStrategy.FAIL_ON_ERROR
    )
    @KafkaListener(
            topics = MqTopic.MEMBER_FOLLOW_EVENT_TOPIC,
            groupId = "follow-event-database-consumer-group",
            containerFactory = "kafkaListenerContainerFactory"
    )
    @Transactional(rollbackFor = Exception.class)
    public void consumeDatabaseFollowEvent(ConsumerRecord<String, FollowEvent> dataRecord, Acknowledgment acknowledgment) {
        log.info("Database consumer received follow event: topic={}, partition={}, offset={}, key={}, value={}",
                dataRecord.topic(), dataRecord.partition(), dataRecord.offset(), dataRecord.key(), dataRecord.value());

        FollowEvent event = dataRecord.value();
        if (event == null) {
            log.warn("Received null event, skipping processing");
            acknowledgment.acknowledge();
            return;
        }

        // 参数验证
        if (!validateEvent(event)) {
            log.warn("Invalid event received: {}", event);
            acknowledgment.acknowledge();
            return;
        }

        Long fromId = event.getFromId();
        Long toId = event.getToId();
        Date timestamp = event.getTimestamp();

        try {
            if (event.getActionType() == FollowEvent.ActionType.FOLLOW) {
                follow(fromId, toId, timestamp);
            } else if (event.getActionType() == FollowEvent.ActionType.UNFOLLOW) {
                unFollow(fromId, toId, timestamp);
            } else {
                log.warn("Unknown action type: {}", event.getActionType());
                acknowledgment.acknowledge();
                return;
            }

            log.info("Successfully processed database follow event: fromId={}, toId={}, action={}",
                    fromId, toId, event.getActionType());
            acknowledgment.acknowledge();
        } catch (DataAccessException e) {
            log.error("Database error processing follow event: {}", event, e);
            // 数据库异常会被RetryableTopic处理
            throw e;
        } catch (Exception e) {
            log.error("Unexpected error processing follow event: {}", event, e);
            // 其他异常也抛出让RetryableTopic处理
            throw e;
        }
    }

    // 监听DLT的消费者来处理无法处理的消息
    @KafkaListener(topics = MqTopic.MEMBER_FOLLOW_EVENT_TOPIC + ".DLT", groupId = "follow-event-database-consumer-group-dlt")
    public void followEventDltListen(ConsumerRecord<String, FollowEvent> dataRecord) {
        log.error("Received message in DLT: Partition={}, Offset={}, Key={}, Value={}",
                dataRecord.partition(), dataRecord.offset(), dataRecord.key(), dataRecord.value());
    }

    /**
     * 验��事件数据的有效性
     */
    private boolean validateEvent(FollowEvent event) {
        if (event.getFromId() == null || event.getToId() == null || event.getTimestamp() == null) {
            return false;
        }

        if (event.getFromId().equals(event.getToId())) {
            log.warn("User cannot follow themselves: fromId={}, toId={}", event.getFromId(), event.getToId());
            return false;
        }

        if (event.getActionType() == null) {
            return false;
        }

        return true;
    }

    /**
     * 关注
     */
    private void follow(Long fromId, Long toId, Date timestamp) {
        log.debug("Processing follow operation: fromId={}, toId={}, timestamp={}", fromId, toId, timestamp);

        try {
            // 重复关注检查：f是否关注t
            UmsFollowingExample followingExample = new UmsFollowingExample();
            followingExample.createCriteria().andIdEqualTo(FollowUtil.buildFollowKey(fromId, toId));
            List<UmsFollowing> existingFollows = umsFollowingMapper.selectByExample(followingExample);

            if (existingFollows.isEmpty()) {
                doFollow(fromId, toId, timestamp);
            } else {
                log.warn("Duplicate follow event ignored: fromId={}, toId={}, timestamp={}", fromId, toId, timestamp);
            }
        } catch (DataAccessException e) {
            log.error("Database error during follow operation: fromId={}, toId={}, timestamp={}", fromId, toId, timestamp, e);
            throw e;
        } catch (Exception e) {
            log.error("Unhandled exception during follow operation: fromId={}, toId={}, timestamp={}", fromId, toId, timestamp, e);
            throw e;
        }
    }

    /**
     * 执行关注操作
     */
    private void doFollow(Long fromId, Long toId, Date timestamp) {
        String forwardKey = FollowUtil.buildFollowKey(fromId, toId);
        String reversedKey = FollowUtil.buildFollowKey(toId, fromId);

        log.debug("Executing follow operation: forwardKey={}, reversedKey={}", forwardKey, reversedKey);

        // 检查t是否已经关注f (检查反向关注关系)
        UmsFollowingExample reverseFollowingExample = new UmsFollowingExample();
        reverseFollowingExample.createCriteria().andIdEqualTo(reversedKey);
        List<UmsFollowing> reverseFollows = umsFollowingMapper.selectByExample(reverseFollowingExample);

        if (reverseFollows.isEmpty()) {
            // t没有关注f，建立单向关注关系
            insertUnidirectionalFollowing(fromId, toId, timestamp, forwardKey, reversedKey);
            log.info("Created unidirectional follow relationship: {} -> {}", fromId, toId);
        } else {
            // t已经关注f，升级为双向好友关系
            upgradeToBilateralFriendship(fromId, toId, timestamp, forwardKey, reversedKey);
            log.info("Upgraded to bilateral friendship: {} <-> {}", fromId, toId);
        }
    }

    /**
     * 插入单向关注关系：f关注t，状态为FOLLOW
     */
    private void insertUnidirectionalFollowing(Long fromId, Long toId, Date timestamp, String forwardKey, String reversedKey) {
        try {
            if (umsFollowingMapper.selectByPrimaryKey(forwardKey) == null) {
                // f关注t，状态为FOLLOW
                UmsFollowing followingRelation = UmsFollowing.builder()
                        .id(forwardKey)
                        .state(FollowEvent.StateType.FOLLOW.getType())
                        .updateTime(timestamp)
                        .build();
                umsFollowingMapper.insert(followingRelation);
            }

            if (umsFollowedMapper.selectByPrimaryKey(reversedKey) == null) {
                // t被f关注，状态为FOLLOW
                // t被f关注，状态为FOLLOW
                UmsFollowed followedRelation = UmsFollowed.builder()
                        .id(reversedKey)
                        .state(FollowEvent.StateType.FOLLOW.getType())
                        .updateTime(timestamp)
                        .build();
                umsFollowedMapper.insert(followedRelation);
            }


            log.debug("Inserted unidirectional follow records: {} -> {}", fromId, toId);
        } catch (DuplicateKeyException e) {
            log.warn("Duplicate key when inserting unidirectional follow: {} -> {}", fromId, toId);
            // 如果是重复键，说明记录已存在，可以忽略
        }
    }

    /**
     * 升级为双向好友关系
     */
    private void upgradeToBilateralFriendship(Long fromId, Long toId, Date timestamp, String forwardKey, String reversedKey) {
        try {
            // 更新t关注f的状态为好友
            umsFollowingMapper.updateByPrimaryKeySelective(
                    UmsFollowing.builder()
                            .id(reversedKey)
                            .state(FollowEvent.StateType.FRIEND.getType())
                            .updateTime(timestamp)
                            .build()
            );

            // 更新f被t关注的状态为好友
            umsFollowedMapper.updateByPrimaryKeySelective(
                    UmsFollowed.builder()
                            .id(forwardKey)
                            .state(FollowEvent.StateType.FRIEND.getType())
                            .updateTime(timestamp)
                            .build()
            );

            if (umsFollowingMapper.selectByPrimaryKey(forwardKey) == null) {
                // 插入f关注t，状态为好友
                UmsFollowing followingRelation = UmsFollowing.builder()
                        .id(forwardKey)
                        .state(FollowEvent.StateType.FRIEND.getType())
                        .updateTime(timestamp)
                        .build();
                umsFollowingMapper.insert(followingRelation);
            }

            if (umsFollowedMapper.selectByPrimaryKey(reversedKey) == null) {
                // 插入t被f关注，状态为好友
                UmsFollowed followedRelation = UmsFollowed.builder()
                        .id(reversedKey)
                        .state(FollowEvent.StateType.FRIEND.getType())
                        .updateTime(timestamp)
                        .build();
                umsFollowedMapper.insert(followedRelation);
            }

            log.debug("Upgraded to bilateral friendship: {} <-> {}", fromId, toId);
        } catch (DuplicateKeyException e) {
            log.warn("Duplicate key when upgrading to friendship: {} <-> {}", fromId, toId);
        }
    }

    /**
     * 取消关注
     */
    private void unFollow(Long fromId, Long toId, Date timestamp) {
        log.debug("Processing unfollow operation: fromId={}, toId={}, timestamp={}", fromId, toId, timestamp);

        try {
            // 检查是否存在关注关系
            UmsFollowingExample followingExample = new UmsFollowingExample();
            followingExample.createCriteria().andIdEqualTo(FollowUtil.buildFollowKey(fromId, toId));
            List<UmsFollowing> existingFollows = umsFollowingMapper.selectByExample(followingExample);

            if (!existingFollows.isEmpty()) {
                doUnFollow(fromId, toId, timestamp);
            } else {
                log.warn("Duplicate unfollow event ignored (no existing relationship): fromId={}, toId={}, timestamp={}",
                        fromId, toId, timestamp);
            }
        } catch (DataAccessException e) {
            log.error("Database error during unfollow operation: fromId={}, toId={}, timestamp={}", fromId, toId, timestamp, e);
            throw e;
        } catch (Exception e) {
            log.error("Unhandled exception during unfollow operation: fromId={}, toId={}, timestamp={}", fromId, toId, timestamp, e);
            throw e;
        }
    }

    /**
     * 执行取消关注操作
     */
    private void doUnFollow(Long fromId, Long toId, Date timestamp) {
        String forwardKey = FollowUtil.buildFollowKey(fromId, toId);
        String reversedKey = FollowUtil.buildFollowKey(toId, fromId);

        log.debug("Executing unfollow operation: forwardKey={}, reversedKey={}", forwardKey, reversedKey);

        // 检查当前关注状态
        UmsFollowingExample followingExample = new UmsFollowingExample();
        followingExample.createCriteria().andIdEqualTo(forwardKey);
        List<UmsFollowing> currentFollows = umsFollowingMapper.selectByExample(followingExample);

        if (currentFollows.isEmpty()) {
            log.warn("No follow relationship found to unfollow: {} -> {}", fromId, toId);
            return;
        }

        UmsFollowing currentFollow = currentFollows.getFirst();
        boolean isFriendship = FollowEvent.StateType.FRIEND.getType() == currentFollow.getState();

        if (isFriendship) {
            // 当前是好友关系，降级为单向关注
            downgradeFromFriendship(fromId, toId, timestamp, forwardKey, reversedKey);
            log.info("Downgraded from friendship to unidirectional follow: {} -> {}", toId, fromId);
        } else {
            // 当前是单向关注，完全删除关注关系
            deleteUnidirectionalFollow(forwardKey, reversedKey);
            log.info("Removed unidirectional follow relationship: {} -> {}", fromId, toId);
        }
    }

    /**
     * 从好友关系降级为单向关注
     */
    private void downgradeFromFriendship(Long fromId, Long toId, Date timestamp, String forwardKey, String reversedKey) {
        // 删除f关注t的记录
        UmsFollowingExample followingExample = new UmsFollowingExample();
        followingExample.createCriteria().andIdEqualTo(forwardKey);
        umsFollowingMapper.deleteByExample(followingExample);

        // 删除t被f关注的记录
        UmsFollowedExample followedExample = new UmsFollowedExample();
        followedExample.createCriteria().andIdEqualTo(reversedKey);
        umsFollowedMapper.deleteByExample(followedExample);

        // 更新t关注f的状态为单向关注
        umsFollowingMapper.updateByPrimaryKeySelective(
                UmsFollowing.builder()
                        .id(reversedKey)
                        .state(FollowEvent.StateType.FOLLOW.getType())
                        .updateTime(timestamp)
                        .build()
        );

        // 更新f被t关注的状态为单向关注
        umsFollowedMapper.updateByPrimaryKeySelective(
                UmsFollowed.builder()
                        .id(forwardKey)
                        .state(FollowEvent.StateType.FOLLOW.getType())
                        .updateTime(timestamp)
                        .build()
        );

        log.debug("Downgraded friendship to unidirectional follow: {} -> {}", toId, fromId);
    }

    /**
     * 删除单向关注关系
     */
    private void deleteUnidirectionalFollow(String forwardKey, String reversedKey) {
        // 删除f关注t
        UmsFollowingExample followingExample = new UmsFollowingExample();
        followingExample.createCriteria().andIdEqualTo(forwardKey);
        int deletedFollowing = umsFollowingMapper.deleteByExample(followingExample);

        // 删除t被f关注
        UmsFollowedExample followedExample = new UmsFollowedExample();
        followedExample.createCriteria().andIdEqualTo(reversedKey);
        int deletedFollowed = umsFollowedMapper.deleteByExample(followedExample);

        log.debug("Deleted unidirectional follow records: following={}, followed={}", deletedFollowing, deletedFollowed);
    }
}
