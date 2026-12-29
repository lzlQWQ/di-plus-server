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
import com.diluxue.diplus.boot.module.business.order.domain.dto.RequisitionPurchaseDTO;
import java.util.List;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 辅料申购单管理接口。
 *
 * @author Codex
 * @since 2026/12/24
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "业务单据·辅料申购单")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/order/accessory-requisition")
public class AccessoryRequisitionController {

    private final TradeOrderService service;

    /**
     * 分页查询辅料申购单。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param query 分页与筛选条件
     * @return 仅返回授权范围内的记录及其总数
     */
    @GetMapping("/page")
    @SaCheckPermission(value = "order:accessoryrequisition:query", type = "admin")
    @Operation(summary = "分页查询辅料申购单")
    public ResponseDTO<PageResult<TradeOrderVO>> queryPage(@Valid @ModelAttribute TradeOrderQueryDTO query) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.queryPage(query));
    }

    /**
     * 查询辅料申购单详情。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param id 待查询主键
     * @return 范围内的档案
     */
    @GetMapping("/{id}")
    @SaCheckPermission(value = "order:accessoryrequisition:query", type = "admin")
    @Operation(summary = "查询辅料申购单详情")
    public ResponseDTO<TradeOrderVO> queryDetail(@PathVariable Long id) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /**
     * 按供应商分批转辅料采购。
     * 执行流程：校验转单权限和选择 -> 在同一事务内校验余量并创建采购草稿。
     * @param input 申购版本与本次选中的明细
     * @return 按供应商首次出现顺序排列的采购单主键
     */
    @PostMapping("/purchases")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:accessoryrequisition:transfer", "order:accessoryrequisition:query",
            "order:accessorypurchase:query", "order:accessorypurchase:add"}, type = "admin")
    @Operation(summary = "按供应商分批转辅料采购")
    public ResponseDTO<List<String>> createPurchasesBySupplier(@Valid @RequestBody RequisitionPurchaseDTO input) {
        return ResponseDTO.ok(service.purchaseBySupplier(input));
    }

    /** 辅料申购单提交。核对操作权限和原版本 -> 进入统一状态流转 -> 返回成功。 */
    @PutMapping("/submit")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:accessoryrequisition:query", "order:accessoryrequisition:submit"}, type = "admin")
    @Operation(summary = "辅料申购单提交")
    public ResponseDTO<Void> updateSubmit(@Valid @RequestBody OrderActionDTO input) {
        service.transition(input, "submit");
        return ResponseDTO.ok();
    }

    /** 辅料申购单撤回提交。核对操作权限和原版本 -> 进入统一状态流转 -> 返回成功。 */
    @PutMapping("/withdraw")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:accessoryrequisition:query", "order:accessoryrequisition:withdraw"}, type = "admin")
    @Operation(summary = "辅料申购单撤回提交")
    public ResponseDTO<Void> updateWithdraw(@Valid @RequestBody OrderActionDTO input) {
        service.transition(input, "withdraw");
        return ResponseDTO.ok();
    }

    /** 辅料申购单财审。核对操作权限和原版本 -> 进入统一状态流转 -> 返回成功。 */
    @PutMapping("/finance")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:accessoryrequisition:query", "order:accessoryrequisition:finance"}, type = "admin")
    @Operation(summary = "辅料申购单财审")
    public ResponseDTO<Void> updateFinance(@Valid @RequestBody OrderActionDTO input) {
        service.transition(input, "finance");
        return ResponseDTO.ok();
    }

    /** 辅料申购单反财审。核对操作权限和原版本 -> 进入统一状态流转 -> 返回成功。 */
    @PutMapping("/unfinance")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:accessoryrequisition:query", "order:accessoryrequisition:unfinance"}, type = "admin")
    @Operation(summary = "辅料申购单反财审")
    public ResponseDTO<Void> updateUnfinance(@Valid @RequestBody OrderActionDTO input) {
        service.transition(input, "unfinance");
        return ResponseDTO.ok();
    }

    /**
     * 新增辅料申购单。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 新增资料
     * @return 新增的档案主键
     */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = "order:accessoryrequisition:add", type = "admin")
    @Operation(summary = "新增辅料申购单")
    public ResponseDTO<String> create(@Valid @RequestBody TradeOrderAddDTO input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.create(input));
    }

    /**
     * 编辑辅料申购单。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 原版本及本次提交字段
     * @return 成功响应
     */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = "order:accessoryrequisition:update", type = "admin")
    @Operation(summary = "编辑辅料申购单")
    public ResponseDTO<Void> update(@Valid @RequestBody TradeOrderUpdateDTO input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        service.update(input);
        // 事务成功后统一返回空成功结果。
        return ResponseDTO.ok();
    }

    /** 校验删除权 -> 按原版本删除草稿，关联占用在同一事务内释放。 */
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = "order:accessoryrequisition:delete", type = "admin")
    @Operation(summary = "删除未审核单据")
    public ResponseDTO<Void> delete(@Valid @RequestBody OrderActionDTO input) {
        // 由领域服务校验可删除状态及记录范围。
        service.delete(input);
        // 事务成功后统一返回空成功结果。
        return ResponseDTO.ok();
    }

    /** 校验审核权 -> 按单据版本及前置状态执行审核，冲突回滚。 */
    @PutMapping("/approve")
    @RepeatSubmit
    @SaCheckPermission(value = "order:accessoryrequisition:approve", type = "admin")
    @Operation(summary = "审核辅料申购单")
    public ResponseDTO<Void> updateApprove(@Valid @RequestBody OrderActionDTO input) {
        // 后端指定流转动作，忽略客户端状态。
        service.transition(input, "approve");
        // 事务成功后统一返回空成功结果。
        return ResponseDTO.ok();
    }

    /** 校验拒绝权 -> 按单据版本及前置状态执行拒绝，冲突回滚。 */
    @PutMapping("/reject")
    @RepeatSubmit
    @SaCheckPermission(value = "order:accessoryrequisition:reject", type = "admin")
    @Operation(summary = "拒绝辅料申购单")
    public ResponseDTO<Void> updateReject(@Valid @RequestBody OrderActionDTO input) {
        // 后端指定流转动作，忽略客户端状态。
        service.transition(input, "reject");
        // 事务成功后统一返回空成功结果。
        return ResponseDTO.ok();
    }

    /** 校验反审核权 -> 按单据版本及前置状态执行反审核，冲突回滚。 */
    @PutMapping("/unapprove")
    @RepeatSubmit
    @SaCheckPermission(value = "order:accessoryrequisition:unapprove", type = "admin")
    @Operation(summary = "反审核辅料申购单")
    public ResponseDTO<Void> updateUnapprove(@Valid @RequestBody OrderActionDTO input) {
        // 后端指定流转动作，忽略客户端状态。
        service.transition(input, "unapprove");
        // 事务成功后统一返回空成功结果。
        return ResponseDTO.ok();
    }

    /** 校验结案权 -> 按单据版本及前置状态执行结案，冲突回滚。 */
    @PutMapping("/close")
    @RepeatSubmit
    @SaCheckPermission(value = "order:accessoryrequisition:close", type = "admin")
    @Operation(summary = "结案辅料申购单")
    public ResponseDTO<Void> updateClose(@Valid @RequestBody OrderActionDTO input) {
        // 后端指定流转动作，忽略客户端状态。
        service.transition(input, "close");
        // 事务成功后统一返回空成功结果。
        return ResponseDTO.ok();
    }

    /** 校验反结案权 -> 按单据版本及前置状态执行反结案，冲突回滚。 */
    @PutMapping("/reopen")
    @RepeatSubmit
    @SaCheckPermission(value = "order:accessoryrequisition:reopen", type = "admin")
    @Operation(summary = "反结案辅料申购单")
    public ResponseDTO<Void> updateReopen(@Valid @RequestBody OrderActionDTO input) {
        // 后端指定流转动作，忽略客户端状态。
        service.transition(input, "reopen");
        // 事务成功后统一返回空成功结果。
        return ResponseDTO.ok();
    }

    /** 校验作废权 -> 按单据版本及前置状态执行作废，冲突回滚。 */
    @PutMapping("/cancel")
    @RepeatSubmit
    @SaCheckPermission(value = "order:accessoryrequisition:cancel", type = "admin")
    @Operation(summary = "作废辅料申购单")
    public ResponseDTO<Void> updateCancel(@Valid @RequestBody OrderActionDTO input) {
        // 后端指定流转动作，忽略客户端状态。
        service.transition(input, "cancel");
        // 事务成功后统一返回空成功结果。
        return ResponseDTO.ok();
    }

    /** 校验恢复权 -> 按单据版本及前置状态执行恢复，冲突回滚。 */
    @PutMapping("/restore")
    @RepeatSubmit
    @SaCheckPermission(value = "order:accessoryrequisition:restore", type = "admin")
    @Operation(summary = "恢复辅料申购单")
    public ResponseDTO<Void> updateRestore(@Valid @RequestBody OrderActionDTO input) {
        // 后端指定流转动作，忽略客户端状态。
        service.transition(input, "restore");
        // 事务成功后统一返回空成功结果。
        return ResponseDTO.ok();
    }

    /** 校验查询及导出权 -> 使用完整筛选范围及可见列导出申购单。 */
    @Operation(summary = "按筛选导出辅料申购单")
    @GetMapping("/exports")
    @SaCheckPermission(value = {"order:accessoryrequisition:query", "order:accessoryrequisition:export"}, type = "admin")
    public void export(@Valid @ModelAttribute TradeOrderQueryDTO query, HttpServletResponse response) throws IOException {
        // 沿用单据导出服务的字段和关联范围裁剪。
        // 在导出事务中取得同批固定行与授权动态列。
        var sheet = service.exportRows(query);
        // 开流前由公共工具再次核验固定列权限和动态列行数。
        ExcelUtil.exportExcelWithDynamicColumns(response, "辅料申购单.xlsx", TradeOrderExcelVO.class,
                sheet.rows(), TradeOrderExcelVO.columnKeys(), sheet.columns());
    }

    private final TradeOrderImporter importer;

    /** 校验导入及新增权 -> 仅输出当前可用列。 */
    @Operation(summary = "下载辅料申购单导入模板")
    @GetMapping("/import-template")
    @SaCheckPermission(value = {"order:accessoryrequisition:import", "order:accessoryrequisition:add"}, type = "admin")
    public void downloadTemplate(HttpServletResponse response) throws IOException {
        // 模板与纠错提交共用同一列定义。
        importer.downloadTemplate(response);
    }

    /** 执行流程：解析文件，整批校验并保存。 */
    @Operation(summary = "导入辅料申购单")
    @PostMapping("/imports/excel")
    @SaCheckPermission(value = {"order:accessoryrequisition:import", "order:accessoryrequisition:add"}, type = "admin")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ExcelImportResultVO<TradeOrderImportDTO>> importExcel(@RequestParam("file") MultipartFile file) {
        // 校验整批申购单后统一入库。
        return ResponseDTO.ok(importer.importExcel(file));
    }

    /** 执行流程：按原行号重新校验并保存全部修正行。 */
    @Operation(summary = "提交修正后的辅料申购单")
    @PostMapping("/imports")
    @SaCheckPermission(value = {"order:accessoryrequisition:import", "order:accessoryrequisition:add"}, type = "admin")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ExcelImportResultVO<TradeOrderImportDTO>> importRows(@RequestBody ExcelImportRequestDTO<TradeOrderImportDTO> request) {
        // 校验整批申购单后统一入库。
        return ResponseDTO.ok(importer.importRows(request));
    }

    /** 复核申购查询和日志权限 -> 仅返回当前范围内单据操作。 */
    @GetMapping("/{id}/history")
    @SaCheckPermission(value = {"order:accessoryrequisition:query","support:dataChangeLog:query"}, type = "admin")
    @Operation(summary = "查询当前单据最近一百次操作")
    public ResponseDTO<java.util.List<com.diluxue.diplus.boot.module.business.order.domain.vo.OrderHistoryVO>> queryHistory(@PathVariable Long id) {
        // 日志服务按真实单据类型校验记录。
        return ResponseDTO.ok(service.history(id));
    }

    @org.springframework.beans.factory.annotation.Autowired
    private com.diluxue.diplus.boot.module.system.design.PageWorkbook rowWorkbook;

    @GetMapping("/{id}/row-fields/export")
    @Operation(summary = "导出当前记录的明细动态列")
    @SaCheckPermission(value = {"order:accessoryrequisition:query","order:accessoryrequisition:export"},type = "admin")
    public void exportRowFields(@PathVariable Long id,@RequestParam String section,
                                jakarta.servlet.http.HttpServletResponse response) throws java.io.IOException {
        var detail=service.queryDetail(id);
        rowWorkbook.exportRows(com.diluxue.diplus.boot.module.system.design.PageModule.accessoryRequisition,section,detail,detail.getVersion(),response);
    }

    @PostMapping(value = "/{id}/row-fields/import", consumes = "multipart/form-data")
    @Operation(summary = "预览明细动态列导入，随原单保存生效")
    @SaCheckPermission(value = {"order:accessoryrequisition:query","order:accessoryrequisition:import","order:accessoryrequisition:update"},type = "admin")
    @com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog(recordResponseData=false)
    public ResponseDTO<java.util.Map<String,java.util.Map<String,java.util.List<String>>>> previewRowFields(
            @PathVariable Long id,@RequestParam String section,@RequestParam("file") org.springframework.web.multipart.MultipartFile file) {
        var detail=service.queryDetail(id);
        return ResponseDTO.ok(rowWorkbook.previewRows(com.diluxue.diplus.boot.module.system.design.PageModule.accessoryRequisition,
                section,detail,detail.getVersion(),file));
    }
}
