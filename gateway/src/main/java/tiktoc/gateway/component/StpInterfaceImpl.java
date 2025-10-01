package tiktoc.gateway.component;

import cn.dev33.satoken.stp.StpInterface;
import org.springframework.stereotype.Component;
import tiktoc.common.constant.AuthCacheKey;
import tiktoc.common.dto.member.MemberDto;
import tiktoc.gateway.util.StpMemberUtil;

import java.util.List;

/**
 * sa-token接口，用户权限和角色信息获取实现类
 *
 * @author huangqiang
 */
@Component
public class StpInterfaceImpl implements StpInterface {

    @Override
    public List<String> getPermissionList(Object loginId, String loginType) {
        // 返回此loginId拥有的权限码列表
        MemberDto userdto = (MemberDto) StpMemberUtil.getSession().get(AuthCacheKey.STP_MEMBER_INFO);
        return userdto.getPermissionList();

    }

    @Override
    public List<String> getRoleList(Object loginId, String loginType) {
        // 返回此 loginId 拥有的角色码列表
        MemberDto userdto = (MemberDto) StpMemberUtil.getSession().get(AuthCacheKey.STP_MEMBER_INFO);
        return userdto.getRoleList();

    }

}
