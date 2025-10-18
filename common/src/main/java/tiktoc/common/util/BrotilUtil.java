package tiktoc.common.util;

import com.aayushatharva.brotli4j.Brotli4jLoader;
import com.aayushatharva.brotli4j.decoder.Decoder;
import com.aayushatharva.brotli4j.decoder.DirectDecompress;
import com.aayushatharva.brotli4j.encoder.Encoder;
import tiktoc.common.constant.ResultCode;
import tiktoc.common.exception.ApiException;

import java.io.IOException;

/**
 * brotil压缩算法，用于压缩批量video/live 消息
 */
public class BrotilUtil {
    // Brotli4j 加载器
    static {
        try {
            Brotli4jLoader.ensureAvailability();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to load Brotli4j native library", e);
        }
    }

    private BrotilUtil() {
    }

    /**
     * 将对象序列化并使用Brotli压缩.
     */
    public static <T> byte[] compress(T object) {
        if (object == null) {
            return new byte[0];
        }

        // 序列化
        byte[] serializedData = KryoSerializer.serialize(object);
        // 压缩
        try {
            return Encoder.compress(serializedData, new Encoder.Parameters());
        } catch (IOException e) {
            throw new ApiException(ResultCode.COMPRESSION_FAILED);
        }
    }

    /**
     * 压缩的数据解压缩并反序列化为对象
     */
    public static <T> T decompress(byte[] compressedData, Class<T> clazz) throws IOException {
        if (compressedData == null || compressedData.length == 0) {
            return null;
        }
        // 解压
        DirectDecompress decompressedResult = Decoder.decompress(compressedData);
        byte[] decompressedData = decompressedResult.getDecompressedData();
        // 反序列化
        return KryoSerializer.deserialize(decompressedData, clazz);
    }

}