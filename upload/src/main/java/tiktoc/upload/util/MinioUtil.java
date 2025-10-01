package tiktoc.upload.util;

import io.minio.GetPresignedObjectUrlArgs;
import io.minio.MinioClient;
import io.minio.errors.*;
import io.minio.http.Method;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tiktoc.upload.config.MinioConfig;

import java.io.IOException;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * minio工具类
 *
 * @author huangqiang
 * @version 1.0
 */
@Service
@Slf4j
public class MinioUtil {

    private final MinioClient minioClient;
    private final MinioConfig minioConfig;


    @Value("${minio.pre-sign-url-expiration}")
    private int PRE_SIGH_URL_TIMEOUT;

    @Autowired
    public MinioUtil(MinioClient minioClient, MinioConfig minioConfig) {
        this.minioClient = minioClient;
        this.minioConfig = minioConfig;

    }

    /**
     * 为视频的全部分片分配上传url
     */
    public Map<Integer, String> preSignedUrl(String fileId, int chunkNum) throws ServerException,
            InsufficientDataException, ErrorResponseException, IOException, NoSuchAlgorithmException,
            InvalidKeyException, InvalidResponseException, XmlParserException, InternalException {

        Map<Integer, String> preSignedUrls = new HashMap<>();
        for (int i = 0; i < chunkNum; i += 1) {
            String chunkObjectName = fileId + "_" + i;
            GetPresignedObjectUrlArgs args = GetPresignedObjectUrlArgs.builder()
                    .method(Method.PUT)
                    .bucket(minioConfig.getBucketName())
                    .object(chunkObjectName)
                    .expiry(PRE_SIGH_URL_TIMEOUT, TimeUnit.SECONDS)
                    .build();
            String url = minioClient.getPresignedObjectUrl(args);
            preSignedUrls.put(i, url);
        }
        return preSignedUrls;
    }
}