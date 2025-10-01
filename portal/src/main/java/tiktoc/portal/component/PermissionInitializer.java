package tiktoc.portal.component;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tiktoc.common.constant.AuthCacheKey;
import tiktoc.common.service.RedisService;
import tiktoc.mbg.mapper.UmsPermissionMapper;
import tiktoc.mbg.model.UmsPermission;
import tiktoc.mbg.model.UmsPermissionExample;

import javax.annotation.PostConstruct;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 启动时加载页面所需权限到Redis
 *
 * @author huangqiang
 * @version 1.0
 */
@Slf4j
@Component
public class PermissionInitializer {

    UmsPermissionMapper mapper;
    RedisService redisService;

    @Autowired
    public PermissionInitializer(UmsPermissionMapper mapper, RedisService redisService) {
        this.mapper = mapper;
        this.redisService = redisService;
    }

    /**
     * rbac权限初始化
     */
    @PostConstruct
    public void init() {
        UmsPermissionExample example = new UmsPermissionExample();
        example.createCriteria().andValueIsNotNull().andUriIsNotNull();
        List<UmsPermission> permissions = mapper.selectByExample(example);
        log.info("Loaded {} permissions from database", permissions.size());
        Map<String, String> permissionMap = new HashMap<>();
        for (UmsPermission permission : permissions) {
            String uri = permission.getUri();
            String value = permission.getValue();
            permissionMap.put(uri, value);
        }
        redisService.hSetAll(AuthCacheKey.PATH_RESOURCE_MAP, permissionMap);
        log.info("Permissions initialized in Redis with key: {}", AuthCacheKey.PATH_RESOURCE_MAP);
    }
}