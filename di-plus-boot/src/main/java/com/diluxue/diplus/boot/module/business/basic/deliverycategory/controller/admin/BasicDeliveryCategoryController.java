package com.diluxue.diplus.boot.module.business.basic.deliverycategory.controller.admin;

import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.bind.annotation.RequestParam;
import com.diluxue.diplus.base.module.support.excelimport.domain.vo.ExcelImportResultVO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.boot.module.business.basic.deliverycategory.domain.dto.BasicDeliveryCategoryImportDTO;
import com.diluxue.diplus.boot.module.business.basic.deliverycategory.service.BasicDeliveryCategoryImporter;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import com.diluxue.diplus.boot.module.business.basic.deliverycategory.domain.vo.BasicDeliveryCategoryExcelVO;
import java.util.List;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.basic.deliverycategory.domain.dto.BasicDeliveryCategoryAddDTO;
import com.diluxue.diplus.boot.module.business.basic.deliverycategory.domain.dto.BasicDeliveryCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.deliverycategory.domain.dto.query.BasicDeliveryCategoryQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.deliverycategory.domain.vo.BasicDeliveryCategoryVO;
import com.diluxue.diplus.boot.module.business.basic.deliverycategory.service.BasicDeliveryCategoryService;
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

/**
 * 送货公司分类管理接口。
 *
 * @author Codex
 * @since 2026/12/24
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "基础档案·送货公司分类")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/basic/delivery-category")
public class BasicDeliveryCategoryController {

    private final BasicDeliveryCategoryService service;

    /**
     * 分页查询送货公司分类。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param query 分页与筛选条件
     * @return 仅返回授权范围内的记录及其总数
     */
    @GetMapping("/page")
    @SaCheckPermission(value = "basic:deliverycategory:query", type = "admin")
    @Operation(summary = "分页查询送货公司分类")
    public ResponseDTO<PageResult<BasicDeliveryCategoryVO>> queryPage(@Valid @ModelAttribute BasicDeliveryCategoryQueryDTO query) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.queryPage(query));
    }

    /**
     * 查询送货公司分类详情。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param id 待查询主键
     * @return 范围内的档案
     */
    @GetMapping("/{id}")
    @SaCheckPermission(value = "basic:deliverycategory:query", type = "admin")
    @Operation(summary = "查询送货公司分类详情")
    public ResponseDTO<BasicDeliveryCategoryVO> queryDetail(@PathVariable Long id) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /**
     * 新增送货公司分类。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 新增资料
     * @return 新增的档案主键
     */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = "basic:deliverycategory:add", type = "admin")
    @Operation(summary = "新增送货公司分类")
    public ResponseDTO<String> create(@Valid @RequestBody BasicDeliveryCategoryAddDTO input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.create(input));
    }

    /**
     * 编辑送货公司分类。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 原版本及本次提交字段
     * @return 成功响应
     */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = "basic:deliverycategory:update", type = "admin")
    @Operation(summary = "编辑送货公司分类")
    public ResponseDTO<Void> update(@Valid @RequestBody BasicDeliveryCategoryUpdateDTO input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        service.update(input);
        // 事务成功后统一返回空成功结果。
        return ResponseDTO.ok();
    }

    /**
     * 删除送货公司分类。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 档案标识及原版本
     * @return 成功响应
     */
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = "basic:deliverycategory:delete", type = "admin")
    @Operation(summary = "删除送货公司分类")
    public ResponseDTO<Void> delete(@Valid @RequestBody BasicDeliveryCategoryUpdateDTO input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        service.delete(input);
        // 事务成功后统一返回空成功结果。
        return ResponseDTO.ok();
    }

    /**
     * 送货公司分类启停。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 档案标识、版本及目标停用状态
     * @return 成功响应
     */
    @PutMapping("/disabled")
    @RepeatSubmit
    @SaCheckPermission(value = "basic:deliverycategory:disabled", type = "admin")
    @Operation(summary = "送货公司分类启停")
    public ResponseDTO<Void> updateStatus(@Valid @RequestBody BasicDeliveryCategoryUpdateDTO.Status input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        service.updateStatus(input);
        // 事务成功后统一返回空成功结果。
        return ResponseDTO.ok();
    }

    /** 按字段查看权返回分类树的节点。 */
    @GetMapping("/list")
    @SaCheckPermission(value = "basic:deliverycategory:query", type = "admin")
    @Operation(summary = "查询送货公司分类树")
    public ResponseDTO<List<BasicDeliveryCategoryVO>> queryList() {
        return ResponseDTO.ok(service.queryList());
    }

    @GetMapping("/options")
    @SaCheckPermission(value = "basic:deliverycategory:query", type = "admin")
    @Operation(summary = "查询送货公司分类下拉选项")
    public ResponseDTO<List<SelectOptionVO>> queryOptions() {
        return ResponseDTO.ok(service.queryOptions());
    }

    @Operation(summary = "按筛选导出送货公司分类")
    @GetMapping("/exports")
    @SaCheckPermission(value = {"basic:deliverycategory:query", "basic:deliverycategory:export"}, type = "admin")
    public void export(@Valid @ModelAttribute BasicDeliveryCategoryQueryDTO query, HttpServletResponse response) throws IOException {
        ExcelUtil.exportExcel(response, "送货公司分类.xlsx", "送货公司分类", BasicDeliveryCategoryExcelVO.class, service.exportRows(query));
    }

    private final BasicDeliveryCategoryImporter importer;

    @Operation(summary = "下载送货公司分类导入模板")
    @GetMapping("/import-template")
    @SaCheckPermission(value = {"basic:deliverycategory:import", "basic:deliverycategory:add"}, type = "admin")
    public void downloadTemplate(HttpServletResponse response) throws IOException {
        importer.downloadTemplate(response);
    }

    /** 执行流程：解析文件，整批校验并保存。 */
    @Operation(summary = "导入送货公司分类基础资料")
    @PostMapping("/imports/excel")
    @SaCheckPermission(value = {"basic:deliverycategory:import", "basic:deliverycategory:add"}, type = "admin")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ExcelImportResultVO<BasicDeliveryCategoryImportDTO>> importExcel(@RequestParam("file") MultipartFile file) {
        return ResponseDTO.ok(importer.importExcel(file));
    }

    /** 执行流程：按原行号重新校验并保存全部修正行。 */
    @Operation(summary = "提交修正后的送货公司分类基础资料")
    @PostMapping("/imports")
    @SaCheckPermission(value = {"basic:deliverycategory:import", "basic:deliverycategory:add"}, type = "admin")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ExcelImportResultVO<BasicDeliveryCategoryImportDTO>> importRows(@RequestBody ExcelImportRequestDTO<BasicDeliveryCategoryImportDTO> request) {
        return ResponseDTO.ok(importer.importRows(request));
    }
}
