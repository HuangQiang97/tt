package tiktoc.portal.controller;

import cn.dev33.satoken.stp.SaTokenInfo;
import com.alibaba.csp.sentinel.annotation.SentinelResource;
import lombok.extern.slf4j.Slf4j;
import org.apache.logging.log4j.util.Strings;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import tiktoc.common.constant.PlatformType;
import tiktoc.common.constant.ResultCode;
import tiktoc.common.dto.common.CommonResult;
import tiktoc.mbg.model.UmsMember;
import tiktoc.portal.service.MemberService;

import java.util.HashMap;
import java.util.Map;

/**
 * 会员登录注册管理Controller
 *
 * @author huangqiang
 */
@RestController
@RequestMapping("/sso")
@Slf4j
public class MemberController {
    private final MemberService memberService;
    @Value("${sa-token.token-prefix}")
    private String tokenHead;

    @Autowired
    public MemberController(MemberService memberService) {
        this.memberService = memberService;
    }

    @PostMapping(value = "/register")
    @SentinelResource(value = "registerApi", blockHandler = "handleFollowBlock")
    public CommonResult<Void> register(@RequestParam String username,
                                       @RequestParam String password,
                                       @RequestParam String telephone,
                                       @RequestParam String authCode) {
        // 参数非空校验
        if (Strings.isBlank(username)) {
            return CommonResult.validateFailed(ResultCode.EMPTY_USERNAME);
        }
        if (Strings.isBlank(password)) {
            return CommonResult.validateFailed(ResultCode.EMPTY_PASSWORD);
        }
        if (Strings.isBlank(telephone)) {
            return CommonResult.validateFailed(ResultCode.EMPTY_PHONE);
        }
        if (Strings.isBlank(authCode)) {
            return CommonResult.validateFailed(ResultCode.EMPTY_AUTH_CODE);
        }
        boolean checkResult = checkPhoneFormat(telephone);
        if (!checkResult) {
            return CommonResult.validateFailed(ResultCode.INVALID_PHONE);
        }
        memberService.register(username, password, telephone, authCode);
        return CommonResult.success(null);
    }


    @PostMapping(value = "/login")
    public CommonResult<Map<String, String>> login(@RequestParam String username,
                                                   @RequestParam String password,
                                                   @RequestParam String platform) {
        // 校验平台类型合法性
        if (!PlatformType.isValid(platform)) {
            log.error("非法的平台类型: {}", platform);
            return CommonResult.validateFailed(ResultCode.INVALID_PLATFORM);
        }

        if (Strings.isBlank(username)) {
            log.warn("用户名或密码为空");
            return CommonResult.validateFailed(ResultCode.EMPTY_USERNAME);
        }
        if (Strings.isBlank(password)) {
            log.warn("用户名或密码为空");
            return CommonResult.validateFailed(ResultCode.EMPTY_PASSWORD);
        }
        SaTokenInfo saTokenInfo = memberService.login(username, password, platform);
        if (saTokenInfo == null) {
            log.info("用户名或密码错误: {}", username);
            return CommonResult.unauthorized();
        }
        Map<String, String> tokenMap = new HashMap<>();
        tokenMap.put("token", saTokenInfo.getTokenValue());
        tokenMap.put("tokenHead", tokenHead + " ");
        return CommonResult.success(tokenMap);
    }

    @GetMapping(value = "/hi")
    public CommonResult<String> hi() {
        return CommonResult.success("hi");
    }

    @GetMapping(value = "/info")
    public CommonResult<UmsMember> info() {
        UmsMember member = memberService.getCurrentMember();
        member.setPassword(null);
        return CommonResult.success(member);
    }


    @PostMapping(value = "/logout")
    public CommonResult<Void> logout() {
        memberService.logout();
        return CommonResult.success(null);
    }

    @GetMapping(value = "/authCode")
    @SentinelResource(value = "authCodeApi", blockHandler = "handleFollowBlock")
    public CommonResult<String> getAuthCode(@RequestParam String telephone) {
        if (Strings.isBlank(telephone)) {
            log.error("手机号不能为空");
            return CommonResult.validateFailed(ResultCode.EMPTY_PHONE);
        }
        boolean checkResult = checkPhoneFormat(telephone);
        if (!checkResult) {
            return CommonResult.validateFailed(ResultCode.INVALID_PHONE);
        }
        String authCode = memberService.generateAuthCode(telephone);
        return CommonResult.success(authCode);
    }

    private boolean checkPhoneFormat(String telephone) {
        if (!telephone.matches("^1[3-9]\\d{9}$")) {
            log.error("手机号格式不正确: {}", telephone);
            return false;
        }
        return true;
    }

}
