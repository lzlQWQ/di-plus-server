package com.diluxue.diplus.boot.module.business.supply.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
import com.diluxue.diplus.boot.module.business.supply.constant.InboundMode;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
import com.diluxue.diplus.boot.module.business.supply.domain.dto.InspectionBatchDTO;
import com.diluxue.diplus.boot.module.business.supply.domain.dto.ReservationBatchDTO;
import com.diluxue.diplus.boot.module.business.supply.domain.dto.AqlQueryDTO;
import com.diluxue.diplus.boot.module.business.supply.domain.vo.AqlVO;
import com.diluxue.diplus.boot.module.business.supply.domain.dto.DeliveryBatchDTO;
import com.diluxue.diplus.boot.module.business.supply.domain.dto.InspectionSearchDTO;
import com.diluxue.diplus.boot.module.business.supply.domain.dto.SupplyQueryDTO;
import com.diluxue.diplus.boot.module.business.supply.domain.vo.InspectionOptionVO;
import com.diluxue.diplus.boot.module.business.supply.domain.vo.InspectionLinkVO;
import com.diluxue.diplus.boot.module.business.supply.domain.vo.InspectionStatisticsVO;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.PageParam;
import org.springframework.validation.annotation.Validated;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.Map;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/** 路径枚举绑定独立字段目录，具体操作权与范围由同一服务逐项校验。 */
@RestController
@Tag(name = "供应链业务")
@RequestMapping("/admin/supply/{kind}")
@RequiredArgsConstructor
@SaCheckLogin(type = "admin")
@OperateLog(recordResponseData=false)
public class SupplyController {
    private final SupplyService service;

    /** 锁定草稿 -> 生成并保存唯一的卷匹条码。 */
    @Operation(summary = "生成送货条码")
    @PostMapping("/delivery-barcodes")
    @RepeatSubmit
    public ResponseDTO<String> createDeliveryBarcode(@PathVariable SupplyKind kind, @Valid @RequestBody DeliveryBatchDTO.Target input) {
        // 返回原送货主键，条码仍从有权详情读取。
        return ResponseDTO.ok(service.createDeliveryBarcode(kind, input));
    }

    /** 锁定原卷 -> 拆出新批次并发码，任一失败回滚。 */
    @Operation(summary = "拆分送货条码及批次")
    @PostMapping("/delivery-splits")
    @RepeatSubmit
    public ResponseDTO<String> executeSplitDelivery(@PathVariable SupplyKind kind, @Valid @RequestBody DeliveryBatchDTO.Split input) {
        // 新批次与原单共享采购额度。
        return ResponseDTO.ok(service.splitDelivery(kind, input));
    }

    /** 复核原送货单 -> 仅返回已过账的本批入库选项。 */
    @Operation(summary = "查询送货可签收入库批次")
    @GetMapping("/{id}/delivery-lots")
    public ResponseDTO<List<SupplyService.Option>> queryDeliveryLots(@PathVariable SupplyKind kind, @PathVariable Long id) {
        // 不允许按入库主键绕过送货范围。
        return ResponseDTO.ok(service.deliveryLots(kind, id));
    }

    /** 复核撤签权 -> 仅列出当前仍有效且有权操作的已签收批次。 */
    @Operation(summary = "查询送货已签收入库批次")
    @GetMapping("/{id}/delivery-signatures")
    public ResponseDTO<List<SupplyService.Option>> queryDeliverySignatures(@PathVariable SupplyKind kind, @PathVariable Long id) {
        // 撤签不需要额外授予新签收权限。
        return ResponseDTO.ok(service.signedDeliveryLots(kind, id));
    }

    /** 复核批次 -> 签收并按实际目的地生成下游草稿。 */
    @Operation(summary = "签收送货并联动调拨或代工发料")
    @PostMapping("/delivery-signatures")
    @RepeatSubmit
    public ResponseDTO<String> executeSignDelivery(@PathVariable SupplyKind kind, @Valid @RequestBody DeliveryBatchDTO.Signature input) {
        // 签收不自动审核或过账库存单。
        return ResponseDTO.ok(service.signDelivery(kind, input));
    }

    /** 核对原签收 -> 撤销未变化的下游草稿及签收。 */
    @Operation(summary = "撤销送货签收")
    @PostMapping("/delivery-cancellations")
    @RepeatSubmit
    public ResponseDTO<String> executeCancelDeliverySignature(@PathVariable SupplyKind kind, @Valid @RequestBody DeliveryBatchDTO.Cancellation input) {
        // 下游已修改则整单拒绝。
        return ResponseDTO.ok(service.cancelDeliverySignature(kind, input));
    }
    private final PageWorkbook workbook;
    private final com.diluxue.diplus.boot.module.business.supply.service.SupplyReferences references;

    /** 校验面辅料入口及逐行授权，在同一事务内保存送货批次。 */
    @Operation(summary = "按批次或卷号批量新建送货单")
    @PostMapping("/deliveries")
    @RepeatSubmit
    public ResponseDTO<List<String>> createDeliveries(@PathVariable SupplyKind kind, @RequestBody @Valid DeliveryBatchDTO request) {
        return ResponseDTO.ok(service.deliveries(kind, request));
    }

    /** 接收扫码行 -> 同一事务逐框建立采购入库草稿 -> 返回原扫码顺序的主键。 */
    @Operation(summary = "多框扫码新建采购入库草稿")
    @PostMapping("/frame-receipts")
    @RepeatSubmit
    public ResponseDTO<List<String>> createFrameReceipts(@PathVariable SupplyKind kind, @RequestBody @Valid DeliveryBatchDTO.Frames input) {
        // 每框独立占用一张合格检验单，不自动审核或过账。
        return ResponseDTO.ok(service.frameReceipts(kind, input));
    }

    /** 查询当前批量匹配的辅料抽样规则，实际保存时由服务端重新计算。 */
    @Operation(summary = "查询辅料抽样数量与判定阈值")
    @GetMapping("/aql")
    public ResponseDTO<AqlVO> queryAql(@PathVariable SupplyKind kind, @ModelAttribute @Valid AqlQueryDTO input) {
        return ResponseDTO.ok(service.aql(kind, input));
    }

    /** 按入口和统计操作权复核范围，汇总已审核检验单。 */
    @Operation(summary = "按送检日统计面辅料检验、分缸和理化结果")
    @GetMapping("/statistics")
    public ResponseDTO<List<InspectionStatisticsVO>> queryStatistics(@PathVariable SupplyKind kind,
            @ModelAttribute @Validated(PageParam.Filter.class) SupplyQueryDTO filter) {
        // 动态入口由服务层按实际单据类型校验两项操作权。
        return ResponseDTO.ok(service.statistics(kind, filter));
    }

    /** 复核检验和明细组范围，仅导出已保存项目的稳定行键和可见动态列。 */
    @GetMapping("/{id}/row-fields/export")
    @Operation(summary = "导出面辅料检验明细动态列")
    public void exportRowFields(@PathVariable SupplyKind kind, @PathVariable Long id, @RequestParam String section,
                                HttpServletResponse response) throws IOException {
        var document = service.inspectionWorkbook(kind, id, section, false);
        workbook.exportRows(PageModule.valueOf(kind.resource), section, document, document.getVersion(), response);
    }

    /** 复核可编辑草稿、页面版本和稳定行键，返回动态列补丁，最终由检验单保存。 */
    @PostMapping(value = "/{id}/row-fields/import", consumes = "multipart/form-data")
    @Operation(summary = "预览面辅料检验明细动态列")
    @RepeatSubmit
    public ResponseDTO<Map<String,Map<String,List<String>>>> previewRowFields(
            @PathVariable SupplyKind kind, @PathVariable Long id, @RequestParam String section,
            @RequestParam("file") MultipartFile file) {
        var document = service.inspectionWorkbook(kind, id, section, true);
        return ResponseDTO.ok(workbook.previewRows(PageModule.valueOf(kind.resource), section, document,
                document.getVersion(), file));
    }

    @GetMapping("/options")
    public ResponseDTO<List<com.diluxue.diplus.base.common.domain.SelectOptionVO>> queryReferences(@PathVariable SupplyKind kind) {
        return ResponseDTO.ok(references.options(kind));
    }

    /** 校验来源查询参数 -> 搜索有权物料、采购行、收货或入库批次。 */
    @Operation(summary = "按来源查询检验候选及可检余量")
    @GetMapping("/inspection-sources")
    public ResponseDTO<List<InspectionOptionVO>> queryInspectionSources(@PathVariable SupplyKind kind,
            @ModelAttribute @Valid InspectionSearchDTO filter) {
        // 类型、操作权限及范围统一由服务端按实际来源复核。
        return ResponseDTO.ok(service.inspectionSources(kind, filter));
    }

    /** 校验批量输入 -> 在同一事务逐行开单 -> 按输入顺序返回主键。 */
    @Operation(summary = "批量新建面辅料检验单或订单抵扣单")
    @PostMapping("/batches")
    @RepeatSubmit
    public ResponseDTO<List<String>> createBatch(@PathVariable SupplyKind kind, @RequestBody @Valid InspectionBatchDTO request) {
        // 任一单失败时整批回滚。
        return ResponseDTO.ok(service.batch(kind, request));
    }

    /** 同一操作和单据类别共享事务，逐单复核授权及版本。 */
    @Operation(summary = "批量审核、作废或冲销库存和在途抵扣单")
    @PostMapping("/reservation-transitions/{transition}")
    @RepeatSubmit
    public ResponseDTO<List<String>> executeReservationTransition(@PathVariable SupplyKind kind, @PathVariable String transition,
                                                            @RequestBody @Valid ReservationBatchDTO request) {
        return ResponseDTO.ok(service.transitionReservations(kind, transition, request));
    }

    /** 逐张校验检验单及来源后审核，自动转单失败时回滚整批。 */
    @Operation(summary = "批量审核面辅料检验单")
    @PostMapping("/inspection-approvals")
    @RepeatSubmit
    public ResponseDTO<List<String>> updateInspectionApproval(@PathVariable SupplyKind kind,
                                                              @RequestBody @Valid InspectionBatchDTO request) {
        return ResponseDTO.ok(service.approveInspections(kind, request));
    }

    /** 按单据主键核权 -> 查询直接关联的检验、入库和不良退货。 */
    @Operation(summary = "查询检验上下游及可转余量")
    @GetMapping("/{id}/links")
    public ResponseDTO<List<InspectionLinkVO>> queryInspectionLinks(@PathVariable SupplyKind kind, @PathVariable Long id) {
        // 只返回当前操作者实际有权追溯的上下游单据。
        return ResponseDTO.ok(service.links(kind, id));
    }

    /** 解析物料或采购行条件 -> 反查有权限的检验单。 */
    @Operation(summary = "按物料或采购明细反查检验")
    @GetMapping("/inspections")
    public ResponseDTO<List<InspectionLinkVO>> queryInspections(@PathVariable SupplyKind kind,
            @RequestParam(required = false) Long materialId, @RequestParam(required = false) Long purchaseId) {
        // 没有任何条件时拒绝全量查询。
        return ResponseDTO.ok(service.inspections(kind, materialId, purchaseId));
    }

    /** 校验分页参数 -> 依据入口按权限合并固定和动态筛选。 */
    @GetMapping("/page")
    @Operation(summary = "查询供给单据及检验来源和方式")
    public ResponseDTO<PageResult<Map<String,Object>>> queryPage(@PathVariable SupplyKind kind,
            @ModelAttribute @Valid SupplyQueryDTO filter) {
        // 档案来源主键只允许由内部引用入口传递。
        return ResponseDTO.ok(service.queryPage(kind, filter, null));
    }

    @GetMapping("/{id}")
    public ResponseDTO<Map<String,Object>> queryDetail(@PathVariable SupplyKind kind,@PathVariable Long id,
                                                       @RequestParam(defaultValue = "false") boolean print) {
        return ResponseDTO.ok(print ? service.inspectionPrint(kind, id) : service.detail(kind,id));
    }

    /** 来源按类型隔离，默认沿用合格量；例外来源由业务服务复核公司策略。 */
    @Operation(summary = "查询供货业务来源候选")
    @GetMapping("/options/{field}")
    public ResponseDTO<List<SupplyService.Option>> queryOptions(@PathVariable SupplyKind kind,@PathVariable String field,
            @RequestParam(required=false) Long parent,@RequestParam(required=false) String keyword,
            @RequestParam(required=false) Long bomId, @RequestParam(required=false) InboundMode inboundMode) {
        // 未检、红单和不合格量分别沿用原单范围，不能由前端指定来源资源名称。
        if (inboundMode != null) return ResponseDTO.ok(service.inboundOptions(kind, field, inboundMode, keyword));
        return ResponseDTO.ok(service.options(kind,field,parent,keyword,bomId));
    }

    @PostMapping
    @RepeatSubmit
    public ResponseDTO<String> createRecord(@PathVariable SupplyKind kind,@RequestBody @Valid SupplyService.Command input) {
        return ResponseDTO.ok(service.execute(kind,"add",input));
    }

    @PutMapping
    @RepeatSubmit
    public ResponseDTO<String> updateRecord(@PathVariable SupplyKind kind,@RequestBody @Valid SupplyService.Command input) {
        return ResponseDTO.ok(service.execute(kind,"update",input));
    }

    @Operation(summary = "办理供货单据状态变更")
    @PostMapping("/transitions/{transition}")
    @RepeatSubmit
    public ResponseDTO<String> executeTransition(@PathVariable SupplyKind kind,@PathVariable String transition,
            @RequestBody @Valid SupplyService.Command input) {
        if (!List.of("approve","void","disable","enable","reverse","post").contains(transition)
                && !(kind == SupplyKind.FabricQuality && "shortageCount".equals(transition))
                && !(kind == SupplyKind.Inbound && List.of("forceApprove", "financeApprove", "financeReverse").contains(transition))
                && !(kind == SupplyKind.Rate && List.of("submit", "unsubmit", "reject", "financeApprove", "financeReverse").contains(transition))
                && !(kind.inspection() && List.of("submit", "unsubmit").contains(transition)))
            throw new BusinessException(UserErrorCode.PARAM_ERROR,"不支持该状态操作");
        return ResponseDTO.ok(service.execute(kind,transition,input));
    }

    @GetMapping("/versions")
    public ResponseDTO<List<SupplyService.Option>> queryVersions(@PathVariable SupplyKind kind,@RequestParam Long styleId) {
        return ResponseDTO.ok(service.versions(kind,styleId));
    }

    @GetMapping("/{id}/snapshot")
    public ResponseDTO<List<Map<String,String>>> querySnapshot(@PathVariable SupplyKind kind,@PathVariable Long id,
            @RequestParam Long styleId,@RequestParam(required=false) Long substitute) {
        return ResponseDTO.ok(service.transfer(kind,styleId,id,substitute));
    }

    @GetMapping("/inventory")
    @Operation(summary = "按仓库及表头条件分页查询库存台账")
    public ResponseDTO<PageResult<Map<String,Object>>> queryInventory(@PathVariable SupplyKind kind,
            @RequestParam(required=false) Long id, @RequestParam(required=false) Long warehouseId,
            @ModelAttribute @Valid SupplyQueryDTO filter) {
        return ResponseDTO.ok(service.inventory(kind, id, warehouseId, filter));
    }
}
