package tiktoc.push.router;

import org.apache.dubbo.common.URL;
import org.apache.dubbo.rpc.cluster.Router;
import org.apache.dubbo.rpc.cluster.RouterFactory;

/**
 * ServerIdRouter 工厂类
 * 用于创建 ServerIdRouter 实例
 *
 * @author huangqiang
 * @version 1.0
 * @since 1.0
 */
public class ServerIdRouterFactory implements RouterFactory {

    @Override
    public Router getRouter(URL url) {
        return new ServerIdRouter(url);
    }
}
