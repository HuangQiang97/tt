package tiktoc.common.util;


import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import tiktoc.common.constant.ResultCode;
import tiktoc.common.dto.video.VideoProcessTask;
import tiktoc.common.exception.ApiException;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Optional;

/**
 * upload-token工具，将视频处理的基础信息保存到token，避免大量传递参数
 */
@Slf4j
public class UploadTokenUtil {


    // 载荷
    private static final String CLAIM_KEY_VIDEO_ID = "vid";
    private static final String CLAIM_KEY_WATERMARK = "wm";
    private static final String CLAIM_KEY_CHUNK_NUM = "cn";
    private final SecretKey secretKey;
    private final long expirationMs;

    public UploadTokenUtil(@Value("${jwt.secret}") String secret,
                           @Value("${jwt.expiration-ms}") long expirationMs) {
        this.secretKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expirationMs = expirationMs;
    }

    /**
     * 生成 JWT
     */
    public String generateToken(VideoProcessTask task) {
        if (task == null || task.getVideoId() == null) {
            throw new ApiException(ResultCode.ILLEGAL_PARAMETER);
        }

        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + expirationMs);

        return Jwts.builder()
                // 设置自定义载荷
                .claim(CLAIM_KEY_VIDEO_ID, task.getVideoId())
                .claim(CLAIM_KEY_WATERMARK, task.getWatermark())
                .claim(CLAIM_KEY_CHUNK_NUM, task.getChunkNum())
                // 设置主题
                .subject(task.getVideoId())
                // 设置签发时间
                .issuedAt(now)
                // 设置过期时间
                .expiration(expiryDate)
                // 设置签名算法和密钥
                .signWith(secretKey)
                // 构建并序列化为紧凑的字符串
                .compact();
    }

    /**
     * 从 JWT 中解析出 VideoProcessTask 对象
     */
    public Optional<VideoProcessTask> parseToken(String token) {
        Claims payload;
        try {
            Jws<Claims> claimsJws = Jwts.parser()
                    .verifyWith(secretKey)
                    .build()
                    .parseSignedClaims(token);
            payload = claimsJws.getPayload();
        } catch (ExpiredJwtException e) {
            log.error("Request to parse expired JWT : {} failed : {}", token, e.getMessage());
            throw new ApiException(ResultCode.TOKEN_EXPIRED);
        }
        VideoProcessTask task = new VideoProcessTask();
        task.setVideoId(payload.get(CLAIM_KEY_VIDEO_ID, String.class));
        task.setWatermark(payload.get(CLAIM_KEY_WATERMARK, String.class));
        task.setChunkNum(payload.get(CLAIM_KEY_CHUNK_NUM, Integer.class));

        return Optional.of(task);
    }
}