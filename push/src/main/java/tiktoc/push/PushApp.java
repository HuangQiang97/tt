package tiktoc.push;

import org.apache.dubbo.config.spring.context.annotation.EnableDubbo;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * @author huangqiang 2025/4/26 下午9:45
 * @version 1.0
 * @since 1.0
 */
@SpringBootApplication
@EnableDubbo
@EnableDiscoveryClient
public class PushApp {
    public static void main(String[] args) {
        SpringApplication.run(PushApp.class, args);
    }
}