package com.diluxue.diplus.boot.module.support.helpdoc.controller.admin;

import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import com.diluxue.diplus.base.common.controller.SupportBaseController;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.constant.SwaggerTagConst;
import com.diluxue.diplus.base.module.support.helpdoc.domain.dto.*;
import com.diluxue.diplus.base.module.support.helpdoc.domain.dto.query.*;
import com.diluxue.diplus.base.module.support.helpdoc.domain.vo.HelpDocDetailVO;
import com.diluxue.diplus.base.module.support.helpdoc.domain.vo.HelpDocVO;
import com.diluxue.diplus.base.module.support.helpdoc.service.HelpDocCatalogService;
import com.diluxue.diplus.base.module.support.helpdoc.service.HelpDocService;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 帮助文档
 *
 * @author lzl
 * @date 2026-08-19
 */
@Tag(name = SwaggerTagConst.Support.HELP_DOC)
@OperateLog
@RestController
@RequestMapping("/admin/support/helpDoc")
public class AdminHelpDocController extends SupportBaseController {

    @Resource
    private HelpDocService helpDocService;

    @Resource
    private HelpDocCatalogService helpDocCatalogService;

    // --------------------- 帮助文档 【目录管理】 -------------------------


    @Operation(summary = "帮助文档目录-添加")
    @PostMapping("/catalog")
    /**
     * Controller 端点 createCatalog 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param helpDocCatalogAddDTO 请求参数
     * @return 端点处理结果
     */
    @SaCheckPermission(value = "support:helpDoc:add", type = "admin")
    public ResponseDTO<String> createCatalog(@RequestBody @Valid HelpDocCatalogAddDTO helpDocCatalogAddDTO) {
        return ResponseDTO.ok(helpDocCatalogService.add(helpDocCatalogAddDTO));
    }

    @Operation(summary = "帮助文档目录-更新")
    @PutMapping("/catalog")
    /**
     * Controller 端点 updateCatalog 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param helpDocCatalogUpdateDTO 请求参数
     * @return 端点处理结果
     */
    @SaCheckPermission(value = "support:helpDoc:update", type = "admin")
    public ResponseDTO<String> updateCatalog(@RequestBody @Valid HelpDocCatalogUpdateDTO helpDocCatalogUpdateDTO) {
        return ResponseDTO.ok(helpDocCatalogService.update(helpDocCatalogUpdateDTO));
    }

    @Operation(summary = "帮助文档目录-删除")
    @DeleteMapping("/catalog/{id}")
    /**
     * Controller 端点 deleteCatalog 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param id 请求参数
     * @return 端点处理结果
     */
    @SaCheckPermission(value = "support:helpDoc:delete", type = "admin")
    public ResponseDTO<String> deleteCatalog(@PathVariable Long id) {
        return ResponseDTO.ok(helpDocCatalogService.delete(id));
    }

    // --------------------- 帮助文档 【管理:增、删、查、改】-------------------------

    @Operation(summary = "【管理】帮助文档-分页查询")
    @GetMapping("/page")
    @SaCheckPermission(value = "support:helpDoc:query", type = "admin")
    /**
     * Controller 端点 queryPage 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param queryDTO 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<PageResult<HelpDocVO>> queryPage(@ModelAttribute @Valid HelpDocQueryDTO queryDTO) {
        return ResponseDTO.ok(helpDocService.queryPage(queryDTO));
    }

    @Operation(summary = "【管理】帮助文档-获取详情")
    @GetMapping("/{id}")
    // 编辑表单需要详情回显，新增或编辑任一权限均可读取，写入仍由各自接口独立校验。
    @SaCheckPermission(value = {"support:helpDoc:add", "support:helpDoc:update"}, mode = SaMode.OR, type = "admin")
    /**
     * Controller 端点 queryDetail 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param id 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<HelpDocDetailVO> queryDetail(@PathVariable Long id) {
        return ResponseDTO.ok(helpDocService.getDetail(id));
    }

    @Operation(summary = "【管理】帮助文档-添加")
    @PostMapping
    @RepeatSubmit
    /**
     * Controller 端点 add 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param addDTO 请求参数
     * @return 端点处理结果
     */
    @SaCheckPermission(value = "support:helpDoc:add", type = "admin")
    public ResponseDTO<String> add(@RequestBody @Valid HelpDocAddDTO addDTO) {
        return ResponseDTO.ok(helpDocService.add(addDTO));
    }

    @Operation(summary = "【管理】帮助文档-更新")
    @PutMapping
    @RepeatSubmit
    /**
     * Controller 端点 update 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param updateDTO 请求参数
     * @return 端点处理结果
     */
    @SaCheckPermission(value = "support:helpDoc:update", type = "admin")
    public ResponseDTO<String> update(@RequestBody @Valid HelpDocUpdateDTO updateDTO) {
        return ResponseDTO.ok(helpDocService.update(updateDTO));
    }

    @Operation(summary = "【管理】帮助文档-删除")
    @DeleteMapping("/{id}")
    /**
     * Controller 端点 delete 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param id 请求参数
     * @return 端点处理结果
     */
    @SaCheckPermission(value = "support:helpDoc:delete", type = "admin")
    public ResponseDTO<String> delete(@PathVariable Long id) {
        return ResponseDTO.ok(helpDocService.delete(id));
    }

    @Operation(summary = "【管理】帮助文档-根据关联id查询")
    @GetMapping("/list/{relationId}")
    /**
     * Controller 端点 queryList 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param relationId 请求参数
     * @return 端点处理结果
     */
    @SaCheckPermission(value = "support:helpDoc:query", type = "admin")
    public ResponseDTO<List<HelpDocVO>> queryList(@PathVariable Long relationId) {
        return ResponseDTO.ok(helpDocService.queryHelpDocByRelationId(relationId));
    }

}
