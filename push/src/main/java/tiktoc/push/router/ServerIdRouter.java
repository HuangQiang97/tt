package tiktoc.push.router;

import lombok.extern.slf4j.Slf4j;
import org.apache.dubbo.common.URL;
import org.apache.dubbo.common.utils.CollectionUtils;
import org.apache.dubbo.common.utils.StringUtils;
import org.apache.dubbo.rpc.Invocation;
import org.apache.dubbo.rpc.Invoker;
import org.apache.dubbo.rpc.RpcContext;
import org.apache.dubbo.rpc.RpcException;
import org.apache.dubbo.rpc.cluster.router.AbstractRouter;
import tiktoc.common.api.RouterCometService;
import tiktoc.common.constant.DubboRouterKey;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 根据 RpcContext attachment 中的 target.server.id 筛选 Provider Invoker.
 *
 * @author huangqiang 2025/5/6 上午12:16
 * @version 1.0
 * @since 1.0
 */
@Slf4j
public class ServerIdRouter extends AbstractRouter {

    // serverId Key - 用于从attachment中获取目标服务器ID
    private static final String TARGET_SERVER_ID_KEY = DubboRouterKey.TARGET_SERVER_ID_KEY;
    // Nacos metadata 中 serverId 对应的 Key
    private static final String INSTANCE_ID_KEY = DubboRouterKey.NACOS_INSTANCE_ID_KEY;

    public ServerIdRouter(URL url) {
        super(url);
        // 添加初始化日志，确认路由器被正确创建
        log.info("ServerIdRouter initialized for URL: {}", url);
    }

    @Override
    public <T> List<Invoker<T>> route(List<Invoker<T>> invokers, URL url, Invocation invocation) throws RpcException {
        if (CollectionUtils.isEmpty(invokers)) {
            return invokers;
        }

        // 修正：使用接口类型判断，更加准确
        Class<?> serviceInterface = null;
        if (!invokers.isEmpty()) {
            serviceInterface = invokers.get(0).getInterface();
        }

        // 只对 RouterCometService 接口进行路由
        if (serviceInterface == null || !RouterCometService.class.isAssignableFrom(serviceInterface)) {
            log.debug("Not RouterCometService call, skipping routing. Interface: {}",
                    serviceInterface != null ? serviceInterface.getSimpleName() : "unknown");
            return invokers;
        }

        // 从 RpcContext 获取 attachment
        final String targetServerId = RpcContext.getContext().getAttachment(TARGET_SERVER_ID_KEY);

        // 没有指定 targetServerId，则所有 invoker 都可用
        if (StringUtils.isEmpty(targetServerId)) {
            log.debug("No target server id specified, returning all invokers");
            return invokers;
        }

        log.debug("Routing to target server id: {}", targetServerId);

        // 过滤 Invoker 列表
        List<Invoker<T>> result = invokers.stream()
                .filter(invoker -> {
                    // 获得Nacos 注册的key为"nacos.instanceId"的元数据
                    URL invokerUrl = invoker.getUrl();
                    String currentServerId = invokerUrl.getParameter(INSTANCE_ID_KEY);

                    boolean matches = targetServerId.equals(currentServerId);
                    log.debug("Invoker {} server id: {}, matches: {}",
                            invokerUrl.getAddress(), currentServerId, matches);
                    return matches;
                })
                .collect(Collectors.toList());

        if (CollectionUtils.isEmpty(result)) {
            log.warn("ServerIdRouter: No provider found matching target.server.id = {}. Available invokers: {}",
                    targetServerId,
                    invokers.stream()
                            .map(invoker -> invoker.getUrl().getAddress() + ":" + invoker.getUrl().getParameter(INSTANCE_ID_KEY))
                            .collect(Collectors.toList()));
            // 如果没有匹配的实例，返回所有实例作为降级策略
            return invokers;
        } else {
            log.debug("ServerIdRouter: Found {} providers matching target.server.id = {}",
                    result.size(), targetServerId);
        }

        return result;
    }

    // router优先级
    @Override
    public int getPriority() {
        return 10;
    }
}
