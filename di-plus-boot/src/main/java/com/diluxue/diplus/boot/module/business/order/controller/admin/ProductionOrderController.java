package com.diluxue.diplus.boot.module.business.order.controller.admin;

import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.bind.annotation.RequestParam;
import com.diluxue.diplus.boot.module.business.order.domain.dto.ProductionAdjustmentDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.ProductionMilestonePreviewDTO;
import com.diluxue.diplus.boot.module.business.order.domain.vo.ProductionMilestonePreviewVO;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.module.support.excelimport.domain.vo.ExcelImportResultVO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.TradeOrderImportDTO;
import com.diluxue.diplus.boot.module.business.order.service.TradeOrderImporter;
import com.diluxue.diplus.boot.module.business.order.service.ProductionBomImporter;
import com.diluxue.diplus.boot.module.business.order.domain.dto.ProductionBomImportDTO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import com.diluxue.diplus.boot.module.business.order.domain.vo.TradeOrderExcelVO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.OrderActionDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.ProductionReleaseDTO;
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
import com.diluxue.diplus.boot.module.business.order.service.FinishedHoldService;
import com.diluxue.diplus.boot.module.business.order.domain.dto.FinishedHoldAddDTO;
import com.diluxue.diplus.boot.module.business.order.domain.vo.FinishedHoldVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import com.diluxue.diplus.boot.module.business.order.domain.vo.AdjustmentHistoryVO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.query.AdjustmentHistoryQueryDTO;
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
     * 独立制单。仅接受新单正文，按生产订单字段权限校验，联动审批失败则全部撤销。
     * @param input 客户、外部单号及单款生产配码
     * @return 新生产订单主键
     */
    @PostMapping("/mps")
    @RepeatSubmit
    @SaCheckPermission(value = {"mps:order:reverseOrder", "mps:order:query", "mps:order:add", "mps:order:transfer",
            "mps:order:approve", "order:productionorder:query", "order:productionorder:add", "order:productionorder:transfer",
            "order:productionorder:approve", "customer:archive:query", "product:item:query"}, type = "admin")
    @Operation(summary = "独立制单并生成已审生产订单")
    public ResponseDTO<String> createWithMps(@Valid @RequestBody TradeOrderAddDTO input) {
        return ResponseDTO.ok(service.createWithMps(input));
    }
    private final FinishedHoldService finishedHolds;

    /** 已按原订单及批次授权裁剪的有效成品预留。 */
    @GetMapping("/{id}/finished-holds")
    @SaCheckPermission(value = {"order:productionorder:query", "stock:finished:query"}, type = "admin")
    @Operation(summary = "查询生产订单成品预留")
    public ResponseDTO<java.util.List<FinishedHoldVO>> queryFinishedHolds(@PathVariable Long id) {
        return ResponseDTO.ok(finishedHolds.queryList(id));
    }

    /** 候选批次限于生产订单配码和当前仓库。 */
    @GetMapping("/{id}/finished-lots")
    @SaCheckPermission(value = {"order:productionorder:query", "stock:finished:query", "order:productionorder:holdFinished"}, type = "admin")
    @Operation(summary = "查询订单可预留成品批次")
    public ResponseDTO<java.util.List<FinishedHoldVO>> queryFinishedLots(@PathVariable Long id,
            @RequestParam Long lineId, @RequestParam Long warehouseId) {
        return ResponseDTO.ok(finishedHolds.candidates(id, lineId, warehouseId));
    }

    /** 预留批次，沿用订单版本。 */
    @PostMapping("/finished-holds")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:productionorder:query", "stock:finished:query", "order:productionorder:holdFinished"}, type = "admin")
    @Operation(summary = "生产订单预留成品")
    public ResponseDTO<Void> createFinishedHold(@Valid @RequestBody FinishedHoldAddDTO input) {
        finishedHolds.create(input);
        return ResponseDTO.ok();
    }

    /** 释放不会增加账面库存。 */
    @PutMapping("/finished-holds/releases")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:productionorder:query", "stock:finished:query", "order:productionorder:releaseFinished"}, type = "admin")
    @Operation(summary = "生产订单释放成品预留")
    public ResponseDTO<Void> executeReleaseFinishedHold(@Valid @RequestBody FinishedHoldAddDTO.Release input) {
        finishedHolds.release(input);
        return ResponseDTO.ok();
    }

    /**
     * 调整已审订单用料。复核版本及分区状态，再更新受影响制单。
     * @param input 单耗和损耗变化行
     * @return 实际刷新的制单数
     */
    @PutMapping("/bom/adjustments")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:productionorder:query", "order:productionorder:update",
            "order:productionorder:adjustBom", "order:productionorder:refreshBom", "mps:order:query",
            "mps:order:update", "mps:order:refreshBom", "product:item:query"}, type = "admin")
    @Operation(summary = "调整订单用料并刷新制单")
    public ResponseDTO<Integer> updateBom(@Valid @RequestBody ProductionAdjustmentDTO.Bom input) {
        return ResponseDTO.ok(service.adjustBom(input));
    }

    /**
     * 按当前订单逐张检查制单用料，仅更新变化的草稿。
     * @param input 生产订单及当前版本
     * @return 实际刷新的制单数
     */
    @PutMapping("/bom/snapshots")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:productionorder:query", "order:productionorder:refreshBom",
            "mps:order:query", "mps:order:update", "mps:order:refreshBom", "product:item:query"}, type = "admin")
    @Operation(summary = "刷新制单用料")
    public ResponseDTO<Integer> updateBomSnapshots(@Valid @RequestBody OrderActionDTO input) {
        return ResponseDTO.ok(service.refreshBom(input));
    }

    /** 提交生产订单。 */
    @PutMapping("/reviews/submit")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:productionorder:query", "order:productionorder:submit"}, type = "admin")
    @Operation(summary = "提交生产订单")
    public ResponseDTO<Void> updateSubmit(@Valid @RequestBody OrderActionDTO input) {
        service.reviewProduction(input, "submit");
        return ResponseDTO.ok();
    }

    /** 撤回生产订单。 */
    @PutMapping("/reviews/withdraw")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:productionorder:query", "order:productionorder:withdraw"}, type = "admin")
    @Operation(summary = "撤回生产订单")
    public ResponseDTO<Void> updateWithdraw(@Valid @RequestBody OrderActionDTO input) {
        service.reviewProduction(input, "withdraw");
        return ResponseDTO.ok();
    }

    /** 下发生产订单。 */
    @PutMapping("/reviews/release")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:productionorder:query", "order:productionorder:release"}, type = "admin")
    @Operation(summary = "下发生产订单，可同批下发最多 50 张")
    public ResponseDTO<Void> updateRelease(@Valid @RequestBody ProductionReleaseDTO input) {
        service.releaseProduction(input);
        return ResponseDTO.ok();
    }

    /** 撤回下发。 */
    @PutMapping("/reviews/recall")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:productionorder:query", "order:productionorder:recall"}, type = "admin")
    @Operation(summary = "撤回下发")
    public ResponseDTO<Void> updateRecall(@Valid @RequestBody OrderActionDTO input) {
        service.reviewProduction(input, "recall");
        return ResponseDTO.ok();
    }

    /** 审核款色。 */
    @PutMapping("/reviews/approveColors")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:productionorder:query", "order:productionorder:approveColors"}, type = "admin")
    @Operation(summary = "审核款色")
    public ResponseDTO<Void> updateApproveColors(@Valid @RequestBody OrderActionDTO input) {
        service.reviewProduction(input, "approveColors");
        return ResponseDTO.ok();
    }

    /** 撤审款色。 */
    @PutMapping("/reviews/unapproveColors")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:productionorder:query", "order:productionorder:unapproveColors"}, type = "admin")
    @Operation(summary = "撤审款色")
    public ResponseDTO<Void> updateUnapproveColors(@Valid @RequestBody OrderActionDTO input) {
        service.reviewProduction(input, "unapproveColors");
        return ResponseDTO.ok();
    }

    /** 审核箱规配比。 */
    @PutMapping("/reviews/approvePacking")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:productionorder:query", "order:productionorder:approvePacking"}, type = "admin")
    @Operation(summary = "审核箱规配比")
    public ResponseDTO<Void> updateApprovePacking(@Valid @RequestBody OrderActionDTO input) {
        service.reviewProduction(input, "approvePacking");
        return ResponseDTO.ok();
    }

    /** 撤审箱规配比。 */
    @PutMapping("/reviews/unapprovePacking")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:productionorder:query", "order:productionorder:unapprovePacking"}, type = "admin")
    @Operation(summary = "撤审箱规配比")
    public ResponseDTO<Void> updateUnapprovePacking(@Valid @RequestBody OrderActionDTO input) {
        service.reviewProduction(input, "unapprovePacking");
        return ResponseDTO.ok();
    }

    /** 审核工时。 */
    @PutMapping("/reviews/approveHours")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:productionorder:query", "order:productionorder:approveHours"}, type = "admin")
    @Operation(summary = "审核工时")
    public ResponseDTO<Void> updateApproveHours(@Valid @RequestBody OrderActionDTO input) {
        service.reviewProduction(input, "approveHours");
        return ResponseDTO.ok();
    }

    /** 撤审工时。 */
    @PutMapping("/reviews/unapproveHours")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:productionorder:query", "order:productionorder:unapproveHours"}, type = "admin")
    @Operation(summary = "撤审工时")
    public ResponseDTO<Void> updateUnapproveHours(@Valid @RequestBody OrderActionDTO input) {
        service.reviewProduction(input, "unapproveHours");
        return ResponseDTO.ok();
    }

    /** 审核生产说明。 */
    @PutMapping("/reviews/approveInstructions")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:productionorder:query", "order:productionorder:approveInstructions"}, type = "admin")
    @Operation(summary = "审核生产说明")
    public ResponseDTO<Void> updateApproveInstructions(@Valid @RequestBody OrderActionDTO input) {
        service.reviewProduction(input, "approveInstructions");
        return ResponseDTO.ok();
    }

    /** 撤审生产说明。 */
    @PutMapping("/reviews/unapproveInstructions")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:productionorder:query", "order:productionorder:unapproveInstructions"}, type = "admin")
    @Operation(summary = "撤审生产说明")
    public ResponseDTO<Void> updateUnapproveInstructions(@Valid @RequestBody OrderActionDTO input) {
        service.reviewProduction(input, "unapproveInstructions");
        return ResponseDTO.ok();
    }

    /** 审核面料用料。 */
    @PutMapping("/reviews/approveFabric")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:productionorder:query", "order:productionorder:approveFabric"}, type = "admin")
    @Operation(summary = "审核面料用料")
    public ResponseDTO<Void> updateApproveFabric(@Valid @RequestBody OrderActionDTO input) {
        service.reviewProduction(input, "approveFabric");
        return ResponseDTO.ok();
    }

    /** 撤审面料用料。 */
    @PutMapping("/reviews/unapproveFabric")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:productionorder:query", "order:productionorder:unapproveFabric"}, type = "admin")
    @Operation(summary = "撤审面料用料")
    public ResponseDTO<Void> updateUnapproveFabric(@Valid @RequestBody OrderActionDTO input) {
        service.reviewProduction(input, "unapproveFabric");
        return ResponseDTO.ok();
    }

    /** 审核辅料用料。 */
    @PutMapping("/reviews/approveAccessory")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:productionorder:query", "order:productionorder:approveAccessory"}, type = "admin")
    @Operation(summary = "审核辅料用料")
    public ResponseDTO<Void> updateApproveAccessory(@Valid @RequestBody OrderActionDTO input) {
        service.reviewProduction(input, "approveAccessory");
        return ResponseDTO.ok();
    }

    /** 撤审辅料用料。 */
    @PutMapping("/reviews/unapproveAccessory")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:productionorder:query", "order:productionorder:unapproveAccessory"}, type = "admin")
    @Operation(summary = "撤审辅料用料")
    public ResponseDTO<Void> updateUnapproveAccessory(@Valid @RequestBody OrderActionDTO input) {
        service.reviewProduction(input, "unapproveAccessory");
        return ResponseDTO.ok();
    }

    /** 模拟下载仅从本地有权使用的已审订单生成预览。 */
    @GetMapping("/sandbox-source/{id}")
    @SaCheckPermission(value = {"order:productionorder:query", "order:productionorder:import",
            "order:productionorder:add", "order:productionorder:sandboxImport"}, type = "admin")
    @Operation(summary = "模拟 ERP 生产订单下载")
    public ResponseDTO<TradeOrderVO> querySandboxSource(@PathVariable Long id) {
        return ResponseDTO.ok(service.productionSandbox(id));
    }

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
    @Operation(summary = "新增生产订单", description = "先选择一个款号，多行共用同一 itemId。itemVersion 取选款时的款号版本。")
    public ResponseDTO<String> create(@Valid @RequestBody TradeOrderAddDTO input) {
        // 手工制单与来源转产分开识别，不接受由客户端指定来源模式。
        return ResponseDTO.ok(service.createManualProduction(input));
    }

    /**
     * 执行流程：核对双端操作权和新增字段 -> 锁定样单 -> 保存生产订单并建立唯一占用。
     * @param sampleOrderId 已审样品订单主键
     * @param sampleOrderVersion 预览时版本
     * @param sampleSections 可选的整组技术资料，productionBom 和 measurements 以英文逗号分隔
     * @param input 生产订单新增正文，件数按实际生产批量填写
     * @return 生产订单主键
     */
    @PostMapping("/sample-transfers")
    @RepeatSubmit
    @SaCheckPermission(value = {"sample:order:query", "sample:order:transferProduction",
            "order:productionorder:query", "order:productionorder:add"}, type = "admin")
    @Operation(summary = "按已审样品订单创建生产订单草稿", description = "可按 sampleSections 选用已审样单的订单用料和分码尺寸，未传沿用普通转产。")
    public ResponseDTO<String> createFromSample(@RequestParam @Positive Long sampleOrderId,
                                                 @RequestParam @PositiveOrZero Integer sampleOrderVersion,
                                                 @RequestParam(required = false) @Size(max = 40) String sampleSections,
                                                 @Valid @RequestBody TradeOrderAddDTO input) {
        // 将来源与预览版本作为定位参数，沿用新增正文原有的字段过滤及必填检查。
        return ResponseDTO.ok(service.createFromSample(sampleOrderId, sampleOrderVersion, input, sampleSections));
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
    @Operation(summary = "编辑生产订单", description = "订单 version 必填。新增配码或更换款色码时可传当前款号的 itemVersion。")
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
        // 在导出事务中取得同批固定行与授权动态列。
        var sheet = service.exportRows(query);
        // 开流前由公共工具再次核验固定列权限和动态列行数。
        ExcelUtil.exportExcelWithDynamicColumns(response, "生产订单.xlsx", TradeOrderExcelVO.class,
                sheet.rows(), TradeOrderExcelVO.columnKeys(), sheet.columns());
    }

    private final TradeOrderImporter importer;
    @jakarta.annotation.Resource
    private ProductionBomImporter bomImporter;

    /** 打印与预览都重新读取授权的生产订单，复核范围和导出权限。 */
    @GetMapping("/{id}/print")
    @SaCheckPermission(value = {"order:productionorder:query", "order:productionorder:export"}, type = "admin")
    @Operation(summary = "预览生产订单打印内容")
    public ResponseDTO<TradeOrderVO> queryPrint(@PathVariable Long id) {
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /** 单独下载订单 BOM 模板，列按可见和新增权限生成。 */
    @GetMapping("/bom/import-template")
    @SaCheckPermission(value = {"order:productionorder:query", "order:productionorder:update",
            "order:productionorder:import", "product:item:query"}, type = "admin")
    @Operation(summary = "下载生产订单 BOM 导入模板")
    public void downloadBomTemplate(HttpServletResponse response) throws IOException {
        bomImporter.downloadTemplate(response);
    }

    /** 验证来源和原单版本后整批追加，任何一行失败都不改变草稿。 */
    @PostMapping("/bom/imports/excel")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:productionorder:query", "order:productionorder:update",
            "order:productionorder:import", "product:item:query"}, type = "admin")
    @Operation(summary = "导入生产订单 BOM")
    public ResponseDTO<ExcelImportResultVO<ProductionBomImportDTO>> importBomExcel(@RequestParam("file") MultipartFile file) {
        return ResponseDTO.ok(bomImporter.importExcel(file));
    }

    /** 整批重验修正行，与文件导入走同一套事务及校验。 */
    @PostMapping("/bom/imports")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    @SaCheckPermission(value = {"order:productionorder:query", "order:productionorder:update",
            "order:productionorder:import", "product:item:query"}, type = "admin")
    @Operation(summary = "提交修正后的生产订单 BOM")
    public ResponseDTO<ExcelImportResultVO<ProductionBomImportDTO>> importBomRows(@RequestBody ExcelImportRequestDTO<ProductionBomImportDTO> request) {
        return ResponseDTO.ok(bomImporter.importRows(request));
    }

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
    public ResponseDTO<TradeOrderVO> querySnapshots(@RequestParam Long itemId, @RequestParam(required = false) Long childItemId) {
        // 指定子款时只预填这一组成的用料，不覆盖整套尺寸。
        return ResponseDTO.ok(service.productionSnapshots(itemId, childItemId));
    }

    /** 只读同款生产订单快照，转入的草稿仍由整单保存复核。 */
    @GetMapping("/snapshots/same-style")
    @SaCheckPermission(value = {"order:productionorder:query", "order:productionorder:transfer", "product:item:query"}, type = "admin")
    @Operation(summary = "按同款生产单带入用料与尺寸")
    public ResponseDTO<TradeOrderVO> querySameStyle(@RequestParam String orderNo, @RequestParam Long itemId) {
        return ResponseDTO.ok(service.sameStyle(orderNo, itemId));
    }

    /**
     * 按订单交期与所选生产周期预览生产订单周期节点计划日期（不写库、不发号）。
     *
     * 执行流程：步骤一 -> 校验按交期排节点操作权限及基础参数约束 ->
     * 步骤二 -> 委托领域服务完成来源完整范围校验、人工差异合并与计划日试算，返回统一响应。
     *
     * @param input 未落库单头日期草稿、所选生产周期主键及人工节点差异
     * @return 包含新增、更新、保留分组及版本依据的试算结果
     */
    @PostMapping("/milestone-preview")
    @SaCheckPermission(value = "order:productionorder:milestonePreview", type = "admin")
    @Operation(summary = "按交期预览生产订单周期节点")
    public ResponseDTO<ProductionMilestonePreviewVO> previewMilestones(@Valid @RequestBody ProductionMilestonePreviewDTO input) {
        // 试算预览为只读接口不写库，所有权限、状态、来源范围与日期计算由服务层统一执行
        return ResponseDTO.ok(service.previewMilestones(input));
    }

    @GetMapping("/{id}/history")
    @SaCheckPermission(value = {"order:productionorder:query","support:dataChangeLog:query"}, type = "admin")
    @Operation(summary = "查询当前单据最近一百次操作")
    public ResponseDTO<java.util.List<com.diluxue.diplus.boot.module.business.order.domain.vo.OrderHistoryVO>> queryHistory(@PathVariable Long id) {
        return ResponseDTO.ok(service.history(id));
    }

    /**
     * 查询生产订单逐行调整历史。
     * 执行流程：校验查询权限 -> 绑定表头与分页条件 -> 返回授权范围内的历史。
     * @param id 生产订单主键
     * @param query 表头与分页条件
     * @return 调整轨迹分页结果
     */
    @GetMapping("/{id}/adjustments/history")
    @SaCheckPermission(value = {"order:productionorder:query", "support:dataChangeLog:query"}, type = "admin")
    @Operation(summary = "分页查询生产订单 PO 调整轨迹")
    public ResponseDTO<PageResult<AdjustmentHistoryVO>> queryAdjustmentHistory(
            @PathVariable Long id, @Valid @ModelAttribute AdjustmentHistoryQueryDTO query) {
        // 保留筛选和排序条件，由服务层统一校验单据与列权限。
        return ResponseDTO.ok(service.adjustmentHistory(id, query));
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
