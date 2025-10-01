package tiktoc.comet;


import org.apache.dubbo.config.spring.context.annotation.EnableDubbo;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableDiscoveryClient
@SpringBootApplication
@EnableDubbo
@EnableScheduling
public class CometApp {
    public static void main(String[] args) {
        SpringApplication.run(CometApp.class, args);
    }
}