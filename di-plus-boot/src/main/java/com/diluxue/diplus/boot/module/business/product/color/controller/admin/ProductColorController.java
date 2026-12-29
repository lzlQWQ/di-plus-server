package com.diluxue.diplus.boot.module.business.product.color.controller.admin;

import com.diluxue.diplus.boot.module.business.product.common.domain.dto.ProductDispatchDTO;
import com.diluxue.diplus.boot.module.business.product.color.service.ProductColorImporter;
import com.diluxue.diplus.boot.module.business.archive.domain.dto.ArchiveImportDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.vo.ExcelImportResultVO;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.product.color.domain.dto.ProductColorAddDTO;
import com.diluxue.diplus.boot.module.business.product.color.domain.dto.ProductColorUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.color.domain.dto.query.ProductColorQueryDTO;
import com.diluxue.diplus.boot.module.business.product.color.domain.vo.ProductColorVO;
import com.diluxue.diplus.boot.module.business.product.color.service.ProductColorService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 颜色档案管理接口。
 *
 * @author Codex
 * @since 2026/12/22
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "款号管理·颜色档案")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/product/color")
public class ProductColorController {

    private final ProductColorService service;
    private final ProductColorImporter importer;

    /**
     * 分页查询颜色档案。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param query 分页与筛选条件
     * @return 仅返回授权范围内的记录及其总数
     */
    @GetMapping("/page")
    @SaCheckPermission(value = "product:color:query", type = "admin")
    @Operation(summary = "分页查询颜色档案")
    public ResponseDTO<PageResult<ProductColorVO>> queryPage(@Valid @ModelAttribute ProductColorQueryDTO query) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.queryPage(query));
    }

    /**
     * 查询颜色档案列表。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param query 筛选条件
     * @return 范围内的有序档案
     */
    @GetMapping("/list")
    @SaCheckPermission(value = "product:color:query", type = "admin")
    @Operation(summary = "查询颜色档案列表")
    public ResponseDTO<List<ProductColorVO>> queryList(@ModelAttribute ProductColorQueryDTO query) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.queryList(query));
    }

    /**
     * 查询颜色档案详情。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param id 待查询主键
     * @return 范围内的档案
     */
    @GetMapping("/{id}")
    @SaCheckPermission(value = "product:color:query", type = "admin")
    @Operation(summary = "查询颜色档案详情")
    public ResponseDTO<ProductColorVO> queryDetail(@PathVariable Long id) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /**
     * 新增颜色档案。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 新增资料
     * @return 新增或恢复的档案主键
     */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = "product:color:add", type = "admin")
    @Operation(summary = "新增颜色档案")
    public ResponseDTO<String> create(@Valid @RequestBody ProductColorAddDTO input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.create(input));
    }

    /**
     * 编辑颜色档案。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 原版本及本次提交字段
     * @return 成功响应
     */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = "product:color:update", type = "admin")
    @Operation(summary = "编辑颜色档案")
    public ResponseDTO<Void> update(@Valid @RequestBody ProductColorUpdateDTO input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        service.update(input);
        // 事务成功后统一返回空成功结果。
        return ResponseDTO.ok();
    }

    /**
     * 删除颜色档案。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 档案标识及原版本
     * @return 成功响应
     */
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = "product:color:delete", type = "admin")
    @Operation(summary = "删除颜色档案")
    public ResponseDTO<Void> delete(@Valid @RequestBody ProductColorUpdateDTO input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        service.delete(input);
        // 事务成功后统一返回空成功结果。
        return ResponseDTO.ok();
    }

    /**
     * 查询颜色档案可选项。
     *
     * 执行流程：步骤一 -> 校验操作权限 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @return 按字段权限拼接的可选项
     */
    @GetMapping("/options")
    @SaCheckPermission(value = "product:color:query", type = "admin")
    @Operation(summary = "查询颜色档案可选项")
    public ResponseDTO<List<SelectOptionVO>> queryOptions() {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.queryOptions());
    }

    /**
     * 颜色档案调整审核状态。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 档案标识、版本及目标颜色审核状态
     * @return 成功响应
     */
    @PutMapping("/approval")
    @RepeatSubmit
    @SaCheckPermission(value = "product:color:approve", type = "admin")
    @Operation(summary = "颜色档案调整审核状态")
    public ResponseDTO<Void> updateApproval(@Valid @RequestBody ProductColorUpdateDTO.Approval input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        service.updateApproval(input);
        // 事务成功后统一返回空成功结果。
        return ResponseDTO.ok();
    }

    /**
     * 颜色档案启停。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 档案标识、版本及目标停用状态
     * @return 成功响应
     */
    @PutMapping("/disabled")
    @RepeatSubmit
    @SaCheckPermission(value = "product:color:disabled", type = "admin")
    @Operation(summary = "颜色档案启停")
    public ResponseDTO<Void> updateStatus(@Valid @RequestBody ProductColorUpdateDTO.Status input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        service.updateStatus(input);
        // 事务成功后统一返回空成功结果。
        return ResponseDTO.ok();
    }

    /** 执行流程：验证导入权限并输出公共模板。 */
    @Operation(summary = "下载颜色导入模板")
    @GetMapping("/import-template")
    @SaCheckPermission(value = "product:color:import", type = "admin")
    public void downloadTemplate(HttpServletResponse response) throws IOException {
        importer.downloadTemplate(response);
    }

    /** 执行流程：解析文件，整批校验并保存。 */
    @Operation(summary = "导入颜色基础资料")
    @PostMapping("/imports/excel")
    @SaCheckPermission(value = "product:color:import", type = "admin")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ExcelImportResultVO<ArchiveImportDTO>> importExcel(@RequestParam("file") MultipartFile file) {
        return ResponseDTO.ok(importer.importExcel(file));
    }

    /** 执行流程：按原行号重新校验并保存全部修正行。 */
    @Operation(summary = "提交修正后的颜色基础资料")
    @PostMapping("/imports")
    @SaCheckPermission(value = "product:color:import", type = "admin")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ExcelImportResultVO<ArchiveImportDTO>> importRows(@RequestBody ExcelImportRequestDTO<ArchiveImportDTO> request) {
        return ResponseDTO.ok(importer.importRows(request));
    }

    /** 执行流程：校验独立授权 -> 服务核验当前记录 -> 只返回模拟同步条数。 */
    @PostMapping("/sync-preview")
    @Operation(summary = "模拟同步")
    @SaCheckPermission(value = {"product:color:query", "product:color:sync"}, type = "admin")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<Integer> previewSync(@Valid @RequestBody ProductDispatchDTO input) {
        // 只生成本次模拟的记录数量。
        return ResponseDTO.ok(service.previewTransfer(input,false));
    }

    /** 执行流程：校验独立授权 -> 服务核验当前记录 -> 只返回模拟发送条数。 */
    @PostMapping("/dispatch-preview")
    @Operation(summary = "模拟发送")
    @SaCheckPermission(value = {"product:color:query", "product:color:send"}, type = "admin")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<Integer> previewDispatch(@Valid @RequestBody ProductDispatchDTO input) {
        // 只生成本次模拟的记录数量。
        return ResponseDTO.ok(service.previewTransfer(input,true));
    }
}
