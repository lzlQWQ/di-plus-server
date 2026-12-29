package com.diluxue.diplus.boot.module.business.order.controller.admin;

import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.bind.annotation.RequestParam;
import com.diluxue.diplus.base.module.support.excelimport.domain.vo.ExcelImportResultVO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.TradeOrderImportDTO;
import com.diluxue.diplus.boot.module.business.order.service.TradeOrderImporter;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import com.diluxue.diplus.boot.module.business.order.domain.vo.TradeOrderExcelVO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.OrderActionDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.PurchasePriceDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.query.AdjustmentHistoryQueryDTO;
import com.diluxue.diplus.boot.module.business.order.domain.vo.AdjustmentHistoryVO;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.order.domain.dto.TradeOrderAddDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.TradeOrderUpdateDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.query.TradeOrderQueryDTO;
import com.diluxue.diplus.boot.module.business.order.domain.vo.TradeOrderVO;
import com.diluxue.diplus.boot.module.business.order.service.TradeOrderService;
import com.diluxue.diplus.boot.module.business.stock.service.StockWarningPurchaseService;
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
 * 辅料采购单管理接口。
 *
 * @author Codex
 * @since 2026/12/24
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "业务单据·辅料采购单")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/order/accessory-purchase")
public class AccessoryPurchaseController {

    private final TradeOrderService service;
    private final StockWarningPurchaseService warnings;

    /**
     * 执行流程：复核预警及采购权限 -> 锁内重算缺口 -> 创建辅料采购草稿并绑定原预警。
     *
     * @param id 生效的安全库存明细主键
     * @param additionalIds 同仓同类安全库存其余行主键，按请求顺序追加，最多 49 行
     * @param input 采购草稿，明细按首行及追加行顺序逐条对应
     * @return 新采购单主键，来源或数量变化时事务回滚
     */
    @PostMapping("/warnings/{id}")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:accessorypurchase:add", "order:accessorypurchase:query", "stock:warning:purchase",
            "stock:warning:query", "stock:safety:query", "basic:warehouse:query", "supply:inbound:inventory",
            "material:accessory:query"}, type = "admin")
    @Operation(summary = "库存预警转辅料采购草稿")
    public ResponseDTO<String> createFromWarning(@PathVariable Long id,
            @RequestParam(required = false) java.util.List<Long> additionalIds, @Valid @RequestBody TradeOrderAddDTO input) {
        // 采购服务统一复核新增字段、动态资料、单价和单号。
        return ResponseDTO.ok(warnings.create(id, additionalIds, input));
    }

    /**
     * 分页查询辅料采购单。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param query 分页与筛选条件
     * @return 仅返回授权范围内的记录及其总数
     */
    @GetMapping("/page")
    @SaCheckPermission(value = "order:accessorypurchase:query", type = "admin")
    @Operation(summary = "分页查询辅料采购单")
    public ResponseDTO<PageResult<TradeOrderVO>> queryPage(@Valid @ModelAttribute TradeOrderQueryDTO query) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.queryPage(query));
    }

    /**
     * 查询辅料采购单详情。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param id 待查询主键
     * @return 范围内的档案
     */
    @GetMapping("/{id}")
    @SaCheckPermission(value = "order:accessorypurchase:query", type = "admin")
    @Operation(summary = "查询辅料采购单详情")
    public ResponseDTO<TradeOrderVO> queryDetail(@PathVariable Long id) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /**
     * 新增辅料采购单。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 新增资料
     * @return 新增的档案主键
     */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = "order:accessorypurchase:add", type = "admin")
    @Operation(summary = "新增辅料采购单")
    public ResponseDTO<String> create(@Valid @RequestBody TradeOrderAddDTO input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.create(input));
    }

    /**
     * 编辑辅料采购单。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 原版本及本次提交字段
     * @return 成功响应
     */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = "order:accessorypurchase:update", type = "admin")
    @Operation(summary = "编辑辅料采购单")
    public ResponseDTO<Void> update(@Valid @RequestBody TradeOrderUpdateDTO input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        service.update(input);
        // 事务成功后统一返回空成功结果。
        return ResponseDTO.ok();
    }

    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = "order:accessorypurchase:delete", type = "admin")
    @Operation(summary = "删除未审核单据")
    public ResponseDTO<Void> delete(@Valid @RequestBody OrderActionDTO input) {
        service.delete(input);
        return ResponseDTO.ok();
    }

    /** 辅料采购单提交。验证版本和独立操作权 -> 执行状态流转 -> 返回成功。 */
    @PutMapping("/submit")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:accessorypurchase:query", "order:accessorypurchase:submit"}, type = "admin")
    @Operation(summary = "辅料采购单提交")
    public ResponseDTO<Void> updateSubmit(@Valid @RequestBody OrderActionDTO input) {
        // 权限范围、审批条件和审计在单据事务内统一处理。
        service.transition(input, "submit");
        return ResponseDTO.ok();
    }

    /** 辅料采购单撤回提交。验证版本和独立操作权 -> 执行状态流转 -> 返回成功。 */
    @PutMapping("/withdraw")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:accessorypurchase:query", "order:accessorypurchase:withdraw"}, type = "admin")
    @Operation(summary = "辅料采购单撤回提交")
    public ResponseDTO<Void> updateWithdraw(@Valid @RequestBody OrderActionDTO input) {
        // 权限范围、审批条件和审计在单据事务内统一处理。
        service.transition(input, "withdraw");
        return ResponseDTO.ok();
    }

    /** 辅料采购单复审。验证版本和独立操作权 -> 执行状态流转 -> 返回成功。 */
    @PutMapping("/recheck")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:accessorypurchase:query", "order:accessorypurchase:recheck"}, type = "admin")
    @Operation(summary = "辅料采购单复审")
    public ResponseDTO<Void> updateRecheck(@Valid @RequestBody OrderActionDTO input) {
        // 权限范围、审批条件和审计在单据事务内统一处理。
        service.transition(input, "recheck");
        return ResponseDTO.ok();
    }

    /** 辅料采购单撤销复审。验证版本和独立操作权 -> 执行状态流转 -> 返回成功。 */
    @PutMapping("/unrecheck")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:accessorypurchase:query", "order:accessorypurchase:unrecheck"}, type = "admin")
    @Operation(summary = "辅料采购单撤销复审")
    public ResponseDTO<Void> updateUnrecheck(@Valid @RequestBody OrderActionDTO input) {
        // 权限范围、审批条件和审计在单据事务内统一处理。
        service.transition(input, "unrecheck");
        return ResponseDTO.ok();
    }

    /** 辅料采购单工厂财审。验证版本和独立操作权 -> 执行状态流转 -> 返回成功。 */
    @PutMapping("/factoryFinance")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:accessorypurchase:query", "order:accessorypurchase:factoryFinance"}, type = "admin")
    @Operation(summary = "辅料采购单工厂财审")
    public ResponseDTO<Void> updateFactoryFinance(@Valid @RequestBody OrderActionDTO input) {
        // 权限范围、审批条件和审计在单据事务内统一处理。
        service.transition(input, "factoryFinance");
        return ResponseDTO.ok();
    }

    /** 辅料采购单撤销工厂财审。验证版本和独立操作权 -> 执行状态流转 -> 返回成功。 */
    @PutMapping("/unfactoryFinance")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:accessorypurchase:query", "order:accessorypurchase:unfactoryFinance"}, type = "admin")
    @Operation(summary = "辅料采购单撤销工厂财审")
    public ResponseDTO<Void> updateUnfactoryFinance(@Valid @RequestBody OrderActionDTO input) {
        // 权限范围、审批条件和审计在单据事务内统一处理。
        service.transition(input, "unfactoryFinance");
        return ResponseDTO.ok();
    }

    /** 已审核辅料采购单调价。限定原单和变更行 -> 服务层重算金额并追加历史。 */
    @PutMapping("/prices")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    @SaCheckPermission(value = {"order:accessorypurchase:query", "order:accessorypurchase:reprice", "material:pricing:adjust"}, type = "admin")
    @Operation(summary = "辅料采购单审后调价")
    public ResponseDTO<Void> updatePrices(@Valid @RequestBody PurchasePriceDTO input) {
        // 仅接收已有行主键、原币单价和调价原因。
        service.updatePrices(input);
        return ResponseDTO.ok();
    }

    /** 辅料采购单调价记录。按原单检查权限 -> 受控查询原价与新价。 */
    @GetMapping("/{id}/adjustments/history")
    @OperateLog(recordResponseData = false)
    @SaCheckPermission(value = {"order:accessorypurchase:query", "support:dataChangeLog:query"}, type = "admin")
    @Operation(summary = "查询辅料采购单调价历史")
    public ResponseDTO<PageResult<AdjustmentHistoryVO>> queryAdjustmentHistory(@PathVariable Long id,
            @ModelAttribute @Valid AdjustmentHistoryQueryDTO query) {
        // 表头和分页仅在可见的调价明细内生效。
        return ResponseDTO.ok(service.adjustmentHistory(id, query));
    }

    @PutMapping("/approve")
    @RepeatSubmit
    @SaCheckPermission(value = "order:accessorypurchase:approve", type = "admin")
    @Operation(summary = "审核辅料采购单")
    public ResponseDTO<Void> updateApprove(@Valid @RequestBody OrderActionDTO input) {
        service.transition(input, "approve");
        return ResponseDTO.ok();
    }

    @PutMapping("/reject")
    @RepeatSubmit
    @SaCheckPermission(value = "order:accessorypurchase:reject", type = "admin")
    @Operation(summary = "拒绝辅料采购单")
    public ResponseDTO<Void> updateReject(@Valid @RequestBody OrderActionDTO input) {
        service.transition(input, "reject");
        return ResponseDTO.ok();
    }

    @PutMapping("/unapprove")
    @RepeatSubmit
    @SaCheckPermission(value = "order:accessorypurchase:unapprove", type = "admin")
    @Operation(summary = "反审核辅料采购单")
    public ResponseDTO<Void> updateUnapprove(@Valid @RequestBody OrderActionDTO input) {
        service.transition(input, "unapprove");
        return ResponseDTO.ok();
    }

    @PutMapping("/finance")
    @RepeatSubmit
    @SaCheckPermission(value = "order:accessorypurchase:finance", type = "admin")
    @Operation(summary = "财审辅料采购单")
    public ResponseDTO<Void> updateFinance(@Valid @RequestBody OrderActionDTO input) {
        service.transition(input, "finance");
        return ResponseDTO.ok();
    }

    @PutMapping("/unfinance")
    @RepeatSubmit
    @SaCheckPermission(value = "order:accessorypurchase:unfinance", type = "admin")
    @Operation(summary = "反财审辅料采购单")
    public ResponseDTO<Void> updateUnfinance(@Valid @RequestBody OrderActionDTO input) {
        service.transition(input, "unfinance");
        return ResponseDTO.ok();
    }

    @PutMapping("/close")
    @RepeatSubmit
    @SaCheckPermission(value = "order:accessorypurchase:close", type = "admin")
    @Operation(summary = "结案辅料采购单")
    public ResponseDTO<Void> updateClose(@Valid @RequestBody OrderActionDTO input) {
        service.transition(input, "close");
        return ResponseDTO.ok();
    }

    @PutMapping("/reopen")
    @RepeatSubmit
    @SaCheckPermission(value = "order:accessorypurchase:reopen", type = "admin")
    @Operation(summary = "反结案辅料采购单")
    public ResponseDTO<Void> updateReopen(@Valid @RequestBody OrderActionDTO input) {
        service.transition(input, "reopen");
        return ResponseDTO.ok();
    }

    @PutMapping("/cancel")
    @RepeatSubmit
    @SaCheckPermission(value = "order:accessorypurchase:cancel", type = "admin")
    @Operation(summary = "作废辅料采购单")
    public ResponseDTO<Void> updateCancel(@Valid @RequestBody OrderActionDTO input) {
        service.transition(input, "cancel");
        return ResponseDTO.ok();
    }

    @PutMapping("/restore")
    @RepeatSubmit
    @SaCheckPermission(value = "order:accessorypurchase:restore", type = "admin")
    @Operation(summary = "恢复辅料采购单")
    public ResponseDTO<Void> updateRestore(@Valid @RequestBody OrderActionDTO input) {
        service.transition(input, "restore");
        return ResponseDTO.ok();
    }

    @Operation(summary = "按筛选导出辅料采购单")
    @GetMapping("/exports")
    @SaCheckPermission(value = {"order:accessorypurchase:query", "order:accessorypurchase:export"}, type = "admin")
    public void export(@Valid @ModelAttribute TradeOrderQueryDTO query, HttpServletResponse response) throws IOException {
        // 在导出事务中取得同批固定行与授权动态列。
        var sheet = service.exportRows(query);
        // 开流前由公共工具再次核验固定列权限和动态列行数。
        ExcelUtil.exportExcelWithDynamicColumns(response, "辅料采购单.xlsx", TradeOrderExcelVO.class,
                sheet.rows(), TradeOrderExcelVO.columnKeys(), sheet.columns());
    }

    private final TradeOrderImporter importer;

    @Operation(summary = "下载辅料采购单导入模板")
    @GetMapping("/import-template")
    @SaCheckPermission(value = {"order:accessorypurchase:import", "order:accessorypurchase:add"}, type = "admin")
    public void downloadTemplate(HttpServletResponse response) throws IOException {
        importer.downloadTemplate(response);
    }

    /** 执行流程：解析文件，整批校验并保存。 */
    @Operation(summary = "导入辅料采购单")
    @PostMapping("/imports/excel")
    @SaCheckPermission(value = {"order:accessorypurchase:import", "order:accessorypurchase:add"}, type = "admin")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ExcelImportResultVO<TradeOrderImportDTO>> importExcel(@RequestParam("file") MultipartFile file) {
        return ResponseDTO.ok(importer.importExcel(file));
    }

    /** 执行流程：按原行号重新校验并保存全部修正行。 */
    @Operation(summary = "提交修正后的辅料采购单")
    @PostMapping("/imports")
    @SaCheckPermission(value = {"order:accessorypurchase:import", "order:accessorypurchase:add"}, type = "admin")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ExcelImportResultVO<TradeOrderImportDTO>> importRows(@RequestBody ExcelImportRequestDTO<TradeOrderImportDTO> request) {
        return ResponseDTO.ok(importer.importRows(request));
    }

    @GetMapping("/{id}/history")
    @SaCheckPermission(value = {"order:accessorypurchase:query","support:dataChangeLog:query"}, type = "admin")
    @Operation(summary = "查询当前单据最近一百次操作")
    public ResponseDTO<java.util.List<com.diluxue.diplus.boot.module.business.order.domain.vo.OrderHistoryVO>> queryHistory(@PathVariable Long id) {
        return ResponseDTO.ok(service.history(id));
    }

    @org.springframework.beans.factory.annotation.Autowired
    private com.diluxue.diplus.boot.module.system.design.PageWorkbook rowWorkbook;

    @GetMapping("/{id}/row-fields/export")
    @Operation(summary = "导出当前记录的明细动态列")
    @SaCheckPermission(value = {"order:accessorypurchase:query","order:accessorypurchase:export"},type = "admin")
    public void exportRowFields(@PathVariable Long id,@RequestParam String section,
                                jakarta.servlet.http.HttpServletResponse response) throws java.io.IOException {
        var detail=service.queryDetail(id);
        rowWorkbook.exportRows(com.diluxue.diplus.boot.module.system.design.PageModule.accessoryPurchase,section,detail,detail.getVersion(),response);
    }

    @PostMapping(value = "/{id}/row-fields/import", consumes = "multipart/form-data")
    @Operation(summary = "预览明细动态列导入，随原单保存生效")
    @SaCheckPermission(value = {"order:accessorypurchase:query","order:accessorypurchase:import","order:accessorypurchase:update"},type = "admin")
    @com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog(recordResponseData=false)
    public ResponseDTO<java.util.Map<String,java.util.Map<String,java.util.List<String>>>> previewRowFields(
            @PathVariable Long id,@RequestParam String section,@RequestParam("file") org.springframework.web.multipart.MultipartFile file) {
        var detail=service.queryDetail(id);
        return ResponseDTO.ok(rowWorkbook.previewRows(com.diluxue.diplus.boot.module.system.design.PageModule.accessoryPurchase,
                section,detail,detail.getVersion(),file));
    }
}
