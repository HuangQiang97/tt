package tiktoc.portal;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * @author huangqiang
 */
@EnableDiscoveryClient
@SpringBootApplication(scanBasePackages = "tiktoc")
public class PortalApp {

    public static void main(String[] args) {
        SpringApplication.run(PortalApp.class, args);
    }

}
