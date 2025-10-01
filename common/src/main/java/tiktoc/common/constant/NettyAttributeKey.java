package tiktoc.common.constant;

import io.netty.util.AttributeKey;

/**
 * Netty属性键常量定义
 *
 * @author huangqiang 2025/5/14 下午9:51
 * @version 1.0
 * @since 1.0
 */
public class NettyAttributeKey {
    public static final AttributeKey<String> MEMBER_ID = AttributeKey.valueOf("MEMBER_ID");
    public static final AttributeKey<String> PLATFORM_KEY = AttributeKey.valueOf("PLATFORM_KEY");

    private NettyAttributeKey() {
    }
}