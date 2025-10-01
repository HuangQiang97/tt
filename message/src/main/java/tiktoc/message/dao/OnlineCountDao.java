package tiktoc.message.dao;

import com.google.common.hash.Hashing;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tiktoc.common.constant.CacheKeyPrefix;
import tiktoc.common.dto.message.CometOnlineDto;
import tiktoc.common.service.RedisService;

import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * 操作在线人数
 *
 * @author huangqiang 2025/5/4 下午10:02
 * @version 1.0
 * @since 1.0
 */
@Slf4j
@Service
public class OnlineCountDao {
    private final RedisService redisService;
    // 人数数据分布在多个hash
    @Value("${online.bucket-size}")
    private int BUCKET_SIZE;

    public OnlineCountDao(RedisService redisService) {
        this.redisService = redisService;
    }

    /**
     * 更新当前comet-server人数
     */
    public void updateCometOnline(CometOnlineDto cometOnlineDto) {
        String server = cometOnlineDto.getServer();
        Map<String, Integer> localCount = cometOnlineDto.getRoomCount();
        Long updateTime = cometOnlineDto.getUpdated();
        // 将每个comet-server下计数从Map<roomId ,count>转为Map<roomHashKey,Map<roomId, count>>，
        // 避免由于某个comet上room数据多，redis出现大key问题
        Map<Long, Map<String, Integer>> roomsMap = new HashMap<>();
        for (Map.Entry<String, Integer> entry : localCount.entrySet()) {
            String roomId = entry.getKey();
            Integer count = entry.getValue();
            if (roomId == null || count == null) {
                log.warn("Skipping null roomId or count for server {}", server);
                continue;
            }
            // shard key
            long roomHashKey = Math.abs(Hashing.murmur3_32_fixed().hashString(roomId, StandardCharsets.UTF_8).asInt())
                    % BUCKET_SIZE;
            Map<String, Integer> shardRoomMap = roomsMap.computeIfAbsent(roomHashKey, k -> new HashMap<>());
            shardRoomMap.put(roomId, count);
        }

        // 保存到redis中，key为server，field为roomHashKey，value为Online对象序列化后的字节数组
        // 本质为将一个Map，拆分为BUCKET_SIZE个Map
        for (Map.Entry<Long, Map<String, Integer>> shardEntry : roomsMap.entrySet()) {
            String hashField = String.valueOf(shardEntry.getKey());
            Map<String, Integer> shardValue = shardEntry.getValue();
            CometOnlineDto shardCometOnlineDto = new CometOnlineDto(server, shardValue, updateTime);
            addServerOnlineShard(server, hashField, shardCometOnlineDto);
        }
    }

    /**
     * 将Online对象序列化后添加到Redis的HASH结构中
     */
    public void addServerOnlineShard(String server, String roomHashField, CometOnlineDto cometOnlineDto) {
        String mainKey = buildServerOnlineKey(server);
        redisService.hSet(mainKey, roomHashField, cometOnlineDto);
    }

    /**
     * 从 Redis Hash 中获取指定服务器的单个分片在线信息
     */
    private CometOnlineDto getServerOnlineShard(String mainKey, String hashField) {
        Object object = redisService.hGet(mainKey, hashField);
        if (object == null) {
            log.warn("No data found for key={}, field={}", mainKey, hashField);
            return null;
        }
        if (object instanceof CometOnlineDto cometOnlineDto) {
            return cometOnlineDto;
        }
        return null;
    }

    /**
     * 获取指定服务器完整在线信息
     */
    public CometOnlineDto getServerOnline(String server) {
        CometOnlineDto aggregatedCometOnlineDto = new CometOnlineDto(server, new HashMap<>(), 0L);

        String mainKey = buildServerOnlineKey(server);

        for (int i = 0; i < BUCKET_SIZE; i++) {
            String hashField = String.valueOf(i);
            CometOnlineDto shardCometOnlineDto = getServerOnlineShard(mainKey, hashField);
            // 空桶
            if (shardCometOnlineDto == null) {
                continue;
            }
            // 更新该comet罪行更新时间
            if (shardCometOnlineDto.getUpdated() > aggregatedCometOnlineDto.getUpdated()) {
                aggregatedCometOnlineDto.setUpdated(shardCometOnlineDto.getUpdated());
            }

            if (shardCometOnlineDto.getRoomCount() != null) {
                shardCometOnlineDto.getRoomCount().forEach((room, count) -> aggregatedCometOnlineDto.getRoomCount().put(room, count));
            }
        }
        return aggregatedCometOnlineDto;
    }

    /**
     * 删除指定服务器的在线信息
     */
    public boolean deleteServerOnline(String server) {
        String mainKey = buildServerOnlineKey(server);
        Boolean deleted = redisService.del(mainKey);
        log.info("Attempted to delete Redis key: {}. Result: {}", mainKey, deleted);
        return deleted != null && deleted;
    }

    private String buildServerOnlineKey(String server) {
        return CacheKeyPrefix.ONLINE_PREFIX + server;
    }

    /**
     * 获得全部在线comet
     */
    public List<String> allServerKeys() {
        String pattern = CacheKeyPrefix.ONLINE_PREFIX + "*";
        Set<String> keys = redisService.scanKey(pattern, 1000);
        List<String> servers = new ArrayList<>();
        if (keys != null) {
            for (String key : keys) {
                String server = key.substring(CacheKeyPrefix.ONLINE_PREFIX.length());
                servers.add(server);
            }
        }
        return servers;
    }
}