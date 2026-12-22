package com.diluxue.diplus.boot.module.system.login.controller.admin;

import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import cn.hutool.extra.servlet.JakartaServletUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import com.diluxue.diplus.boot.constant.AdminSwaggerTagConst;
import com.diluxue.diplus.boot.module.system.login.domain.dto.LoginDTO;
import com.diluxue.diplus.boot.module.system.login.domain.LoginResultVO;
import com.diluxue.diplus.boot.module.system.login.service.LoginService;
import com.diluxue.diplus.boot.util.AdminRequestUtil;
import com.diluxue.diplus.base.common.annoation.NoNeedLogin;
import com.diluxue.diplus.base.common.constant.RequestHeaderConst;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.captcha.domain.CaptchaVO;
import com.diluxue.diplus.base.module.support.securityprotect.service.Level3ProtectConfigService;
import org.springframework.web.bind.annotation.*;

/**
 * 员工登录
 *
 * @author lzl
 * @date 2026-08-19
 */
@RestController
@Tag(name = AdminSwaggerTagConst.System.SYSTEM_LOGIN)
@RequestMapping("/admin/login")
public class LoginController {

    @Resource
    private LoginService loginService;

    @Resource
    private Level3ProtectConfigService level3ProtectConfigService;

    @NoNeedLogin
    @PostMapping
    @Operation(summary = "登录")
    /**
     * Controller 端点 login 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param loginDTO 请求参数
     * @param request 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<LoginResultVO> login(@Valid @RequestBody LoginDTO loginDTO, HttpServletRequest request) {
        // 使用 JakartaServletUtil.getClientIP 完成当前端点所需的参数解析、数据转换或响应写入
        String ip = JakartaServletUtil.getClientIP(request);
        // 使用 JakartaServletUtil.getHeaderIgnoreCase 完成当前端点所需的参数解析、数据转换或响应写入
        String userAgent = JakartaServletUtil.getHeaderIgnoreCase(request, RequestHeaderConst.USER_AGENT);
        // 调用 loginService.login 处理 当前端点对应的资源
        return loginService.login(loginDTO, ip, userAgent);
    }

    @GetMapping
    @Operation(summary = "获取登录结果信息 ")
    /**
     * Controller 端点 queryInfo 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @return 端点处理结果
     */
    public ResponseDTO<LoginResultVO> queryInfo() {
        // 读取当前会话令牌供登录结果补齐有效期与特殊登录标记
        String tokenValue = StpAdminUtil.getLogic().getTokenValue();
        // 复用当前请求上下文已加载的有效权限组装菜单与字段授权（无字段授权返回空列表）
        LoginResultVO loginResult = loginService.getLoginResult(AdminRequestUtil.getRequestUser(), tokenValue);
        loginResult.setToken(tokenValue);
        // 封装为统一成功响应返回
        return ResponseDTO.ok(loginResult);
    }

    /**
     * 获取当前会话的权限版本，禁止浏览器与代理复用历史值。
     *
     * 执行流程：步骤一 -> 禁止缓存版本响应 -> 步骤二 -> 返回认证时固定的当前账号版本。
     *
     * @param response 当前响应
     * @return 当前账号权限版本
     */
    @GetMapping("/permission-version")
    @Operation(summary = "获取当前登录账号权限版本")
    public ResponseDTO<String> queryPermissionVersion(HttpServletResponse response) {
        // 轮询必须命中服务端，防止缓存遮蔽撤权
        response.setHeader("Cache-Control", "no-store");
        // 仅返回认证拦截器为本请求绑定的权限版本
        return ResponseDTO.ok(loginService.currentPermissionVersion());
    }

    @Operation(summary = "退出登录 ")
    @DeleteMapping
    /**
     * Controller 端点 logout 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @return 端点处理结果
     */
    public ResponseDTO<String> logout() {
        // 调用 loginService.logout 处理 当前端点对应的资源；使用 RequestUtil.getRequestUser 完成当前端点所需的参数解析、数据转换或响应写入
        return loginService.logout(RequestUtil.getRequestUser());
    }

    @Operation(summary = "获取验证码 ")
    @GetMapping("/captcha")
    @NoNeedLogin
    /**
     * Controller 端点 queryCaptcha 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @return 端点处理结果
     */
    public ResponseDTO<CaptchaVO> queryCaptcha() {
        // 调用 loginService.getCaptcha 查询 当前端点对应的资源
        return loginService.getCaptcha();
    }

    @NoNeedLogin
    @PostMapping("/email-code/{username}")
    @Operation(summary = "获取邮箱登录验证码")
    /**
     * Controller 端点 send 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param username 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<String> send(@PathVariable String username) {
        // 调用 loginService.sendEmailCode 创建或提交 当前端点对应的资源
        return loginService.sendEmailCode(username);
    }


    @NoNeedLogin
    @GetMapping("/two-factor")
    @Operation(summary = "获取双因子登录标识")
    /**
     * Controller 端点 queryTwoFactor 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @return 端点处理结果
     */
    public ResponseDTO<Boolean> queryTwoFactor() {
        // 双因子登录
        // 调用 level3ProtectConfigService.isTwoFactorLoginEnabled 处理 当前端点对应的资源
        boolean twoFactorLoginEnabled = level3ProtectConfigService.isTwoFactorLoginEnabled();
        // 将当前处理数据封装为统一响应
        return ResponseDTO.ok(twoFactorLoginEnabled);
    }
}
