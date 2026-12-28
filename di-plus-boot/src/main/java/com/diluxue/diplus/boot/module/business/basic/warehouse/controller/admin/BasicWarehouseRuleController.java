package com.diluxue.diplus.boot.module.business.basic.warehouse.controller.admin;

import org.springframework.web.multipart.MultipartFile;
import com.diluxue.diplus.base.module.support.excelimport.domain.vo.ExcelImportResultVO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.dto.BasicWarehouseRuleImportDTO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.service.BasicWarehouseRuleImporter;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.vo.BasicWarehouseRuleExcelVO;
import java.util.List;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import cn.dev33.satoken.annotation.SaCheckPermission;
import org.springframework.web.bind.annotation.RequestParam;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.dto.BasicWarehouseRuleAddDTO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.dto.BasicWarehouseRuleUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.dto.query.BasicWarehouseRuleQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.vo.BasicWarehouseRuleVO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.service.BasicWarehouseRuleService;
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
 * 默认仓库规则管理接口。
 *
 * @author Codex
 * @since 2026/12/28
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "基础档案·默认仓库规则")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/basic/warehouse-rule")
public class BasicWarehouseRuleController {

    private final BasicWarehouseRuleService service;

    /**
     * 分页查询默认仓库规则。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param query 分页与筛选条件
     * @return 仅返回授权范围内的记录及其总数
     */
    @GetMapping("/page")
    @SaCheckPermission(value = "basic:warehouseRule:query", type = "admin")
    @Operation(summary = "分页查询默认仓库规则")
    public ResponseDTO<PageResult<BasicWarehouseRuleVO>> queryPage(@Valid @ModelAttribute BasicWarehouseRuleQueryDTO query) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.queryPage(query));
    }

    /**
     * 查询默认仓库规则详情。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param id 待查询主键
     * @return 范围内的档案
     */
    @GetMapping("/{id}")
    @SaCheckPermission(value = "basic:warehouseRule:query", type = "admin")
    @Operation(summary = "查询默认仓库规则详情")
    public ResponseDTO<BasicWarehouseRuleVO> queryDetail(@PathVariable Long id) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /**
     * 新增默认仓库规则。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 新增资料
     * @return 新增的档案主键
     */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = "basic:warehouseRule:add", type = "admin")
    @Operation(summary = "新增默认仓库规则")
    public ResponseDTO<String> create(@Valid @RequestBody BasicWarehouseRuleAddDTO input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.create(input));
    }

    /**
     * 编辑默认仓库规则。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 原版本及本次提交字段
     * @return 成功响应
     */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = "basic:warehouseRule:update", type = "admin")
    @Operation(summary = "编辑默认仓库规则")
    public ResponseDTO<Void> update(@Valid @RequestBody BasicWarehouseRuleUpdateDTO input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        service.update(input);
        // 事务成功后统一返回空成功结果。
        return ResponseDTO.ok();
    }

    /**
     * 删除默认仓库规则。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 档案标识及原版本
     * @return 成功响应
     */
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = "basic:warehouseRule:delete", type = "admin")
    @Operation(summary = "删除默认仓库规则")
    public ResponseDTO<Void> delete(@Valid @RequestBody BasicWarehouseRuleUpdateDTO.Status input) {
        // 仅接受定位与版本。
        service.delete(input);
        // 事务成功后统一返回空成功结果。
        return ResponseDTO.ok();
    }

    /** 按版本重新核验仓库及规则适用范围，失效规则不可启用。 */
    @PutMapping("/enable")
    @RepeatSubmit
    @SaCheckPermission(value = "basic:warehouseRule:enable", type = "admin")
    @Operation(summary = "启用默认仓库规则")
    public ResponseDTO<Void> updateEnable(@Valid @RequestBody BasicWarehouseRuleUpdateDTO.Status input) {
        // 操作权限与启停字段权限分别验证。
        service.updateStatus(input, false);
        return ResponseDTO.ok();
    }

    /** 停用后不参与新单推荐，不改变历史单据。 */
    @PutMapping("/disable")
    @RepeatSubmit
    @SaCheckPermission(value = "basic:warehouseRule:disable", type = "admin")
    @Operation(summary = "停用默认仓库规则")
    public ResponseDTO<Void> updateDisable(@Valid @RequestBody BasicWarehouseRuleUpdateDTO.Status input) {
        // 操作权限与启停字段权限分别验证。
        service.updateStatus(input, true);
        return ResponseDTO.ok();
    }

    /** 按关联字段分别收敛可用选项。 */
    @GetMapping("/options")
    @SaCheckPermission(value = "basic:warehouseRule:query", type = "admin")
    @Operation(summary = "查询默认仓库规则的部门、分类或仓库选项")
    public ResponseDTO<List<SelectOptionVO>> queryOptions(@Valid @ModelAttribute BasicWarehouseRuleQueryDTO.Options query) {
        // 只返回授权来源的编号和可读标签。
        return ResponseDTO.ok(service.queryOptions(query));
    }

    /** 在目标业务权限和仓库范围内，推荐零至一个仓库，不返回规则信息。 */
    @GetMapping("/recommendation")
    @SaCheckPermission(value = "basic:warehouse:query", type = "admin")
    @Operation(summary = "按业务、当前部门与来源物料推荐仓库")
    public ResponseDTO<List<SelectOptionVO>> queryRecommendation(@Valid @ModelAttribute BasicWarehouseRuleQueryDTO.Recommendation query) {
        // 调用者不能指定其他部门代查。
        return ResponseDTO.ok(service.recommend(query));
    }

    @Operation(summary = "按筛选导出默认仓库规则")
    @GetMapping("/exports")
    @SaCheckPermission(value = {"basic:warehouseRule:query", "basic:warehouseRule:export"}, type = "admin")
    public void export(@Valid @ModelAttribute BasicWarehouseRuleQueryDTO query, HttpServletResponse response) throws IOException {
        var data = service.exportRows(query);
        ExcelUtil.exportExcelWithDynamicColumns(response, "默认仓库规则.xlsx", BasicWarehouseRuleExcelVO.class,
                data.rows(), data.columns());
    }

    private final BasicWarehouseRuleImporter importer;

    @Operation(summary = "下载默认仓库规则导入模板")
    @GetMapping("/import-template")
    @SaCheckPermission(value = {"basic:warehouseRule:import", "basic:warehouseRule:add"}, type = "admin")
    public void downloadTemplate(HttpServletResponse response) throws IOException {
        importer.downloadTemplate(response);
    }

    /** 执行流程：解析文件，整批校验并保存。 */
    @Operation(summary = "导入默认仓库规则")
    @PostMapping("/imports/excel")
    @SaCheckPermission(value = {"basic:warehouseRule:import", "basic:warehouseRule:add"}, type = "admin")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ExcelImportResultVO<BasicWarehouseRuleImportDTO>> importExcel(@RequestParam("file") MultipartFile file) {
        return ResponseDTO.ok(importer.importExcel(file));
    }

    /** 执行流程：按原行号重新校验并保存全部修正行。 */
    @Operation(summary = "提交修正后的默认仓库规则")
    @PostMapping("/imports")
    @SaCheckPermission(value = {"basic:warehouseRule:import", "basic:warehouseRule:add"}, type = "admin")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ExcelImportResultVO<BasicWarehouseRuleImportDTO>> importRows(@RequestBody ExcelImportRequestDTO<BasicWarehouseRuleImportDTO> request) {
        return ResponseDTO.ok(importer.importRows(request));
    }
}
