package tiktoc.message;

import org.apache.dubbo.config.spring.context.annotation.EnableDubbo;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * @author huangqiang 2025/4/20 下午3:43
 * @version 1.0
 * @since 1.0
 */
@EnableScheduling
@EnableDubbo
@SpringBootApplication
public class MessageApp {

    public static void main(String[] args) {
        SpringApplication.run(MessageApp.class, args);
    }

}