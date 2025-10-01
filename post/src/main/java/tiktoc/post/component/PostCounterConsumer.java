package tiktoc.post.component;

import lombok.extern.slf4j.Slf4j;
import tiktoc.common.constant.CacheKeyPrefix;
import tiktoc.common.dto.post.PostInteractionDto;
import tiktoc.common.service.RedisService;
import tiktoc.post.service.PostDatabaseService;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * post交互计数器消费者，消费缓存的交互数据，批量更新到redis
 */
@Slf4j
public class PostCounterConsumer implements Consumer<Map<Long, Integer>> {

    private final RedisService redisService;
    private final PostInteractionDto.InteractionType counterType;
    private final PostDatabaseService databaseService;

    public PostCounterConsumer(RedisService redisService, PostInteractionDto.InteractionType counterType, PostDatabaseService databaseService) {
        this.redisService = redisService;
        this.counterType = counterType;
        this.databaseService = databaseService;
    }

    /**
     * 消费计数器数据，批量更新到redis和数据库
     */
    @Override
    public void accept(Map<Long, Integer> counterMap) {
        if (counterMap == null || counterMap.isEmpty()) {
            return;
        }

        List<Long> postIdsToCheck = new ArrayList<>(counterMap.keySet());

        try {
            // 批量判断 key 是否存在
            List<Object> existResults = redisService.executePipelined(connection -> {
                for (Long postId : postIdsToCheck) {
                    String key = CacheKeyPrefix.POST_INTERACTION_COUNTER_PREFIX + postId;
                    connection.keyCommands().exists(key.getBytes());
                }
                return null;
            });

            // 过滤出不存在的 postId
            List<Long> absentPostIds = IntStream.range(0, postIdsToCheck.size())
                    .filter(i -> {
                        Object result = existResults.get(i);
                        return result instanceof Boolean && !(Boolean) result;
                    })
                    .mapToObj(postIdsToCheck::get)
                    .toList();

            // 缓存初始化和增量更新
            redisService.executePipelined(connection -> {
                if (!absentPostIds.isEmpty()) {
                    Map<Long, Map<PostInteractionDto.InteractionType, Integer>> absentCounters =
                            databaseService.initPostCounterBatch(absentPostIds);

                    absentCounters.forEach((postId, counters) -> {
                        String key = CacheKeyPrefix.POST_INTERACTION_COUNTER_PREFIX + postId;
                        Map<byte[], byte[]> hashValue = counters.entrySet().stream()
                                .collect(Collectors.toMap(
                                        entry -> entry.getKey().name().getBytes(),
                                        entry -> entry.getValue().toString().getBytes()
                                ));
                        connection.hashCommands().hMSet(key.getBytes(), hashValue);
                    });
                }

                // 增量更新命令
                counterMap.forEach((postId, count) -> {
                    String key = CacheKeyPrefix.POST_INTERACTION_COUNTER_PREFIX + postId;
                    connection.hashCommands().hIncrBy(key.getBytes(), counterType.name().getBytes(), count);
                });

                return null;
            });

            // 将counterMap 写入数据库
            databaseService.updatePostCounterBatch(counterMap, counterType);

        } catch (Exception e) {
            log.error("Error processing counter data for type [{}]: {}", counterType, e.getMessage(), e);
            // 可以考虑将失败的数据重新放回队列或记录到死信队列
        }
    }

}
