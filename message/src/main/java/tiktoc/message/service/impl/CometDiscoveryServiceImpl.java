package tiktoc.message.service.impl;


import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.stereotype.Service;
import tiktoc.common.constant.ResultCode;
import tiktoc.common.exception.ApiException;
import tiktoc.message.dto.CometInstance;
import tiktoc.message.dto.CometLoadBalanceInfo;
import tiktoc.message.service.CometDiscoveryService;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;

/**
 * 用户地理位置网络就近路由服务
 *
 * @author huangqiang 2025/4/23 下午2:35
 * @version 1.0
 * @since 1.0
 */
@Slf4j
@Service
public class CometDiscoveryServiceImpl implements CometDiscoveryService {

    private final DiscoveryClient discoveryClient;
    private WeightedConsistentHashSelector selector;


    @Autowired
    public CometDiscoveryServiceImpl(DiscoveryClient discoveryClient) {
        this.discoveryClient = discoveryClient;
    }


    @Override
    public CometInstance loadBalance(String serviceName, CometLoadBalanceInfo clientInfo) {
        List<Map<String, String>> instances = getServiceInstances(serviceName);
        // 按照地理位置和网络过滤可选服务器
        List<CometInstance> cometInstances = instances.stream()
                .filter(
                        instance -> clientInfo.zone().equalsIgnoreCase(instance.get("zone"))
                                && clientInfo.region().equalsIgnoreCase(instance.get("region"))
                                && clientInfo.isp().equalsIgnoreCase(instance.get("isp")))
                .map(instance -> new CometInstance(instance.get("host"),
                        Integer.parseInt(instance.get("netty-port")),
                        Integer.parseInt(instance.get("nacos.weight")),
                        instance.get("nacos.instanceId")))
                .toList();
        if (cometInstances.isEmpty()) {
            return null;
        }
        // 加权一致性哈希路由
        return doSelect(cometInstances, clientInfo);
    }

    /**
     * 获取全部comet实例
     */
    private List<Map<String, String>> getServiceInstances(String applicationName) {
        // 从缓存中获取，无性能问题
        List<ServiceInstance> instances = discoveryClient.getInstances(applicationName);

        if (instances == null || instances.isEmpty()) {
            log.warn("No available instances found for service: {}", applicationName);
            return Collections.emptyList();
        }

        return instances.stream()
                .map(instance -> {
                    Map<String, String> instanceInfo = new HashMap<>();
                    instanceInfo.put("host", instance.getHost());
                    instanceInfo.put("port", String.valueOf(instance.getPort()));
                    Map<String, String> metadata = instance.getMetadata();
                    instanceInfo.putAll(metadata);
                    return instanceInfo;
                }).toList();
    }

    /**
     * 加权一致性哈希路由
     */
    private CometInstance doSelect(List<CometInstance> instances, CometLoadBalanceInfo clientInfo) {
        // 每个可用实例集合对应一个哈希环，如果集权发生变化，需要重建哈希环
        int invokersHashCode = instances.hashCode();
        if (selector == null || selector.identityHashCode != invokersHashCode) {
            try {
                selector = new WeightedConsistentHashSelector(instances, invokersHashCode);
            } catch (NoSuchAlgorithmException e) {
                throw new ApiException(ResultCode.NO_SUCH_ALGORITHM);
            }
        }
        //  依据用户信息选择服务节点
        return selector.select(clientInfo);
    }

    /**
     * 加权一致性哈希负载均衡
     *
     * @author huangqiang
     */
    private static final class WeightedConsistentHashSelector {
        // 一个真实节点对应虚拟节点数
        private static final int VIRTUAL_NODE = 160;
        // 哈希环
        private final TreeMap<Long, CometInstance> virtualInvokers;
        // 哈希选择器唯一性标识
        private final int identityHashCode;
        private final MessageDigest md;

        WeightedConsistentHashSelector(List<CometInstance> instances, int identityHashCode) throws NoSuchAlgorithmException {
            this.virtualInvokers = new TreeMap<>();
            this.identityHashCode = identityHashCode;
            this.md = MessageDigest.getInstance("SHA-256");
            // 虚拟节点总数
            int virtualNodeSum = VIRTUAL_NODE * instances.size();
            // 物理节点权重和
            int weightSum = instances.stream().mapToInt(CometInstance::getWeight).sum();

            for (CometInstance instance : instances) {
                String address = instance.getHost() + ":" + instance.getNettyPort();
                // 当前物理节点对应虚拟节点数
                int nodeSize = instance.getWeight() * virtualNodeSum / weightSum;
                // 将对应全部虚拟节点加入hash环
                for (int i = 0; i < nodeSize / 4; i++) {
                    byte[] digest = md.digest(address.getBytes(StandardCharsets.UTF_8));
                    for (int h = 0; h < 4; h++) {
                        long hashValue = hash(digest, h);
                        virtualInvokers.put(hashValue, instance);
                    }
                }
            }
        }

        /**
         * 依据用户信息选择服务节点
         */
        public CometInstance select(CometLoadBalanceInfo clientInfo) {
            String key = toKey(clientInfo);
            byte[] digest = md.digest(key.getBytes(StandardCharsets.UTF_8));
            // 用户hashValue前4字节数据定位物理服务节点
            return selectForKey(hash(digest, 0));
        }

        /**
         * 生成用户hashValue
         */
        private String toKey(CometLoadBalanceInfo clientInfo) {
            return clientInfo.toString();
        }

        /**
         * 找到在哈希环上用户位置顺时针第一个节点
         */
        private CometInstance selectForKey(long hash) {
            // 第一个大于等于当前hash的节点
            Map.Entry<Long, CometInstance> entry = virtualInvokers.ceilingEntry(hash);
            if (entry == null) {
                // 顺时针方向无可用节点
                entry = virtualInvokers.firstEntry();
            }
            return entry.getValue();
        }

        /**
         * 从digest中取4比特数据
         */
        private long hash(byte[] digest, int number) {
            return (((long) (digest[3 + number * 4] & 0xFF) << 24)
                    | ((long) (digest[2 + number * 4] & 0xFF) << 16)
                    | ((long) (digest[1 + number * 4] & 0xFF) << 8)
                    | (digest[number * 4] & 0xFF))
                    & 0xFFFFFFFFL;
        }
    }
}