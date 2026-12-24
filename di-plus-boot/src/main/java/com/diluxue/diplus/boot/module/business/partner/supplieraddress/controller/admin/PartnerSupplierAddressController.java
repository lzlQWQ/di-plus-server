package com.diluxue.diplus.boot.module.business.partner.supplieraddress.controller.admin;

import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.bind.annotation.RequestParam;
import com.diluxue.diplus.base.module.support.excelimport.domain.vo.ExcelImportResultVO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.boot.module.business.partner.supplieraddress.domain.dto.PartnerSupplierAddressImportDTO;
import com.diluxue.diplus.boot.module.business.partner.supplieraddress.service.PartnerSupplierAddressImporter;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import com.diluxue.diplus.boot.module.business.partner.supplieraddress.domain.vo.PartnerSupplierAddressExcelVO;
import java.util.List;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.partner.supplieraddress.domain.dto.PartnerSupplierAddressAddDTO;
import com.diluxue.diplus.boot.module.business.partner.supplieraddress.domain.dto.PartnerSupplierAddressUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.supplieraddress.domain.dto.query.PartnerSupplierAddressQueryDTO;
import com.diluxue.diplus.boot.module.business.partner.supplieraddress.domain.vo.PartnerSupplierAddressVO;
import com.diluxue.diplus.boot.module.business.partner.supplieraddress.service.PartnerSupplierAddressService;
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
 * 供应商地址档案管理接口。
 *
 * @author Codex
 * @since 2026/12/24
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "基础档案·供应商地址档案")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/partner/supplier-address")
public class PartnerSupplierAddressController {

    private final PartnerSupplierAddressService service;

    /**
     * 分页查询供应商地址档案。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param query 分页与筛选条件
     * @return 仅返回授权范围内的记录及其总数
     */
    @GetMapping("/page")
    @SaCheckPermission(value = "partner:supplieraddress:query", type = "admin")
    @Operation(summary = "分页查询供应商地址档案")
    public ResponseDTO<PageResult<PartnerSupplierAddressVO>> queryPage(@Valid @ModelAttribute PartnerSupplierAddressQueryDTO query) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.queryPage(query));
    }

    /**
     * 查询供应商地址档案详情。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param id 待查询主键
     * @return 范围内的档案
     */
    @GetMapping("/{id}")
    @SaCheckPermission(value = "partner:supplieraddress:query", type = "admin")
    @Operation(summary = "查询供应商地址档案详情")
    public ResponseDTO<PartnerSupplierAddressVO> queryDetail(@PathVariable Long id) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /**
     * 新增供应商地址档案。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 新增资料
     * @return 新增的档案主键
     */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = "partner:supplieraddress:add", type = "admin")
    @Operation(summary = "新增供应商地址档案")
    public ResponseDTO<String> create(@Valid @RequestBody PartnerSupplierAddressAddDTO input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.create(input));
    }

    /**
     * 编辑供应商地址档案。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 原版本及本次提交字段
     * @return 成功响应
     */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = "partner:supplieraddress:update", type = "admin")
    @Operation(summary = "编辑供应商地址档案")
    public ResponseDTO<Void> update(@Valid @RequestBody PartnerSupplierAddressUpdateDTO input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        service.update(input);
        // 事务成功后统一返回空成功结果。
        return ResponseDTO.ok();
    }

    /**
     * 删除供应商地址档案。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 档案标识及原版本
     * @return 成功响应
     */
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = "partner:supplieraddress:delete", type = "admin")
    @Operation(summary = "删除供应商地址档案")
    public ResponseDTO<Void> delete(@Valid @RequestBody PartnerSupplierAddressUpdateDTO input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        service.delete(input);
        // 事务成功后统一返回空成功结果。
        return ResponseDTO.ok();
    }

    /**
     * 供应商地址档案启停。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 档案标识、版本及目标停用状态
     * @return 成功响应
     */
    @PutMapping("/disabled")
    @RepeatSubmit
    @SaCheckPermission(value = "partner:supplieraddress:disabled", type = "admin")
    @Operation(summary = "供应商地址档案启停")
    public ResponseDTO<Void> updateStatus(@Valid @RequestBody PartnerSupplierAddressUpdateDTO.Status input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        service.updateStatus(input);
        // 事务成功后统一返回空成功结果。
        return ResponseDTO.ok();
    }

    /** 查询供应商地址档案下拉选项。 */
    @GetMapping("/options")
    @SaCheckPermission(value = "partner:supplieraddress:query", type = "admin")
    @Operation(summary = "查询供应商地址档案下拉选项")
    public ResponseDTO<List<SelectOptionVO>> queryOptions() {
        return ResponseDTO.ok(service.queryOptions());
    }

    @Operation(summary = "按筛选导出供应商地址档案")
    @GetMapping("/exports")
    @SaCheckPermission(value = {"partner:supplieraddress:query", "partner:supplieraddress:export"}, type = "admin")
    public void export(@Valid @ModelAttribute PartnerSupplierAddressQueryDTO query, HttpServletResponse response) throws IOException {
        ExcelUtil.exportExcel(response, "供应商地址档案.xlsx", "供应商地址档案", PartnerSupplierAddressExcelVO.class, service.exportRows(query));
    }

    private final PartnerSupplierAddressImporter importer;

    @Operation(summary = "下载供应商地址导入模板")
    @GetMapping("/import-template")
    @SaCheckPermission(value = {"partner:supplieraddress:import", "partner:supplieraddress:add"}, type = "admin")
    public void downloadTemplate(HttpServletResponse response) throws IOException {
        importer.downloadTemplate(response);
    }

    /** 执行流程：解析文件，整批校验并保存。 */
    @Operation(summary = "导入供应商地址基础资料")
    @PostMapping("/imports/excel")
    @SaCheckPermission(value = {"partner:supplieraddress:import", "partner:supplieraddress:add"}, type = "admin")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ExcelImportResultVO<PartnerSupplierAddressImportDTO>> importExcel(@RequestParam("file") MultipartFile file) {
        return ResponseDTO.ok(importer.importExcel(file));
    }

    /** 执行流程：按原行号重新校验并保存全部修正行。 */
    @Operation(summary = "提交修正后的供应商地址基础资料")
    @PostMapping("/imports")
    @SaCheckPermission(value = {"partner:supplieraddress:import", "partner:supplieraddress:add"}, type = "admin")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ExcelImportResultVO<PartnerSupplierAddressImportDTO>> importRows(@RequestBody ExcelImportRequestDTO<PartnerSupplierAddressImportDTO> request) {
        return ResponseDTO.ok(importer.importRows(request));
    }

    /** 供应商地址共用选档入口，服务内复核来源。 */
    @GetMapping("/suppliers")
    @SaCheckPermission(value = "partner:supplieraddress:query", type = "admin")
    public ResponseDTO<List<SelectOptionVO>> querySuppliers() {
        return ResponseDTO.ok(service.supplierOptions());
    }
}
