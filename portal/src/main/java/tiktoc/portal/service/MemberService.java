package tiktoc.portal.service;


import cn.dev33.satoken.stp.SaTokenInfo;
import org.springframework.transaction.annotation.Transactional;
import tiktoc.mbg.model.UmsMember;

import java.util.List;

/**
 * 会员管理Service
 *
 * @author huangqiang
 */
public interface MemberService {
    /**
     * 根据用户名获取会员
     */
    UmsMember getByUsername(String username);

    /**
     * 根据会员编号获取会员
     */
    UmsMember getById(Long id);

    /**
     * 用户注册
     */
    @Transactional
    void register(String username, String password, String telephone, String authCode);

    /**
     * 生成验证码
     */
    String generateAuthCode(String telephone);


    /**
     * 获取当前登录会员
     */
    UmsMember getCurrentMember();


    /**
     * 登录后获取token
     */
    SaTokenInfo login(String username, String password, String platform);

    /**
     * 登出功能
     */
    void logout();

    /**
     * 获取当前登录会员的权限
     */
    List<String> getPermissionByMemberId(Long id);

    /**
     * 获取当前登录会员的角色
     */
    List<String> getRolesByMemberId(Long id);

}
