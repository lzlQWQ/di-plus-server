package com.diluxue.diplus.boot.module.business.material.category.controller.admin;

import com.diluxue.diplus.boot.module.business.material.category.service.MaterialCategoryImporter;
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
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.material.category.domain.dto.MaterialCategoryAddDTO;
import com.diluxue.diplus.boot.module.business.material.category.domain.dto.MaterialCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.material.category.domain.dto.query.MaterialCategoryQueryDTO;
import com.diluxue.diplus.boot.module.business.material.category.domain.vo.MaterialCategoryVO;
import com.diluxue.diplus.boot.module.business.material.category.service.MaterialCategoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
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

/**
 * 物料分类管理接口。
 *
 * @author Codex
 * @since 2026/12/23
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "物料管理·物料分类")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/material/category")
public class MaterialCategoryController {

    private final MaterialCategoryService service;
    private final MaterialCategoryImporter importer;

    /** 同级移动沿用分类修改权限，单独核验排序动作。 */
    @PutMapping("/position")
    @RepeatSubmit
    @SaCheckPermission(value = {"material:category:query", "material:category:update", "material:category:reorder"}, type = "admin")
    @Operation(summary = "同级移动物料分类")
    public ResponseDTO<Void> updatePosition(@Valid @RequestBody MaterialCategoryUpdateDTO.Position input) {
        // 排序和审计在业务事务完成。
        service.updatePosition(input);
        return ResponseDTO.ok();
    }

    /**
     * 分页查询物料分类。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param query 分页与筛选条件
     * @return 仅返回授权范围内的记录及其总数
     */
    @GetMapping("/page")
    @SaCheckPermission(value = "material:category:query", type = "admin")
    @Operation(summary = "分页查询物料分类")
    public ResponseDTO<PageResult<MaterialCategoryVO>> queryPage(@Valid @ModelAttribute MaterialCategoryQueryDTO query) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.queryPage(query));
    }

    /**
     * 查询物料分类列表。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param query 筛选条件
     * @return 范围内的有序档案
     */
    @GetMapping("/list")
    @SaCheckPermission(value = "material:category:query", type = "admin")
    @Operation(summary = "查询物料分类列表")
    public ResponseDTO<List<MaterialCategoryVO>> queryList(@ModelAttribute MaterialCategoryQueryDTO query) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.queryList(query));
    }

    /**
     * 查询物料分类详情。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param id 待查询主键
     * @return 范围内的档案
     */
    @GetMapping("/{id}")
    @SaCheckPermission(value = "material:category:query", type = "admin")
    @Operation(summary = "查询物料分类详情")
    public ResponseDTO<MaterialCategoryVO> queryDetail(@PathVariable Long id) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /**
     * 新增物料分类。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 新增资料
     * @return 新增或恢复的档案主键
     */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = "material:category:add", type = "admin")
    @Operation(summary = "新增物料分类")
    public ResponseDTO<String> create(@Valid @RequestBody MaterialCategoryAddDTO input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.create(input));
    }

    /**
     * 编辑物料分类。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 原版本及本次提交字段
     * @return 成功响应
     */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = "material:category:update", type = "admin")
    @Operation(summary = "编辑物料分类")
    public ResponseDTO<Void> update(@Valid @RequestBody MaterialCategoryUpdateDTO input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        service.update(input);
        // 事务成功后统一返回空成功结果。
        return ResponseDTO.ok();
    }

    /**
     * 删除物料分类。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 档案标识及原版本
     * @return 成功响应
     */
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = "material:category:delete", type = "admin")
    @Operation(summary = "删除物料分类")
    public ResponseDTO<Void> delete(@Valid @RequestBody MaterialCategoryUpdateDTO input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        service.delete(input);
        // 事务成功后统一返回空成功结果。
        return ResponseDTO.ok();
    }

    /**
     * 物料分类启停。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 档案标识、版本及目标停用状态
     * @return 成功响应
     */
    @PutMapping("/disabled")
    @RepeatSubmit
    @SaCheckPermission(value = "material:category:disabled", type = "admin")
    @Operation(summary = "物料分类启停")
    public ResponseDTO<Void> updateStatus(@Valid @RequestBody MaterialCategoryUpdateDTO.Status input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        service.updateStatus(input);
        // 事务成功后统一返回空成功结果。
        return ResponseDTO.ok();
    }

    /** 执行流程：验证导入权限并输出公共模板。 */
    @Operation(summary = "下载物料分类导入模板")
    @GetMapping("/import-template")
    @SaCheckPermission(value = "material:category:import", type = "admin")
    public void downloadTemplate(HttpServletResponse response) throws IOException {
        importer.downloadTemplate(response);
    }

    /** 执行流程：解析文件，整批校验并保存。 */
    @Operation(summary = "导入物料分类基础资料")
    @PostMapping("/imports/excel")
    @SaCheckPermission(value = "material:category:import", type = "admin")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ExcelImportResultVO<ArchiveImportDTO>> importExcel(@RequestParam("file") MultipartFile file) {
        return ResponseDTO.ok(importer.importExcel(file));
    }

    /** 执行流程：按原行号重新校验并保存全部修正行。 */
    @Operation(summary = "提交修正后的物料分类基础资料")
    @PostMapping("/imports")
    @SaCheckPermission(value = "material:category:import", type = "admin")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ExcelImportResultVO<ArchiveImportDTO>> importRows(@RequestBody ExcelImportRequestDTO<ArchiveImportDTO> request) {
        return ResponseDTO.ok(importer.importRows(request));
    }
}
