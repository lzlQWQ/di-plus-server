package com.diluxue.diplus.boot.module.support.apiencrypt.controller.admin;

import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import com.diluxue.diplus.base.common.controller.SupportBaseController;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.ValidateList;
import com.diluxue.diplus.base.constant.SwaggerTagConst;
import com.diluxue.diplus.base.module.support.apiencrypt.annotation.ApiDecrypt;
import com.diluxue.diplus.base.module.support.apiencrypt.annotation.ApiEncrypt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 *
 * api 加密
 *
 * @author lzl
 * @date 2026-08-19
 */

@OperateLog
@RestController
@Tag(name = SwaggerTagConst.Support.PROTECT)
@RequestMapping("/admin/support/apiEncrypt")
public class AdminApiEncryptController extends SupportBaseController {


    @ApiDecrypt
    @PostMapping("/request")
    @Operation(summary = "测试 请求加密")
    /**
     * Controller 端点 testRequestEncrypt 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param form 请求参数
     * @return 端点处理结果
     */
    @SaCheckPermission(value = "support:apiEncrypt:manage", type = "admin")
    public ResponseDTO<JweDTO> testRequestEncrypt(@RequestBody @Valid JweDTO form) {
        // 将当前处理数据封装为统一响应
        return ResponseDTO.ok(form);
    }

    @ApiEncrypt
    @PostMapping("/response")
    @Operation(summary = "测试 返回加密")
    /**
     * Controller 端点 testResponseEncrypt 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param form 请求参数
     * @return 端点处理结果
     */
    @SaCheckPermission(value = "support:apiEncrypt:manage", type = "admin")
    public ResponseDTO<JweDTO> testResponseEncrypt(@RequestBody @Valid JweDTO form) {
        // 将当前处理数据封装为统一响应
        return ResponseDTO.ok(form);
    }

    @ApiDecrypt
    @ApiEncrypt
    @PostMapping("/content")
    @Operation(summary = "测试 请求参数加密和解密、返回数据加密和解密")
    /**
     * Controller 端点 testDecryptAndEncrypt 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param form 请求参数
     * @return 端点处理结果
     */
    @SaCheckPermission(value = "support:apiEncrypt:manage", type = "admin")
    public ResponseDTO<JweDTO> testDecryptAndEncrypt(@RequestBody @Valid JweDTO form) {
        // 将当前处理数据封装为统一响应
        return ResponseDTO.ok(form);
    }

    @ApiDecrypt
    @ApiEncrypt
    @PostMapping("/array")
    @Operation(summary = "测试 数组加密和解密")
    /**
     * Controller 端点 testArray 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param list 请求参数
     * @return 端点处理结果
     */
    @SaCheckPermission(value = "support:apiEncrypt:manage", type = "admin")
    public ResponseDTO<List<JweDTO>> testArray(@RequestBody @Valid ValidateList<JweDTO> list) {
        // 将当前处理数据封装为统一响应
        return ResponseDTO.ok(list);
    }


    @Data
    public static class JweDTO {

        @NotBlank(message = "姓名 不能为空")
        String name;

        @NotNull
        @Min(value = 1)
        Integer age;

    }

}
