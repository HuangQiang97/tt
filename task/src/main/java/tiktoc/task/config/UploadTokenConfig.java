package tiktoc.task.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tiktoc.common.util.UploadTokenUtil;

/**
 * 每次上传为用户分配upload-token，载荷为上传任务元数据，避免之后交互大量传参
 */
@Configuration
public class UploadTokenConfig {
    @Value("${jwt.secret}")
    private String secret;
    @Value("${jwt.expiration-ms}")
    private long expirationMs;

    @Bean
    public UploadTokenUtil uploadTokenTools() {
        return new UploadTokenUtil(secret, expirationMs);
    }
}
