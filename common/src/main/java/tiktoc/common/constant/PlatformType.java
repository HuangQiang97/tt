package tiktoc.common.constant;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

import java.util.Arrays;

/**
 * 平台类型枚举
 */
public enum PlatformType {
    WEB("web"),
    IOS("ios-app"),
    ANDROID("android-app"),
    DESKTOP("desktop-app"),
    UNKNOWN("unknown");


    private final String value;

    PlatformType(String value) {
        this.value = value;
    }

    /**
     * 根据字符串值获取枚举
     */
    @JsonCreator
    public static PlatformType fromValue(String value) {
        if (value == null) {
            return UNKNOWN;
        }
        return Arrays.stream(PlatformType.values())
                .filter(platform -> platform.value.equalsIgnoreCase(value))
                .findFirst()
                .orElse(UNKNOWN);
    }

    /**
     * 校验平台类型是否合法
     */
    public static boolean isValid(String platform) {
        PlatformType platformType = fromValue(platform);
        return platformType != null && platformType != UNKNOWN;
    }

    @JsonValue
    public String getValue() {
        return value;
    }
}