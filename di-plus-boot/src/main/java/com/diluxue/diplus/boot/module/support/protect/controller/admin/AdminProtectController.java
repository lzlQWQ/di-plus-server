package com.diluxue.diplus.boot.module.support.protect.controller.admin;

import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import com.diluxue.diplus.base.common.controller.SupportBaseController;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.ValidateList;
import com.diluxue.diplus.base.constant.SwaggerTagConst;
import com.diluxue.diplus.base.module.support.config.ConfigKeyEnum;
import com.diluxue.diplus.base.module.support.config.ConfigService;
import com.diluxue.diplus.base.module.support.securityprotect.domain.dto.Level3ProtectConfigDTO;
import com.diluxue.diplus.base.module.support.securityprotect.domain.dto.query.LoginFailQueryDTO;
import com.diluxue.diplus.base.module.support.securityprotect.domain.LoginFailVO;
import com.diluxue.diplus.base.module.support.securityprotect.service.Level3ProtectConfigService;
import com.diluxue.diplus.base.module.support.securityprotect.service.SecurityLoginService;
import org.springframework.web.bind.annotation.*;

/**
 * 网络安全
 *
 * @author lzl
 * @date 2026-08-19
 */

@OperateLog
@RestController
@Tag(name = SwaggerTagConst.Support.PROTECT)
@RequestMapping("/admin/support/protect")
public class AdminProtectController extends SupportBaseController {

    @Resource
    private SecurityLoginService securityLoginService;

    @Resource
    private Level3ProtectConfigService level3ProtectConfigService;

    @Resource
    private ConfigService configService;


    @Operation(summary = "分页查询")
    @GetMapping("/loginFail/page")
    /**
     * Controller 端点 queryPage 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param queryDTO 请求参数
     * @return 端点处理结果
     */
    @SaCheckPermission(value = "support:protect:query", type = "admin")
    public ResponseDTO<PageResult<LoginFailVO>> queryPage(@ModelAttribute @Valid LoginFailQueryDTO queryDTO) {
        return ResponseDTO.ok(securityLoginService.queryPage(queryDTO));
    }


    @Operation(summary = "批量删除")
    @DeleteMapping("/loginFail")
    /**
     * Controller 端点 batchDelete 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param idList 请求参数
     * @return 端点处理结果
     */
    @SaCheckPermission(value = "support:protect:delete", type = "admin")
    public ResponseDTO<String> batchDelete(@RequestBody ValidateList<Long> idList) {
        return securityLoginService.batchDelete(idList);
    }

    @Operation(summary = "更新三级等保配置")
    @PutMapping("/level3protect/config")
    /**
     * Controller 端点 update 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param configDTO 请求参数
     * @return 端点处理结果
     */
    @SaCheckPermission(value = "support:protect:update", type = "admin")
    public ResponseDTO<String> update(@RequestBody @Valid Level3ProtectConfigDTO configDTO) {
        return ResponseDTO.ok(level3ProtectConfigService.updateLevel3Config(configDTO));
    }

    @Operation(summary = "查询 三级等保配置")
    @GetMapping("/level3protect/config")
    /**
     * Controller 端点 queryConfig 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @return 端点处理结果
     */
    @SaCheckPermission(value = "support:protect:query", type = "admin")
    public ResponseDTO<String> queryConfig() {
        return ResponseDTO.ok(configService.getConfigValue(ConfigKeyEnum.LEVEL3_PROTECT_CONFIG));
    }
}
