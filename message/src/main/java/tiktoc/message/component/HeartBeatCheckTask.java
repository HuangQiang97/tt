package tiktoc.message.component;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RBlockingDeque;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tiktoc.common.api.HeartBeatService;
import tiktoc.common.constant.CacheKeyPrefix;
import tiktoc.common.constant.ResultCode;
import tiktoc.common.constant.RoomCtlType;
import tiktoc.common.constant.RoomType;
import tiktoc.common.dto.member.HeartBeatDto;
import tiktoc.common.dto.message.RoomCtlReq;
import tiktoc.common.exception.ApiException;
import tiktoc.common.service.RedisService;
import tiktoc.message.dao.RoomCtlEventProvider;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 用户心跳状态维护
 *
 * @author huangqiang 2025/5/7 下午2:37
 * @version 1.0
 * @since 1.0
 */
@Component
@Slf4j
public class HeartBeatCheckTask {
    // 任务来源
    private final List<RBlockingDeque<HeartBeatDto>> blockingqueues;
    private final RedisService redisService;
    // 任务出口
    private final HeartBeatService heartBeatService;
    // 传递结果
    private final RoomCtlEventProvider ctlEventProvider;
    private ExecutorService virtualThreadExecutor;
    private volatile boolean running = true;
    @Value("${online.max-heartbeat}")
    private long MAX_HEARTBEAT_TIME;

    @Autowired
    public HeartBeatCheckTask(List<RBlockingDeque<HeartBeatDto>> blockingDeque,
                              RedisService redisService,
                              HeartBeatService heartBeatService,
                              RoomCtlEventProvider ctlEventProvider) {
        if (blockingDeque == null || blockingDeque.isEmpty()) {
            throw new ApiException(ResultCode.EMPTY_HEARTBEAT_QUEUE);
        }
        this.blockingqueues = blockingDeque;
        this.redisService = redisService;
        this.heartBeatService = heartBeatService;
        this.ctlEventProvider = ctlEventProvider;
        log.info("DelayedTaskConsumer initialized with {} destination queues.", blockingDeque.size());
    }

    @PostConstruct
    private void startConsuming() {
        if (blockingqueues.isEmpty()) {
            log.warn("No destination queues to consume from.");
            return;
        }
        if (virtualThreadExecutor != null && !virtualThreadExecutor.isShutdown()) {
            log.warn("Consumer executor already started.");
            return;
        }
        // 为每个队列创建一个虚拟线程消费者
        virtualThreadExecutor = Executors.newVirtualThreadPerTaskExecutor();
        AtomicInteger consumerThreadCounter = new AtomicInteger(0);

        for (RBlockingDeque<HeartBeatDto> queue : blockingqueues) {
            bindConsumer(queue, consumerThreadCounter);
        }
    }

    /**
     * 为每个队列创建一个虚拟线程消费者
     */
    private void bindConsumer(RBlockingDeque<HeartBeatDto> queue, AtomicInteger consumerThreadCounter) {
        final String queueName = queue.getName();
        final int consumerId = consumerThreadCounter.getAndIncrement();
        virtualThreadExecutor.submit(() -> {
            Thread.currentThread().setName("heartbeat-check-delayed-task-consumer-" + consumerId + "-" + queueName);
            log.info("Virtual consumer thread {} for heartbeat check started, listening to queue: {}",
                    Thread.currentThread().getName(), queueName);
            // 虚拟线程监听定时检查心跳时间任务队列
            while (running && !Thread.currentThread().isInterrupted()) {
                try {
                    // 阻塞获取
                    processTask(queue.take());
                } catch (InterruptedException e) {
                    log.warn("Consumer thread {} for queue {} interrupted. Shutting down...",
                            Thread.currentThread().getName(), queueName);
                    Thread.currentThread().interrupt();
                    break;
                } catch (Exception e) {
                    log.error("Error processing heartbeat check task from queue {} by thread {}", queueName,
                            Thread.currentThread().getName(), e);
                    try {
                        TimeUnit.MILLISECONDS.sleep(1000);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                    }
                }
            }
            log.info("Virtual consumer thread {} for queue {} stopped.", Thread.currentThread().getName(), queueName);
        });
    }

    /**
     * 处理心跳任务
     */
    private void processTask(HeartBeatDto heartBeatDto) {
        String memberId = heartBeatDto.getMemberId();
        String platformKey = heartBeatDto.getPlatformKey();
        // 获取用户最近心跳时间
        String key = CacheKeyPrefix.HEARTBEAT_PREFIX + memberId;
        Object lastHeartbeatTime = redisService.hGet(key, platformKey);

        // 离线判断
        if (lastHeartbeatTime == null || (Instant.now().getEpochSecond() - Long.parseLong(lastHeartbeatTime.toString())) > MAX_HEARTBEAT_TIME) {
            log.info("Member {} is offline.", platformKey);
            // 获得用户当前平台room类型和Id
            String roomTypeKey = CacheKeyPrefix.ROOM_TYPE_PREFIX + memberId;
            Object roomTypeObject = redisService.hGet(roomTypeKey, platformKey);
            if (roomTypeObject != null) {
                String roomType = (String) roomTypeObject;
                String roomIdKey = CacheKeyPrefix.ROOM_ID_PREFIX + memberId;
                String roomId = (String) Objects.requireNonNull(redisService.hGet(roomIdKey, platformKey));
                // 控制指令
                RoomCtlReq exitRoomCtlReq = new RoomCtlReq(
                        RoomType.valueOf(roomType),
                        RoomCtlType.EXIT_ROOM_OPS,
                        heartBeatDto.getCometId(),
                        memberId,
                        platformKey,
                        roomId,
                        UUID.randomUUID().toString());
                ctlEventProvider.send(exitRoomCtlReq);
                return;
            }
        }
        // 在线状态，创建下一个心跳检查定时任务
        heartBeatService.addHeartBeat(heartBeatDto);
    }

    @PreDestroy
    private void stopConsuming() {
        log.info("Stopping delayed task consumers...");
        running = false;
        if (virtualThreadExecutor != null) {
            // 禁用新任务提交
            virtualThreadExecutor.shutdown();
            try {
                // 等待现有任务完成，或者超时
                if (!virtualThreadExecutor.awaitTermination(10, TimeUnit.SECONDS)) {
                    log.warn("Consumer executor did not terminate in the specified time.");
                    // 强制取消正在执行的任务
                    virtualThreadExecutor.shutdownNow();
                    if (!virtualThreadExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                        log.error("Consumer executor did not terminate even after shutdownNow().");
                    }
                }
            } catch (InterruptedException e) {
                log.warn("Interrupted while waiting for consumer executor to terminate.");
                virtualThreadExecutor.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
        log.info("All delayed task consumers stopped.");
    }
}