package tiktoc.post.config;

import com.sankuai.inf.leaf.IDGen;
import com.sankuai.inf.leaf.snowflake.SnowflakeIDGenImpl;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 雪花算法配置
 *
 * @author huangqiang
 */
@Configuration
public class SnowflakeConfig {
    @Value("${snowflake.zk-addr}")
    String ZK_ADDRESS;
    @Value("${snowflake.service-port}")
    int SERVICE_PORT;

    @Bean
    public IDGen snowflake() {
        return new SnowflakeIDGenImpl(ZK_ADDRESS, SERVICE_PORT);
    }
}
