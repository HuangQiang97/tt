package tiktoc.common.constant;

/**
 * Dubbo 路由相关常量
 *
 * @author huangqiang
 */
public class DubboRouterKey {

    /**
     * RpcContext attachment 中目标服务器ID的键名
     */
    public static final String TARGET_SERVER_ID_KEY = "target.server.id";

    /**
     * Nacos 实例元数据中服务器ID的键名
     */
    public static final String NACOS_INSTANCE_ID_KEY = "nacos.instanceId";

    private DubboRouterKey() {
        // 工具类，不允许实例化
    }
}