package tiktoc.portal.service.impl;

import cn.dev33.satoken.stp.SaTokenInfo;
import cn.hutool.crypto.digest.BCrypt;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import tiktoc.common.constant.AuthCacheKey;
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

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * MemberServiceImpl 单元测试类
 */
@ExtendWith(MockitoExtension.class)
class MemberServiceImplUnitTest {

    @Mock
    private UmsMemberMapper memberMapper;

    @Mock
    private MemberCacheService memberCacheService;

    @Mock
    private UmsMemberRoleRelationMapper memberRoleRelationMapper;

    @Mock
    private UmsMemberPermissionRelationMapper memberPermissionRelationMapper;

    @InjectMocks
    private MemberService memberService;

    private UmsMember testMember;
    private MemberDto testMemberDto;

    @BeforeEach
    void setUp() {
        testMember = new UmsMember();
        testMember.setId(1L);
        testMember.setUsername("testuser");
        testMember.setPhone("13800138000");
        testMember.setPassword(BCrypt.hashpw("password123"));
        testMember.setStatus(1);
        testMember.setCreateTime(new Date());

        testMemberDto = MemberDto.builder()
                .memberId(1L)
                .memberName("testuser")
                .platformKey("web:1:uuid")
                .roleList(List.of("LOGIN_MEMBER"))
                .permissionList(List.of("READ"))
                .build();
    }

    @Test
    void getByUsername_ExistingUser_ShouldReturnMember() {
        // Given
        String username = "testuser";
        when(memberMapper.selectByExample(any(UmsMemberExample.class)))
                .thenReturn(List.of(testMember));

        // When
        UmsMember result = memberService.getByUsername(username);

        // Then
        assertNotNull(result);
        assertEquals(username, result.getUsername());
        verify(memberMapper).selectByExample(any(UmsMemberExample.class));
    }

    @Test
    void getByUsername_NonExistingUser_ShouldThrowException() {
        // Given
        String username = "nonexistent";
        when(memberMapper.selectByExample(any(UmsMemberExample.class)))
                .thenReturn(new ArrayList<>());

        // When & Then
        ApiException exception = assertThrows(ApiException.class,
                () -> memberService.getByUsername(username));
        assertTrue(exception.getMessage().contains("用户名不存在"));
        verify(memberMapper).selectByExample(any(UmsMemberExample.class));
    }

    @Test
    void getById_ExistingMember_ShouldReturnMember() {
        // Given
        Long memberId = 1L;
        when(memberMapper.selectByPrimaryKey(memberId)).thenReturn(testMember);

        // When
        UmsMember result = memberService.getById(memberId);

        // Then
        assertNotNull(result);
        assertEquals(memberId, result.getId());
        verify(memberMapper).selectByPrimaryKey(memberId);
    }

    @Test
    void getById_NonExistingMember_ShouldThrowException() {
        // Given
        Long memberId = 999L;
        when(memberMapper.selectByPrimaryKey(memberId)).thenReturn(null);

        // When & Then
        ApiException exception = assertThrows(ApiException.class,
                () -> memberService.getById(memberId));
        assertTrue(exception.getMessage().contains("会员不存在"));
        verify(memberMapper).selectByPrimaryKey(memberId);
    }

    @Test
    void getRolesByMemberId_ExistingRoles_ShouldReturnRoleList() {
        // Given
        Long memberId = 1L;
        UmsMemberRoleRelation roleRelation = new UmsMemberRoleRelation();
        roleRelation.setMemberId(memberId);
        roleRelation.setRoleList(List.of("LOGIN_MEMBER", "ADMIN"));
        when(memberRoleRelationMapper.selectByMemberId(memberId)).thenReturn(roleRelation);

        // When
        List<String> result = memberService.getRolesByMemberId(memberId);

        // Then
        assertNotNull(result);
        assertEquals(2, result.size());
        assertTrue(result.contains("LOGIN_MEMBER"));
        assertTrue(result.contains("ADMIN"));
        verify(memberRoleRelationMapper).selectByMemberId(memberId);
    }

    @Test
    void getRolesByMemberId_NoRoles_ShouldReturnEmptyList() {
        // Given
        Long memberId = 1L;
        when(memberRoleRelationMapper.selectByMemberId(memberId)).thenReturn(null);

        // When
        List<String> result = memberService.getRolesByMemberId(memberId);

        // Then
        assertNotNull(result);
        assertTrue(result.isEmpty());
        verify(memberRoleRelationMapper).selectByMemberId(memberId);
    }

    @Test
    void getPermissionByMemberId_ExistingPermissions_ShouldReturnPermissionList() {
        // Given
        Long memberId = 1L;
        UmsMemberPermissionRelation permissionRelation = new UmsMemberPermissionRelation();
        permissionRelation.setMemberId(memberId);
        permissionRelation.setPermissionList(List.of("READ", "WRITE"));
        when(memberPermissionRelationMapper.selectByMemberId(memberId)).thenReturn(permissionRelation);

        // When
        List<String> result = memberService.getPermissionByMemberId(memberId);

        // Then
        assertNotNull(result);
        assertEquals(2, result.size());
        assertTrue(result.contains("READ"));
        assertTrue(result.contains("WRITE"));
        verify(memberPermissionRelationMapper).selectByMemberId(memberId);
    }

    @Test
    void getPermissionByMemberId_NoPermissions_ShouldReturnEmptyList() {
        // Given
        Long memberId = 1L;
        when(memberPermissionRelationMapper.selectByMemberId(memberId)).thenReturn(null);

        // When
        List<String> result = memberService.getPermissionByMemberId(memberId);

        // Then
        assertNotNull(result);
        assertTrue(result.isEmpty());
        verify(memberPermissionRelationMapper).selectByMemberId(memberId);
    }

    @Test
    void register_ValidParameters_ShouldRegisterSuccessfully() {
        // Given
        String username = "newuser";
        String password = "password123";
        String telephone = "13800138001";
        String authCode = "123456";

        when(memberCacheService.getAuthCode(telephone)).thenReturn(authCode);
        when(memberMapper.selectByExample(any(UmsMemberExample.class))).thenReturn(new ArrayList<>());
        when(memberMapper.insert(any(UmsMember.class))).thenReturn(1);

        // When
        assertDoesNotThrow(() -> memberService.register(username, password, telephone, authCode));

        // Then
        verify(memberCacheService).getAuthCode(telephone);
        verify(memberMapper).selectByExample(any(UmsMemberExample.class));
        verify(memberMapper).insert(any(UmsMember.class));
        verify(memberRoleRelationMapper).insert(any(UmsMemberRoleRelation.class));
    }

    @Test
    void register_ExistingUser_ShouldThrowException() {
        // Given
        String username = "existinguser";
        String password = "password123";
        String telephone = "13800138000";
        String authCode = "123456";

        when(memberCacheService.getAuthCode(telephone)).thenReturn(authCode);
        when(memberMapper.selectByExample(any(UmsMemberExample.class))).thenReturn(List.of(testMember));

        // When & Then
        ApiException exception = assertThrows(ApiException.class,
                () -> memberService.register(username, password, telephone, authCode));
        assertTrue(exception.getMessage().contains("用户名或手机号已存在"));
        verify(memberCacheService).getAuthCode(telephone);
        verify(memberMapper).selectByExample(any(UmsMemberExample.class));
        verify(memberMapper, never()).insert(any(UmsMember.class));
    }

    @Test
    void generateAuthCode_ValidTelephone_ShouldReturnAuthCode() {
        // Given
        String telephone = "13800138000";
        doNothing().when(memberCacheService).setAuthCode(eq(telephone), anyString());

        // When
        String result = memberService.generateAuthCode(telephone);

        // Then
        assertNotNull(result);
        assertEquals(6, result.length());
        verify(memberCacheService).setAuthCode(eq(telephone), anyString());
    }

    @Test
    void getCurrentMember_FromCache_ShouldReturnCachedMember() {
        // Given
        try (MockedStatic<StpMemberUtil> mockedStpUtil = mockStatic(StpMemberUtil.class)) {
            cn.dev33.satoken.session.SaSession mockSession = mock(cn.dev33.satoken.session.SaSession.class);
            when(mockSession.get(AuthCacheKey.STP_MEMBER_INFO)).thenReturn(testMemberDto);
            mockedStpUtil.when(StpMemberUtil::getSession).thenReturn(mockSession);
            when(memberCacheService.getMember(1L)).thenReturn(testMember);

            // When
            UmsMember result = memberService.getCurrentMember();

            // Then
            assertNotNull(result);
            assertEquals(testMember.getId(), result.getId());
            verify(memberCacheService).getMember(1L);
            verify(memberMapper, never()).selectByPrimaryKey(any());
        }
    }

    @Test
    void getCurrentMember_FromDatabase_ShouldReturnMemberAndCache() {
        // Given
        try (MockedStatic<StpMemberUtil> mockedStpUtil = mockStatic(StpMemberUtil.class)) {
            cn.dev33.satoken.session.SaSession mockSession = mock(cn.dev33.satoken.session.SaSession.class);
            when(mockSession.get(AuthCacheKey.STP_MEMBER_INFO)).thenReturn(testMemberDto);
            mockedStpUtil.when(StpMemberUtil::getSession).thenReturn(mockSession);
            when(memberCacheService.getMember(1L)).thenReturn(null);
            when(memberMapper.selectByPrimaryKey(1L)).thenReturn(testMember);

            // When
            UmsMember result = memberService.getCurrentMember();

            // Then
            assertNotNull(result);
            assertEquals(testMember.getId(), result.getId());
            verify(memberCacheService).getMember(1L);
            verify(memberMapper).selectByPrimaryKey(1L);
            verify(memberCacheService).setMember(testMember);
        }
    }

    @Test
    void login_ValidCredentials_ShouldReturnTokenInfo() {
        // Given
        String username = "testuser";
        String password = "password123";
        String platform = "web";

        UmsMemberRoleRelation roleRelation = new UmsMemberRoleRelation();
        roleRelation.setRoleList(List.of("LOGIN_MEMBER"));

        UmsMemberPermissionRelation permissionRelation = new UmsMemberPermissionRelation();
        permissionRelation.setPermissionList(List.of("READ"));

        SaTokenInfo tokenInfo = new SaTokenInfo();
        tokenInfo.setTokenValue("test-token");

        try (MockedStatic<StpMemberUtil> mockedStpUtil = mockStatic(StpMemberUtil.class);
             MockedStatic<BCrypt> mockedBCrypt = mockStatic(BCrypt.class)) {

            when(memberMapper.selectByExample(any(UmsMemberExample.class))).thenReturn(List.of(testMember));
            mockedBCrypt.when(() -> BCrypt.checkpw(password, testMember.getPassword())).thenReturn(true);
            when(memberRoleRelationMapper.selectByMemberId(1L)).thenReturn(roleRelation);
            when(memberPermissionRelationMapper.selectByMemberId(1L)).thenReturn(permissionRelation);

            cn.dev33.satoken.session.SaSession mockSession = mock(cn.dev33.satoken.session.SaSession.class);
            mockedStpUtil.when(StpMemberUtil::getSession).thenReturn(mockSession);
            mockedStpUtil.when(StpMemberUtil::getTokenInfo).thenReturn(tokenInfo);
            mockedStpUtil.when(() -> StpMemberUtil.login(eq(1L), anyString())).thenAnswer(invocation -> null);

            // When
            SaTokenInfo result = memberService.login(username, password, platform);

            // Then
            assertNotNull(result);
            assertEquals("test-token", result.getTokenValue());
            verify(memberMapper).selectByExample(any(UmsMemberExample.class));
            verify(memberCacheService).setMember(testMember);
            verify(mockSession).set(eq(AuthCacheKey.STP_MEMBER_INFO), any(MemberDto.class));
        }
    }

    @Test
    void login_InvalidPassword_ShouldThrowException() {
        // Given
        String username = "testuser";
        String password = "wrongpassword";
        String platform = "web";

        try (MockedStatic<BCrypt> mockedBCrypt = mockStatic(BCrypt.class)) {
            when(memberMapper.selectByExample(any(UmsMemberExample.class))).thenReturn(List.of(testMember));
            mockedBCrypt.when(() -> BCrypt.checkpw(password, testMember.getPassword())).thenReturn(false);

            // When & Then
            ApiException exception = assertThrows(ApiException.class,
                    () -> memberService.login(username, password, platform));
            assertTrue(exception.getMessage().contains("密码不正确"));
            verify(memberMapper).selectByExample(any(UmsMemberExample.class));
        }
    }

    @Test
    void logout_LoggedInUser_ShouldLogoutSuccessfully() {
        // Given
        try (MockedStatic<StpMemberUtil> mockedStpUtil = mockStatic(StpMemberUtil.class)) {
            cn.dev33.satoken.session.SaSession mockSession = mock(cn.dev33.satoken.session.SaSession.class);
            when(mockSession.get(AuthCacheKey.STP_MEMBER_INFO)).thenReturn(testMemberDto);
            mockedStpUtil.when(StpMemberUtil::getSession).thenReturn(mockSession);
            mockedStpUtil.when(() -> StpMemberUtil.logout(1L, "web:1:uuid")).thenAnswer(invocation -> null);
            mockedStpUtil.when(() -> StpMemberUtil.isLogin(1L)).thenReturn(false);

            // When
            memberService.logout();

            // Then
            verify(memberCacheService).delMember(1L);
        }
    }

    @Test
    void logout_UserStillLoggedInOtherDevice_ShouldNotDeleteCache() {
        // Given
        try (MockedStatic<StpMemberUtil> mockedStpUtil = mockStatic(StpMemberUtil.class)) {
            cn.dev33.satoken.session.SaSession mockSession = mock(cn.dev33.satoken.session.SaSession.class);
            when(mockSession.get(AuthCacheKey.STP_MEMBER_INFO)).thenReturn(testMemberDto);
            mockedStpUtil.when(StpMemberUtil::getSession).thenReturn(mockSession);
            mockedStpUtil.when(() -> StpMemberUtil.logout(1L, "web:1:uuid")).thenAnswer(invocation -> null);
            mockedStpUtil.when(() -> StpMemberUtil.isLogin(1L)).thenReturn(true);

            // When
            memberService.logout();

            // Then
            verify(memberCacheService, never()).delMember(1L);
        }
    }
}
