package tiktoc.portal.service.impl;

import cn.dev33.satoken.stp.SaTokenInfo;
import cn.hutool.crypto.digest.BCrypt;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import tiktoc.common.constant.AuthCacheKey;
import tiktoc.common.constant.ResultCode;
import tiktoc.common.dto.member.MemberDto;
import tiktoc.common.exception.ApiException;
import tiktoc.mbg.mapper.UmsMemberMapper;
import tiktoc.mbg.mapper.UmsMemberPermissionRelationMapper;
import tiktoc.mbg.mapper.UmsMemberRoleRelationMapper;
import tiktoc.mbg.model.UmsMember;
import tiktoc.mbg.model.UmsMemberExample;
import tiktoc.mbg.model.UmsMemberPermissionRelation;
import tiktoc.mbg.model.UmsMemberRoleRelation;
import tiktoc.portal.service.MemberCacheService;
import tiktoc.portal.service.MemberService;
import tiktoc.portal.util.StpMemberUtil;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;

/**
 * 会员管理Service实现类
 *
 * @author huangqiang
 */
@Slf4j
@Service
public class MemberServiceImpl implements MemberService {
    private final UmsMemberMapper memberMapper;
    private final MemberCacheService memberCacheService;
    private final UmsMemberRoleRelationMapper memberRoleRelationMapper;
    private final UmsMemberPermissionRelationMapper memberPermissionRelationMapper;
    private final java.security.SecureRandom secureRandom;


    @Autowired
    public MemberServiceImpl(UmsMemberRoleRelationMapper memberRoleRelationMapper,
                             UmsMemberPermissionRelationMapper memberPermissionRelationMapper,
                             UmsMemberMapper memberMapper,
                             MemberCacheService memberCacheService) {
        this.memberRoleRelationMapper = memberRoleRelationMapper;
        this.memberPermissionRelationMapper = memberPermissionRelationMapper;
        this.memberMapper = memberMapper;
        this.memberCacheService = memberCacheService;
        this.secureRandom = new java.security.SecureRandom();
    }

    @Override
    public UmsMember getByUsername(String username) {
        UmsMemberExample example = new UmsMemberExample();
        example.createCriteria().andUsernameEqualTo(username);
        List<UmsMember> memberList = memberMapper.selectByExample(example);
        if (CollectionUtils.isEmpty(memberList)) {
            log.error("用户名不存在:{}", username);
            throw new ApiException(ResultCode.NO_SUCH_USER);
        }
        return memberList.getFirst();
    }

    @Override
    public UmsMember getById(Long memberId) {
        UmsMember member = memberMapper.selectByPrimaryKey(memberId);
        if (member == null) {
            log.error("会员不存在:{}", memberId);
            throw new ApiException(ResultCode.NO_SUCH_USER);
        }
        return member;
    }

    @Override
    public List<String> getRolesByMemberId(Long memberId) {
        UmsMemberRoleRelation roles = memberRoleRelationMapper.selectByMemberId(memberId);
        if (roles == null) {
            return new ArrayList<>();
        }
        return roles.getRoleList();
    }

    @Override
    public List<String> getPermissionByMemberId(Long memberId) {
        UmsMemberPermissionRelation permissions = memberPermissionRelationMapper.selectByMemberId(memberId);
        if (permissions == null) {
            return new ArrayList<>();
        }
        return permissions.getPermissionList();
    }

    /**
     * 用户注册
     */
    @Override
    public void register(String username, String password, String telephone, String authCode) {
        verifyParameter(username, telephone, authCode);
        // 没有该用户进行添加操作
        saveMember(username, password, telephone);
        log.info("用户注册成功:{}", username);
    }

    private void saveMember(String username, String password, String telephone) {
        // 基本信息
        UmsMember umsMember = new UmsMember();
        umsMember.setUsername(username);
        umsMember.setPhone(telephone);
        umsMember.setPassword(BCrypt.hashpw(password));
        umsMember.setCreateTime(new Date());
        umsMember.setStatus(1);
        memberMapper.insert(umsMember);
        umsMember.setPassword(null);

        // 角色信息
        UmsMemberRoleRelation memberRoleRelation = new UmsMemberRoleRelation();
        memberRoleRelation.setMemberId(umsMember.getId());
        memberRoleRelation.setRoleList(List.of("LOGIN_MEMBER"));
        memberRoleRelationMapper.insert(memberRoleRelation);
    }

    private void verifyParameter(String username, String telephone, String authCode) {
        // 验证验证码
        if (!verifyAuthCode(authCode, telephone)) {
            log.error("验证码错误:{}", authCode);
        }
        // 查询是否已有该用户
        UmsMemberExample example = new UmsMemberExample();
        example.createCriteria().andUsernameEqualTo(username);
        example.or(example.createCriteria().andPhoneEqualTo(telephone));
        List<UmsMember> umsMembers = memberMapper.selectByExample(example);
        if (!CollectionUtils.isEmpty(umsMembers)) {
            log.error("用户名或手机号已存在:{}", username);
            throw new ApiException(ResultCode.DUPLICATE_USERNAME_PHONE);
        }
    }

    @Override
    public String generateAuthCode(String telephone) {
        String authCode = String.valueOf(secureRandom.nextInt(1000000));
        memberCacheService.setAuthCode(telephone, authCode);
        log.info("生成验证码成功: {}", telephone);
        return authCode;
    }

    @Override
    public UmsMember getCurrentMember() {
        MemberDto memberDto = (MemberDto) StpMemberUtil.getSession().get(AuthCacheKey.STP_MEMBER_INFO);
        UmsMember member = memberCacheService.getMember(memberDto.getMemberId());
        if (member == null) {
            member = getById(memberDto.getMemberId());
            memberCacheService.setMember(member);
            log.info("从数据库中获取会员信息: {}", member.getUsername());
        }
        return member;
    }

    @Override
    public SaTokenInfo login(String username, String password, String platform) {
        UmsMember member = getByUsername(username);
        if (!BCrypt.checkpw(password, member.getPassword())) {
            log.error("密码不正确");
            throw new ApiException(ResultCode.WRONG_USERNAME_PASSWORD);
        }
        Long memberId = member.getId();
        // 登录校验成功后，实现登录
        String platformKey = platform + ":" + memberId + ":" + UUID.randomUUID();
        StpMemberUtil.login(memberId, platformKey);
        memberCacheService.setMember(member);
        // 设置用户信息到Redis
        MemberDto memberDto = MemberDto.builder()
                .memberId(memberId)
                .memberName(member.getUsername())
                .platformKey(platformKey)
                .roleList(getRolesByMemberId(memberId))
                .permissionList(getPermissionByMemberId(memberId))
                .build();

        // 将用户信息存储到Session中
        StpMemberUtil.getSession().set(AuthCacheKey.STP_MEMBER_INFO, memberDto);
        // 获取当前登录用户Token信息
        return StpMemberUtil.getTokenInfo();
    }

    @Override
    public void logout() {
        MemberDto memberDto = (MemberDto) StpMemberUtil.getSession().get(AuthCacheKey.STP_MEMBER_INFO);
        Long memberId = memberDto.getMemberId();
        // 登出当前设备
        StpMemberUtil.logout(memberId, memberDto.getPlatformKey());
        log.info("用户登出成功: {}", memberDto.getMemberName());
        if (!StpMemberUtil.isLogin(memberId)) {
            // 如果全部设备已登出，删除缓存信息
            memberCacheService.delMember(memberId);
            log.info("用户缓存信息已删除: {}", memberDto.getMemberName());
        }
    }

    /**
     * 对输入的验证码进行校验
     */
    private boolean verifyAuthCode(String authCode, String telephone) {
        String realAuthCode = memberCacheService.getAuthCode(telephone);
        return authCode.equals(realAuthCode);
    }

}
