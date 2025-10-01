package tiktoc.leaderboard;


import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@EnableDiscoveryClient
@SpringBootApplication(scanBasePackages = "tiktoc")
public class LeaderboardApp {

    public static void main(String[] args) {
        SpringApplication.run(LeaderboardApp.class, args);
    }

}
