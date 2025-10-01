package tiktoc.common.constant;

/**
 * 权限相关缓存key常量定义
 *
 * @author huangqiang
 */
public class AuthCacheKey {

    /**
     * Redis缓存权限规则（路径->资源）
     */
    public static final String PATH_RESOURCE_MAP = "auth:pathResourceMap";

    /**
     * sa-token session中存储的会员信息
     */
    public static final String STP_MEMBER_INFO = "memberInfo";

    private AuthCacheKey() {

    }

}
