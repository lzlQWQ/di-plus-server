package com.diluxue.diplus.boot.module.support.codegenerator.controller.admin;

import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import com.diluxue.diplus.base.common.controller.SupportBaseController;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.ResponseUtil;
import com.diluxue.diplus.base.constant.SwaggerTagConst;
import com.diluxue.diplus.base.module.support.codegenerator.domain.dto.CodeGeneratorConfigDTO;
import com.diluxue.diplus.base.module.support.codegenerator.domain.dto.CodeGeneratorPreviewDTO;
import com.diluxue.diplus.base.module.support.codegenerator.domain.dto.query.TableQueryDTO;
import com.diluxue.diplus.base.module.support.codegenerator.domain.vo.TableColumnVO;
import com.diluxue.diplus.base.module.support.codegenerator.domain.vo.TableConfigVO;
import com.diluxue.diplus.base.module.support.codegenerator.domain.vo.TableVO;
import com.diluxue.diplus.base.module.support.codegenerator.service.CodeGeneratorService;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.util.List;

/**
 * 代码生成
 *
 * @author lzl
 * @date 2026-08-19
 */
@Tag(name = SwaggerTagConst.Support.CODE_GENERATOR)
@Controller
@RequestMapping("/admin/support/codeGenerator")
public class CodeGeneratorController extends SupportBaseController {

    @Resource
    private CodeGeneratorService codeGeneratorService;

    @Resource
    private ResponseUtil responseUtil;

    // ------------------- 查询 -------------------

    @Operation(summary = "获取表的列")
    @GetMapping("/table/{table}/columns")
    @ResponseBody
    /**
     * Controller 端点 queryColumns 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param table 请求参数
     * @return 端点处理结果
     */
    @SaCheckPermission(value = "support:codeGenerator:manage", type = "admin")
    public ResponseDTO<List<TableColumnVO>> queryColumns(@PathVariable String table) {
        return ResponseDTO.ok(codeGeneratorService.getTableColumns(table));
    }

    @Operation(summary = "查询数据库的表")
    @GetMapping("/table/page")
    @ResponseBody
    /**
     * Controller 端点 queryPage 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param tableQueryDTO 请求参数
     * @return 端点处理结果
     */
    @SaCheckPermission(value = "support:codeGenerator:manage", type = "admin")
    public ResponseDTO<PageResult<TableVO>> queryPage(@ModelAttribute @Valid TableQueryDTO tableQueryDTO) {
        return ResponseDTO.ok(codeGeneratorService.queryTableList(tableQueryDTO));
    }

    // ------------------- 配置 -------------------

    @Operation(summary = "获取表的配置信息")
    @GetMapping("/table/{table}/config")
    @ResponseBody
    /**
     * Controller 端点 queryConfig 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param table 请求参数
     * @return 端点处理结果
     */
    @SaCheckPermission(value = "support:codeGenerator:manage", type = "admin")
    public ResponseDTO<TableConfigVO> queryConfig(@PathVariable String table) {
        return ResponseDTO.ok(codeGeneratorService.getTableConfig(table));
    }

    @RepeatSubmit
    @Operation(summary = "更新配置信息")
    @PutMapping("/table/config")
    @ResponseBody
    /**
     * Controller 端点 updateConfig 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param form 请求参数
     * @return 端点处理结果
     */
    @SaCheckPermission(value = "support:codeGenerator:manage", type = "admin")
    public ResponseDTO<String> updateConfig(@RequestBody @Valid CodeGeneratorConfigDTO form) {
        return codeGeneratorService.updateConfig(form);
    }

    // ------------------- 生成 -------------------

    @Operation(summary = "代码预览")
    @PostMapping("/code/preview")
    @ResponseBody
    /**
     * Controller 端点 preview 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param form 请求参数
     * @return 端点处理结果
     */
    @SaCheckPermission(value = "support:codeGenerator:manage", type = "admin")
    public ResponseDTO<String> preview(@RequestBody @Valid CodeGeneratorPreviewDTO form) {
        return codeGeneratorService.preview(form);
    }

    @Operation(summary = "代码下载")
    @GetMapping(value = "/code/archive/{tableName}", produces = "application/octet-stream")
    /**
     * Controller 端点 download 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param tableName 请求参数
     * @param response 请求参数
     * @throws IOException 响应处理失败时抛出
     */
    @SaCheckPermission(value = "support:codeGenerator:manage", type = "admin")
    public void download(@PathVariable String tableName, HttpServletResponse response) throws IOException {

        ResponseDTO<byte[]> download = codeGeneratorService.download(tableName);

        if (download.getOk()) {
            ResponseUtil.setDownloadFileHeader(response, tableName + "_code.zip", (long) download.getData().length);
            response.getOutputStream().write(download.getData());
        } else {
            responseUtil.write(response, download);
        }
    }

}
