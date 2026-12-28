package com.diluxue.diplus.boot.module.business.order.controller.admin;

import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.bind.annotation.RequestParam;
import com.diluxue.diplus.boot.module.business.order.domain.dto.ProductionAdjustmentDTO;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.module.support.excelimport.domain.vo.ExcelImportResultVO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.TradeOrderImportDTO;
import com.diluxue.diplus.boot.module.business.order.service.TradeOrderImporter;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import com.diluxue.diplus.boot.module.business.order.domain.vo.TradeOrderExcelVO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.OrderActionDTO;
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
import com.diluxue.diplus.boot.module.business.order.domain.vo.AdjustmentHistoryVO;
import com.diluxue.diplus.base.common.domain.PageParam;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 生产订单管理接口。
 *
 * @author Codex
 * @since 2026/12/24
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "业务单据·生产订单")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/order/production-order")
public class ProductionOrderController {

    private final TradeOrderService service;

    /**
     * 分页查询生产订单。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param query 分页与筛选条件
     * @return 仅返回授权范围内的记录及其总数
     */
    @GetMapping("/page")
    @SaCheckPermission(value = "order:productionorder:query", type = "admin")
    @Operation(summary = "分页查询生产订单")
    public ResponseDTO<PageResult<TradeOrderVO>> queryPage(@Valid @ModelAttribute TradeOrderQueryDTO query) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.queryPage(query));
    }

    /**
     * 查询生产订单详情。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param id 待查询主键
     * @return 范围内的档案
     */
    @GetMapping("/{id}")
    @SaCheckPermission(value = "order:productionorder:query", type = "admin")
    @Operation(summary = "查询生产订单详情")
    public ResponseDTO<TradeOrderVO> queryDetail(@PathVariable Long id) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /**
     * 按目标单据重新校验生产订单，仅读取已保存的配码，不生成业务单据。
     *
     * @param id 来源生产订单
     * @param version 打开详情时的版本
     * @param target 目标类型，支持 quote、order、cooperation、Schedule、Outsource、Extra
     * @return 有权使用的款号和 PO 行
     */
    @GetMapping("/{id}/transfer-preview")
    @SaCheckPermission(value = {"order:productionorder:query", "order:productionorder:transfer"}, type = "admin")
    @Operation(summary = "预览生产订单转单明细")
    public ResponseDTO<TradeOrderVO> previewTransfer(@PathVariable Long id, @RequestParam Integer version, @RequestParam String target) {
        return ResponseDTO.ok(service.transferPreview(id, version, target));
    }

    /**
     * 新增生产订单。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 新增资料
     * @return 新增的档案主键
     */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = "order:productionorder:add", type = "admin")
    @Operation(summary = "新增生产订单")
    public ResponseDTO<String> create(@Valid @RequestBody TradeOrderAddDTO input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.create(input));
    }

    /**
     * 编辑生产订单。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 原版本及本次提交字段
     * @return 成功响应
     */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = "order:productionorder:update", type = "admin")
    @Operation(summary = "编辑生产订单")
    public ResponseDTO<Void> update(@Valid @RequestBody TradeOrderUpdateDTO input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        service.update(input);
        // 事务成功后统一返回空成功结果。
        return ResponseDTO.ok();
    }

    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = "order:productionorder:delete", type = "admin")
    @Operation(summary = "删除未审核单据")
    public ResponseDTO<Void> delete(@Valid @RequestBody OrderActionDTO input) {
        service.delete(input);
        return ResponseDTO.ok();
    }

    @PutMapping("/approve")
    @RepeatSubmit
    @SaCheckPermission(value = "order:productionorder:approve", type = "admin")
    @Operation(summary = "审核生产订单")
    public ResponseDTO<Void> updateApprove(@Valid @RequestBody OrderActionDTO input) {
        service.transition(input, "approve");
        return ResponseDTO.ok();
    }

    @PutMapping("/reject")
    @RepeatSubmit
    @SaCheckPermission(value = "order:productionorder:reject", type = "admin")
    @Operation(summary = "拒绝生产订单")
    public ResponseDTO<Void> updateReject(@Valid @RequestBody OrderActionDTO input) {
        service.transition(input, "reject");
        return ResponseDTO.ok();
    }

    @PutMapping("/unapprove")
    @RepeatSubmit
    @SaCheckPermission(value = "order:productionorder:unapprove", type = "admin")
    @Operation(summary = "反审核生产订单")
    public ResponseDTO<Void> updateUnapprove(@Valid @RequestBody OrderActionDTO input) {
        service.transition(input, "unapprove");
        return ResponseDTO.ok();
    }

    @PutMapping("/finance")
    @RepeatSubmit
    @SaCheckPermission(value = "order:productionorder:finance", type = "admin")
    @Operation(summary = "财审生产订单")
    public ResponseDTO<Void> updateFinance(@Valid @RequestBody OrderActionDTO input) {
        service.transition(input, "finance");
        return ResponseDTO.ok();
    }

    @PutMapping("/unfinance")
    @RepeatSubmit
    @SaCheckPermission(value = "order:productionorder:unfinance", type = "admin")
    @Operation(summary = "反财审生产订单")
    public ResponseDTO<Void> updateUnfinance(@Valid @RequestBody OrderActionDTO input) {
        service.transition(input, "unfinance");
        return ResponseDTO.ok();
    }

    @PutMapping("/close")
    @RepeatSubmit
    @SaCheckPermission(value = "order:productionorder:close", type = "admin")
    @Operation(summary = "结案生产订单")
    public ResponseDTO<Void> updateClose(@Valid @RequestBody OrderActionDTO input) {
        service.transition(input, "close");
        return ResponseDTO.ok();
    }

    @PutMapping("/reopen")
    @RepeatSubmit
    @SaCheckPermission(value = "order:productionorder:reopen", type = "admin")
    @Operation(summary = "反结案生产订单")
    public ResponseDTO<Void> updateReopen(@Valid @RequestBody OrderActionDTO input) {
        service.transition(input, "reopen");
        return ResponseDTO.ok();
    }

    @PutMapping("/cancel")
    @RepeatSubmit
    @SaCheckPermission(value = "order:productionorder:cancel", type = "admin")
    @Operation(summary = "作废生产订单")
    public ResponseDTO<Void> updateCancel(@Valid @RequestBody OrderActionDTO input) {
        service.transition(input, "cancel");
        return ResponseDTO.ok();
    }

    @PutMapping("/restore")
    @RepeatSubmit
    @SaCheckPermission(value = "order:productionorder:restore", type = "admin")
    @Operation(summary = "恢复生产订单")
    public ResponseDTO<Void> updateRestore(@Valid @RequestBody OrderActionDTO input) {
        service.transition(input, "restore");
        return ResponseDTO.ok();
    }

    @Operation(summary = "按筛选导出生产订单")
    @GetMapping("/exports")
    @SaCheckPermission(value = {"order:productionorder:query", "order:productionorder:export"}, type = "admin")
    public void export(@Valid @ModelAttribute TradeOrderQueryDTO query, HttpServletResponse response) throws IOException {
        ExcelUtil.exportExcel(response, "生产订单.xlsx", TradeOrderExcelVO.class, service.exportRows(query), TradeOrderExcelVO.columnKeys());
    }

    private final TradeOrderImporter importer;

    @Operation(summary = "下载生产订单导入模板")
    @GetMapping("/import-template")
    @SaCheckPermission(value = {"order:productionorder:import", "order:productionorder:add"}, type = "admin")
    public void downloadTemplate(HttpServletResponse response) throws IOException {
        importer.downloadTemplate(response);
    }

    /** 执行流程：解析文件，整批校验并保存。 */
    @Operation(summary = "导入生产订单")
    @PostMapping("/imports/excel")
    @SaCheckPermission(value = {"order:productionorder:import", "order:productionorder:add"}, type = "admin")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ExcelImportResultVO<TradeOrderImportDTO>> importExcel(@RequestParam("file") MultipartFile file) {
        return ResponseDTO.ok(importer.importExcel(file));
    }

    /** 执行流程：按原行号重新校验并保存全部修正行。 */
    @Operation(summary = "提交修正后的生产订单")
    @PostMapping("/imports")
    @SaCheckPermission(value = {"order:productionorder:import", "order:productionorder:add"}, type = "admin")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ExcelImportResultVO<TradeOrderImportDTO>> importRows(@RequestBody ExcelImportRequestDTO<TradeOrderImportDTO> request) {
        return ResponseDTO.ok(importer.importRows(request));
    }

    /** 执行流程：验证查询权，再按款号、物料范围及双侧字段授权查询预填快照。 */
    @GetMapping("/snapshots")
    @SaCheckPermission(value = {"order:productionorder:query", "product:item:query"}, type = "admin")
    @Operation(summary = "按款号带入生产用料与尺寸")
    public ResponseDTO<TradeOrderVO> querySnapshots(@org.springframework.web.bind.annotation.RequestParam Long itemId) {
        return ResponseDTO.ok(service.productionSnapshots(itemId));
    }

    @GetMapping("/{id}/history")
    @SaCheckPermission(value = {"order:productionorder:query","support:dataChangeLog:query"}, type = "admin")
    @Operation(summary = "查询当前单据最近一百次操作")
    public ResponseDTO<java.util.List<com.diluxue.diplus.boot.module.business.order.domain.vo.OrderHistoryVO>> queryHistory(@PathVariable Long id) {
        return ResponseDTO.ok(service.history(id));
    }

    /** 先校验生产订单和记录查询权限，再按单头范围分页返回可查看的逐行历史。 */
    @GetMapping("/{id}/adjustments/history")
    @SaCheckPermission(value = {"order:productionorder:query", "support:dataChangeLog:query"}, type = "admin")
    @Operation(summary = "分页查询生产订单 PO 调整轨迹")
    public ResponseDTO<PageResult<AdjustmentHistoryVO>> queryAdjustmentHistory(
            @PathVariable Long id, @Valid @ModelAttribute PageParam query) {
        return ResponseDTO.ok(service.adjustmentHistory(id, query.getPageNum(), query.getPageSize()));
    }

    /** 申请调整，由生产订单范围和原版本共同约束。 */
    @PutMapping("/adjustments")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:productionorder:query", "order:productionorder:adjust"}, type = "admin")
    @Operation(summary = "申请调整")
    public ResponseDTO<Void> updateApplyAdjustment(@Valid @RequestBody ProductionAdjustmentDTO input) {
        service.applyAdjustment(input);
        return ResponseDTO.ok();
    }

    /** 通过调整，由生产订单范围和原版本共同约束。 */
    @PutMapping("/adjustments/accept")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:productionorder:query", "order:productionorder:acceptadjustment"}, type = "admin")
    @Operation(summary = "通过调整")
    public ResponseDTO<Void> updateAcceptAdjustment(@Valid @RequestBody OrderActionDTO input) {
        service.reviewAdjustment(input, true);
        return ResponseDTO.ok();
    }

    /** 驳回调整，由生产订单范围和原版本共同约束。 */
    @PutMapping("/adjustments/reject")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:productionorder:query", "order:productionorder:rejectadjustment"}, type = "admin")
    @Operation(summary = "驳回调整")
    public ResponseDTO<Void> updateRejectAdjustment(@Valid @RequestBody OrderActionDTO input) {
        service.reviewAdjustment(input, false);
        return ResponseDTO.ok();
    }

    @org.springframework.beans.factory.annotation.Autowired
    private com.diluxue.diplus.boot.module.system.design.PageWorkbook rowWorkbook;

    @GetMapping("/{id}/row-fields/export")
    @Operation(summary = "导出当前记录的明细动态列")
    @SaCheckPermission(value = {"order:productionorder:query","order:productionorder:export"},type = "admin")
    public void exportRowFields(@PathVariable Long id,@RequestParam String section,
                                jakarta.servlet.http.HttpServletResponse response) throws java.io.IOException {
        var detail=service.queryDetail(id);
        rowWorkbook.exportRows(com.diluxue.diplus.boot.module.system.design.PageModule.productionOrder,section,detail,detail.getVersion(),response);
    }

    @PostMapping(value = "/{id}/row-fields/import", consumes = "multipart/form-data")
    @Operation(summary = "预览明细动态列导入，随原单保存生效")
    @SaCheckPermission(value = {"order:productionorder:query","order:productionorder:import","order:productionorder:update"},type = "admin")
    @com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog(recordResponseData=false)
    public ResponseDTO<java.util.Map<String,java.util.Map<String,java.util.List<String>>>> previewRowFields(
            @PathVariable Long id,@RequestParam String section,@RequestParam("file") org.springframework.web.multipart.MultipartFile file) {
        var detail=service.queryDetail(id);
        return ResponseDTO.ok(rowWorkbook.previewRows(com.diluxue.diplus.boot.module.system.design.PageModule.productionOrder,
                section,detail,detail.getVersion(),file));
    }
}
