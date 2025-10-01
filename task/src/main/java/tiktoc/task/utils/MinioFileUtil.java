package tiktoc.task.utils;

import io.minio.DownloadObjectArgs;
import io.minio.MinioClient;
import io.minio.ObjectWriteResponse;
import io.minio.UploadObjectArgs;
import io.minio.errors.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tiktoc.task.config.MinioConfig;
import tiktoc.task.config.ProcessConfig;

import java.io.IOException;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;

/**
 * minio上传、下载工具
 *
 * @author huangqiang
 * @version 1.0
 */
@Slf4j
@Component
public class MinioFileUtil {

    MinioClient minioClient;
    MinioConfig config;
    ProcessConfig processConfig;

    @Autowired
    public MinioFileUtil(MinioClient minioClient, MinioConfig config, ProcessConfig processConfig) {
        this.minioClient = minioClient;
        this.config = config;
        this.processConfig = processConfig;
    }

    /**
     * 上传filePath对应文件到 MinIO 存储桶的objectName
     */
    public String upload(String filePath, String objectName, String contentType)
            throws IOException, ServerException,
            InsufficientDataException, ErrorResponseException, NoSuchAlgorithmException,
            InvalidKeyException,
            InvalidResponseException, XmlParserException, InternalException {
        ObjectWriteResponse response = minioClient.uploadObject(
                UploadObjectArgs.builder()
                        .bucket(config.getBucketName())
                        .object(objectName)
                        .filename(filePath)
                        .contentType(contentType)
                        .build());
        log.info("Successfully uploaded '{}' as '{}' to bucket '{}'. ETag: {}", filePath, objectName,
                response.bucket(),
                response.etag());

        // 如果存储桶不是公开的，这个 URL 可能无法直接访问，需要生成预签名 URL (pre-signed URL)。
        return config.getEndpoint() + "/" + config.getBucketName() + "/" + objectName;
    }

    /**
     * 根据对象名称从 MinIO 存储桶下载文件到文件路径
     */
    public void download(String filePath, String objectName) throws ServerException, InsufficientDataException,
            ErrorResponseException, IOException, NoSuchAlgorithmException, InvalidKeyException,
            InvalidResponseException, XmlParserException, InternalException {
        log.info("Attempting to download object '{}' from bucket '{}' to '{}'", objectName,
                config.getBucketName(),
                filePath);
        minioClient.downloadObject(
                DownloadObjectArgs.builder()
                        .bucket(config.getRawBucketName())
                        .object(objectName)
                        .filename(processConfig.workspacePath + filePath)
                        .overwrite(true)
                        .build());
        log.info("Successfully downloaded object '{}' from bucket '{}' to '{}'", objectName,
                config.getBucketName(),
                filePath);
    }
}