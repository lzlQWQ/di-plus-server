package com.diluxue.diplus.boot.module.business.basic.covenant.controller.admin;

import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.bind.annotation.RequestParam;
import com.diluxue.diplus.base.module.support.excelimport.domain.vo.ExcelImportResultVO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.boot.module.business.basic.covenant.domain.dto.BasicCovenantImportDTO;
import com.diluxue.diplus.boot.module.business.basic.covenant.service.BasicCovenantImporter;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import com.diluxue.diplus.boot.module.business.basic.covenant.domain.vo.BasicCovenantExcelVO;
import java.util.List;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.basic.covenant.domain.dto.BasicCovenantAddDTO;
import com.diluxue.diplus.boot.module.business.basic.covenant.domain.dto.BasicCovenantUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.covenant.domain.dto.query.BasicCovenantQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.covenant.domain.vo.BasicCovenantVO;
import com.diluxue.diplus.boot.module.business.basic.covenant.service.BasicCovenantService;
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
 * 合同条款档案管理接口。
 *
 * @author Codex
 * @since 2026/12/24
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "基础档案·合同条款档案")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/basic/covenant")
public class BasicCovenantController {

    private final BasicCovenantService service;

    /**
     * 分页查询合同条款档案。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param query 分页与筛选条件
     * @return 仅返回授权范围内的记录及其总数
     */
    @GetMapping("/page")
    @SaCheckPermission(value = "basic:covenant:query", type = "admin")
    @Operation(summary = "分页查询合同条款档案")
    public ResponseDTO<PageResult<BasicCovenantVO>> queryPage(@Valid @ModelAttribute BasicCovenantQueryDTO query) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.queryPage(query));
    }

    /**
     * 查询合同条款档案详情。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param id 待查询主键
     * @return 范围内的档案
     */
    @GetMapping("/{id}")
    @SaCheckPermission(value = "basic:covenant:query", type = "admin")
    @Operation(summary = "查询合同条款档案详情")
    public ResponseDTO<BasicCovenantVO> queryDetail(@PathVariable Long id) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /**
     * 新增合同条款档案。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 新增资料
     * @return 新增的档案主键
     */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = "basic:covenant:add", type = "admin")
    @Operation(summary = "新增合同条款档案")
    public ResponseDTO<String> create(@Valid @RequestBody BasicCovenantAddDTO input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.create(input));
    }

    /**
     * 编辑合同条款档案。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 原版本及本次提交字段
     * @return 成功响应
     */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = "basic:covenant:update", type = "admin")
    @Operation(summary = "编辑合同条款档案")
    public ResponseDTO<Void> update(@Valid @RequestBody BasicCovenantUpdateDTO input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        service.update(input);
        // 事务成功后统一返回空成功结果。
        return ResponseDTO.ok();
    }

    /**
     * 删除合同条款档案。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 档案标识及原版本
     * @return 成功响应
     */
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = "basic:covenant:delete", type = "admin")
    @Operation(summary = "删除合同条款档案")
    public ResponseDTO<Void> delete(@Valid @RequestBody BasicCovenantUpdateDTO input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        service.delete(input);
        // 事务成功后统一返回空成功结果。
        return ResponseDTO.ok();
    }

    /**
     * 合同条款档案启停。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 档案标识、版本及目标停用状态
     * @return 成功响应
     */
    @PutMapping("/disabled")
    @RepeatSubmit
    @SaCheckPermission(value = "basic:covenant:disabled", type = "admin")
    @Operation(summary = "合同条款档案启停")
    public ResponseDTO<Void> updateStatus(@Valid @RequestBody BasicCovenantUpdateDTO.Status input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        service.updateStatus(input);
        // 事务成功后统一返回空成功结果。
        return ResponseDTO.ok();
    }

    /** 供应商地址关联已启用条款，仅回传单据类型与名称，不传输合同正文。 */
    @GetMapping("/{id}/reference")
    @SaCheckPermission(value = {"basic:covenant:query", "partner:supplieraddress:query", "partner:supplier:query"}, type = "admin")
    @Operation(summary = "查询供应商地址可引用的合同条款标签")
    public ResponseDTO<SelectOptionVO> queryReference(@PathVariable Long id) {
        return ResponseDTO.ok(service.queryReference(id));
    }

    /** 查询合同条款档案下拉选项。 */
    @GetMapping("/options")
    @SaCheckPermission(value = "basic:covenant:query", type = "admin")
    @Operation(summary = "查询合同条款档案下拉选项")
    public ResponseDTO<List<SelectOptionVO>> queryOptions() {
        return ResponseDTO.ok(service.queryOptions());
    }

    @Operation(summary = "按筛选导出合同条款档案")
    @GetMapping("/exports")
    @SaCheckPermission(value = {"basic:covenant:query", "basic:covenant:export"}, type = "admin")
    public void export(@Valid @ModelAttribute BasicCovenantQueryDTO query, HttpServletResponse response) throws IOException {
        ExcelUtil.exportExcel(response, "合同条款档案.xlsx", "合同条款档案", BasicCovenantExcelVO.class, service.exportRows(query));
    }

    private final BasicCovenantImporter importer;

    @Operation(summary = "下载合同条款导入模板")
    @GetMapping("/import-template")
    @SaCheckPermission(value = {"basic:covenant:query", "basic:covenant:import", "basic:covenant:add"}, type = "admin")
    public void downloadTemplate(HttpServletResponse response) throws IOException {
        importer.downloadTemplate(response);
    }

    /** 执行流程：解析文件，整批校验并保存。 */
    @Operation(summary = "导入合同条款")
    @PostMapping("/imports/excel")
    @SaCheckPermission(value = {"basic:covenant:query", "basic:covenant:import", "basic:covenant:add"}, type = "admin")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ExcelImportResultVO<BasicCovenantImportDTO>> importExcel(@RequestParam("file") MultipartFile file) {
        return ResponseDTO.ok(importer.importExcel(file));
    }

    /** 执行流程：按原行号重新校验并保存全部修正行。 */
    @Operation(summary = "提交修正后的合同条款")
    @PostMapping("/imports")
    @SaCheckPermission(value = {"basic:covenant:query", "basic:covenant:import", "basic:covenant:add"}, type = "admin")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ExcelImportResultVO<BasicCovenantImportDTO>> importRows(@RequestBody ExcelImportRequestDTO<BasicCovenantImportDTO> request) {
        return ResponseDTO.ok(importer.importRows(request));
    }
}
