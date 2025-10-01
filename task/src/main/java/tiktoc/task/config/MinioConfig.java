package tiktoc.task.config;

import io.minio.BucketExistsArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.errors.*;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;

/**
 * MinIO配置类
 *
 * @author huangqiang
 * @version 1.0
 */
@Configuration
@Data
@Slf4j
public class MinioConfig {
    @Value("${minio.endpoint}")
    private String endpoint;
    @Value("${minio.rawBucketName}")
    private String rawBucketName;
    @Value("${minio.bucketName}")
    private String bucketName;
    @Value("${minio.accessKey}")
    private String accessKey;
    @Value("${minio.secretKey}")
    private String secretKey;

    @Bean
    public MinioClient minioClient() throws InsufficientDataException, IOException, NoSuchAlgorithmException,
            InvalidKeyException, io.minio.errors.ServerException, ErrorResponseException, InvalidResponseException,
            XmlParserException, InternalException {
        MinioClient minioClient = MinioClient.builder()
                .endpoint(endpoint)
                .credentials(accessKey, secretKey)
                .build();
        boolean isExist = minioClient.bucketExists(BucketExistsArgs.builder().bucket(bucketName).build());
        if (isExist) {
            log.warn("存储桶已经存在");
        } else {
            // 创建存储桶并设置只读权限
            minioClient.makeBucket(MakeBucketArgs.builder().bucket(bucketName).build());
            log.info("存储桶 '{}' 创建成功", bucketName);
        }

        return minioClient;
    }
}