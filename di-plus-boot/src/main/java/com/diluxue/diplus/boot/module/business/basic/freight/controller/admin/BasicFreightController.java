package com.diluxue.diplus.boot.module.business.basic.freight.controller.admin;

import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.bind.annotation.RequestParam;
import com.diluxue.diplus.base.module.support.excelimport.domain.vo.ExcelImportResultVO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.boot.module.business.basic.freight.domain.dto.BasicFreightImportDTO;
import com.diluxue.diplus.boot.module.business.basic.freight.service.BasicFreightImporter;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import com.diluxue.diplus.boot.module.business.basic.freight.domain.vo.BasicFreightExcelVO;
import java.util.List;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.basic.freight.domain.dto.BasicFreightAddDTO;
import com.diluxue.diplus.boot.module.business.basic.freight.domain.dto.BasicFreightUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.freight.domain.dto.query.BasicFreightQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.freight.domain.vo.BasicFreightVO;
import com.diluxue.diplus.boot.module.business.basic.freight.service.BasicFreightService;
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
 * 分段运价管理接口。
 *
 * @author Codex
 * @since 2026/12/29
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "基础档案·分段运价")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/basic/freight")
public class BasicFreightController {

    private final BasicFreightService service;

    /**
     * 分页查询分段运价。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param query 分页与筛选条件
     * @return 仅返回授权范围内的记录及其总数
     */
    @GetMapping("/page")
    @SaCheckPermission(value = "basic:freight:query", type = "admin")
    @Operation(summary = "分页查询分段运价")
    public ResponseDTO<PageResult<BasicFreightVO>> queryPage(@Valid @ModelAttribute BasicFreightQueryDTO query) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.queryPage(query));
    }

    /**
     * 查询分段运价详情。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param id 待查询主键
     * @return 范围内的档案
     */
    @GetMapping("/{id}")
    @SaCheckPermission(value = "basic:freight:query", type = "admin")
    @Operation(summary = "查询分段运价详情")
    public ResponseDTO<BasicFreightVO> queryDetail(@PathVariable Long id) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /**
     * 新增分段运价。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 新增资料
     * @return 新增的档案主键
     */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"basic:freight:query", "basic:freight:add"}, type = "admin")
    @Operation(summary = "新增分段运价")
    public ResponseDTO<String> create(@Valid @RequestBody BasicFreightAddDTO input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.create(input));
    }

    /**
     * 编辑分段运价。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 原版本及本次提交字段
     * @return 成功响应
     */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"basic:freight:query", "basic:freight:update"}, type = "admin")
    @Operation(summary = "编辑分段运价")
    public ResponseDTO<Void> update(@Valid @RequestBody BasicFreightUpdateDTO input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        service.update(input);
        // 事务成功后统一返回空成功结果。
        return ResponseDTO.ok();
    }

    /**
     * 删除分段运价。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 档案标识及原版本
     * @return 成功响应
     */
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"basic:freight:query", "basic:freight:delete"}, type = "admin")
    @Operation(summary = "删除分段运价")
    public ResponseDTO<Void> delete(@Valid @RequestBody BasicFreightUpdateDTO input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        service.delete(input);
        // 事务成功后统一返回空成功结果。
        return ResponseDTO.ok();
    }

    /**
     * 分段运价启停。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 档案标识、版本及目标停用状态
     * @return 成功响应
     */
    @PutMapping("/disabled")
    @RepeatSubmit
    @SaCheckPermission(value = {"basic:freight:query", "basic:freight:disabled"}, type = "admin")
    @Operation(summary = "分段运价启停")
    public ResponseDTO<Void> updateStatus(@Valid @RequestBody BasicFreightUpdateDTO.Status input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        service.updateStatus(input);
        // 事务成功后统一返回空成功结果。
        return ResponseDTO.ok();
    }

    /** 查询分段运价下拉选项。 */
    @GetMapping("/options")
    @SaCheckPermission(value = "basic:freight:query", type = "admin")
    @Operation(summary = "查询分段运价下拉选项")
    public ResponseDTO<List<SelectOptionVO>> queryOptions() {
        return ResponseDTO.ok(service.queryOptions());
    }

    @Operation(summary = "按筛选导出分段运价")
    @GetMapping("/exports")
    @SaCheckPermission(value = {"basic:freight:query", "basic:freight:export"}, type = "admin")
    public void export(@Valid @ModelAttribute BasicFreightQueryDTO query, HttpServletResponse response) throws IOException {
        // 固定列仍由 ExcelUtil 复核逐字段权限，动态列只取本次业务结果上的可见值。
        var sheet = service.exportRows(query);
        ExcelUtil.exportExcelWithDynamicColumns(response, "分段运价.xlsx", BasicFreightExcelVO.class,
                sheet.rows(), sheet.dynamic());
    }

    private final BasicFreightImporter importer;

    @Operation(summary = "下载分段运价导入模板")
    @GetMapping("/import-template")
    @SaCheckPermission(value = {"basic:freight:query", "basic:freight:import", "basic:freight:add"}, type = "admin")
    public void downloadTemplate(HttpServletResponse response) throws IOException {
        importer.downloadTemplate(response);
    }

    /** 执行流程：解析文件，整批校验并保存。 */
    @Operation(summary = "导入分段运价基础资料")
    @PostMapping("/imports/excel")
    @SaCheckPermission(value = {"basic:freight:query", "basic:freight:import", "basic:freight:add"}, type = "admin")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ExcelImportResultVO<BasicFreightImportDTO>> importExcel(@RequestParam("file") MultipartFile file) {
        return ResponseDTO.ok(importer.importExcel(file));
    }

    /** 执行流程：按原行号重新校验并保存全部修正行。 */
    @Operation(summary = "提交修正后的分段运价基础资料")
    @PostMapping("/imports")
    @SaCheckPermission(value = {"basic:freight:query", "basic:freight:import", "basic:freight:add"}, type = "admin")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ExcelImportResultVO<BasicFreightImportDTO>> importRows(@RequestBody ExcelImportRequestDTO<BasicFreightImportDTO> request) {
        return ResponseDTO.ok(importer.importRows(request));
    }

    /** 审核运价。授权和参数校验通过后由领域服务核实来源，失败统一拒绝。 */
    @PutMapping("/approval")
    @RepeatSubmit
    @SaCheckPermission(value = {"basic:freight:query", "basic:freight:approve"}, type = "admin")
    @Operation(summary = "审核运价")
    public ResponseDTO<Void> executeApprove(@Valid @RequestBody BasicFreightUpdateDTO.Review input) {
        // 委托业务服务复核来源及有效状态。
        service.review(input, true);
        return ResponseDTO.ok();
    }

    /** 撤审运价。授权和参数校验通过后由领域服务核实来源，失败统一拒绝。 */
    @PutMapping("/revocation")
    @RepeatSubmit
    @SaCheckPermission(value = {"basic:freight:query", "basic:freight:revoke"}, type = "admin")
    @Operation(summary = "撤审运价")
    public ResponseDTO<Void> executeRevoke(@Valid @RequestBody BasicFreightUpdateDTO.Review input) {
        // 委托业务服务复核来源及有效状态。
        service.review(input, false);
        return ResponseDTO.ok();
    }

    /** 匹配有效运价。授权和参数校验通过后由领域服务核实来源，失败统一拒绝。 */
    @GetMapping("/matches")
    @SaCheckPermission(value = {"basic:freight:query", "basic:freight:match"}, type = "admin")
    @Operation(summary = "匹配有效运价")
    public ResponseDTO<BasicFreightVO> queryMatches(@Valid @ModelAttribute BasicFreightQueryDTO.Match input) {
        // 委托业务服务复核来源及有效状态。
        return ResponseDTO.ok(service.match(input));
    }

    /** 查询已审运价快照。授权和参数校验通过后由领域服务核实来源，失败统一拒绝。 */
    @GetMapping("/{id}/history")
    @SaCheckPermission(value = {"basic:freight:query", "basic:freight:history"}, type = "admin")
    @Operation(summary = "查询已审运价快照")
    public ResponseDTO<List<BasicFreightVO>> queryHistory(@PathVariable("id") Long input) {
        // 委托业务服务复核来源及有效状态。
        return ResponseDTO.ok(service.history(input));
    }

    /** 选择运价供应商。授权和参数校验通过后由领域服务核实来源，失败统一拒绝。 */
    @GetMapping("/suppliers/options")
    @SaCheckPermission(value = "basic:freight:query", type = "admin")
    @Operation(summary = "选择运价供应商")
    public ResponseDTO<List<SelectOptionVO>> querySuppliers() {
        // 委托业务服务复核来源及有效状态。
        return ResponseDTO.ok(service.supplierOptions());
    }
}
