package com.bootfather.module.attendance.web;

import com.bootfather.core.framework.api.ApiResponse;
import com.bootfather.core.framework.web.guard.OperationLog;
import com.bootfather.module.attendance.service.DingTalkAuthService;
import com.bootfather.module.attendance.service.DingTalkOAuth2Service;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 钉钉免登/扫码公开入口（/api/v1/public/** 在平台公开白名单内，无需先登录）。
 * code 只在后端使用；mock 模式 code="mock:<userid>" 或 mockUserid 联调。
 * 返回 {token, user}，前端以 Authorization: Bearer 携带（平台 token 机制）。
 */
@Tag(name = "Public - Attendance DingTalk Login", description = "钉钉免登/扫码登录")
@RestController
@RequestMapping("/api/v1/public/attendance/dingtalk")
@ConditionalOnProperty(prefix = "bootfather.plugins.attendance", name = "enabled",
        havingValue = "true", matchIfMissing = true)
public class DingTalkPublicController {

    private final DingTalkAuthService authService;
    private final DingTalkOAuth2Service oauth2Service;

    public DingTalkPublicController(DingTalkAuthService authService, DingTalkOAuth2Service oauth2Service) {
        this.authService = authService;
        this.oauth2Service = oauth2Service;
    }

    @Operation(summary = "钉钉免登登录（小程序/H5）")
    @OperationLog(module = "ATTENDANCE_DINGTALK", action = "DINGTALK_LOGIN", description = "钉钉免登登录")
    @PostMapping("/login")
    public ApiResponse<Map<String, Object>> login(@RequestBody Map<String, String> body) {
        return ApiResponse.ok(authService.loginByCode(
                body == null ? null : body.get("code"),
                body == null ? null : body.get("mockUserid")));
    }

    @Operation(summary = "扫码授权地址")
    @GetMapping("/oauth2/authorize-url")
    public ApiResponse<Map<String, String>> authorizeUrl() {
        return ApiResponse.ok(oauth2Service.authorizeUrl());
    }

    @Operation(summary = "扫码回调（302 到前端登录页，token 不进 URL）")
    @GetMapping("/oauth2/callback")
    public void callback(@RequestParam(value = "code", required = false) String code,
                         @RequestParam(value = "state", required = false) String state,
                         HttpServletResponse response) throws IOException {
        response.sendRedirect(oauth2Service.handleCallback(code, state));
    }

    @Operation(summary = "一次性登录码换 token")
    @PostMapping("/oauth2/token")
    public ApiResponse<Map<String, Object>> token(@RequestBody Map<String, String> body) {
        return ApiResponse.ok(oauth2Service.exchangeLoginCode(body == null ? null : body.get("code")));
    }
}
