package tiktoc.post;

import org.apache.dubbo.config.spring.context.annotation.EnableDubbo;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Hello world!
 */
@EnableDiscoveryClient
@SpringBootApplication(scanBasePackages = "tiktoc")
@EnableScheduling
@EnableDubbo
public class PostApp {

    public static void main(String[] args) {
        SpringApplication.run(PostApp.class, args);
    }

}
