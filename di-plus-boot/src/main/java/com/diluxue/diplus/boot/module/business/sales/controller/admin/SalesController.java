package com.diluxue.diplus.boot.module.business.sales.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.sales.domain.dto.SalesUpdateDTO;
import com.diluxue.diplus.boot.module.business.sales.domain.dto.SalesQueryDTO;
import com.diluxue.diplus.boot.module.business.sales.domain.dto.SalesCorrectionDTO;
import com.diluxue.diplus.boot.module.business.sales.domain.vo.SalesClosingTransferVO;
import com.diluxue.diplus.boot.module.business.sales.domain.vo.SalesProductionVO;
import com.diluxue.diplus.boot.module.business.sales.service.SalesAutomation;
import com.diluxue.diplus.boot.module.business.sales.domain.vo.SalesVO;
import com.diluxue.diplus.boot.module.business.sales.service.SalesService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/** 销售订单及可配货明细。无审批或转单权限时拒绝相应专用操作。 */
@RestController
@RequestMapping("/admin/sales/order")
@RequiredArgsConstructor
@SaCheckLogin(type = "admin")
@Tag(name = "销售订单")
@OperateLog(recordResponseData = false)
public class SalesController {
    private final SalesService service;
    private final SalesAutomation automation;

    /** 只读查询，登录会话与开放应用均受单据和字段范围裁剪。 */
    @GetMapping("/page")
    @Operation(summary = "查询销售订单列表")
    public ResponseDTO<SalesVO.Listing> queryPage(@ModelAttribute @Valid SalesQueryDTO query) {
        return ResponseDTO.ok(service.page(query));
    }

    /** 按销售订单主键返回可见头行。 */
    @GetMapping("/{id}")
    @Operation(summary = "查询销售订单详情")
    public ResponseDTO<SalesVO> queryDetail(@PathVariable Long id) {
        return ResponseDTO.ok(new SalesVO(service.detail(id)));
    }

    /** 实时查询客户、货品规格。 */
    @GetMapping("/{field}/options")
    @Operation(summary = "查询销售订单关联候选")
    public ResponseDTO<List<Map<String,Object>>> queryOptions(@PathVariable String field,
        @RequestParam(required=false) String keyword, @RequestParam(required=false) Long id) {
        return ResponseDTO.ok(service.options(field,keyword,id));
    }

    /** 变更记录不含价格及客户原文。 */
    @GetMapping("/{id}/history")
    @Operation(summary = "查询销售订单变更记录")
    public ResponseDTO<List<SalesVO.History>> queryHistory(@PathVariable Long id) {
        return ResponseDTO.ok(service.history(id));
    }

    /** 只提供当前可用的来源行，不产生库存或销售占用。 */
    @GetMapping("/{id}/quotas")
    @Operation(summary = "查询销售订单可配货行")
    public ResponseDTO<List<Map<String,Object>>> queryQuotas(@PathVariable Long id) {
        return ResponseDTO.ok(service.quotas(id));
    }

    /** 新建销售草稿。 */
    @PostMapping
    @RepeatSubmit
    @Operation(summary = "新建销售订单")
    public ResponseDTO<String> createRecord(@Valid @RequestBody SalesUpdateDTO input) {
        return ResponseDTO.ok(service.save(input,true));
    }

    /** 版本校验后仅合并显式提交的字段。 */
    @PutMapping
    @RepeatSubmit
    @Operation(summary = "修改销售订单")
    public ResponseDTO<String> updateRecord(@Valid @RequestBody SalesUpdateDTO input) {
        return ResponseDTO.ok(service.save(input,false));
    }

    /** 验证销售单及生产单双边权限 -> 返回可追溯的生产订单。 */
    @GetMapping("/{id}/production")
    @Operation(summary = "查询销售订单关联的生产订单")
    public ResponseDTO<List<SalesProductionVO>> queryProduction(@PathVariable Long id) {
        return ResponseDTO.ok(automation.trace(id));
    }

    /** 审核后仅允许专门授权的调量或调价，联动失败整单回滚。 */
    @PutMapping("/adjust")
    @RepeatSubmit
    @Operation(summary = "调整已审核销售订单数量或价格")
    public ResponseDTO<String> updateApprovedRecord(@Valid @RequestBody SalesCorrectionDTO input) {
        return ResponseDTO.ok(service.adjust(input));
    }

    /** 按款审核销售订单，提交同单行键与当前单头版本。 */
    @PostMapping("/approveStyle")
    @RepeatSubmit
    @Operation(summary = "按款审核销售订单")
    public ResponseDTO<String> executeApproveStyle(@Valid @RequestBody SalesUpdateDTO.Selection input) {
        // 统一校验来源、动作权限、记录范围及状态。
        return ResponseDTO.ok(service.review("approveStyle", input));
    }

    /** 按款撤审销售订单，提交同单行键与当前单头版本。 */
    @PostMapping("/unapproveStyle")
    @RepeatSubmit
    @Operation(summary = "按款撤审销售订单")
    public ResponseDTO<String> executeUnapproveStyle(@Valid @RequestBody SalesUpdateDTO.Selection input) {
        // 统一校验来源、动作权限、记录范围及状态。
        return ResponseDTO.ok(service.review("unapproveStyle", input));
    }

    /** 关闭销售订单明细，提交同单行键与当前单头版本。 */
    @PostMapping("/closeLine")
    @RepeatSubmit
    @Operation(summary = "关闭销售订单明细")
    public ResponseDTO<String> executeCloseLine(@Valid @RequestBody SalesUpdateDTO.Selection input) {
        // 统一校验来源、动作权限、记录范围及状态。
        return ResponseDTO.ok(service.review("closeLine", input));
    }

    /** 恢复销售订单明细，提交同单行键与当前单头版本。 */
    @PostMapping("/reopenLine")
    @RepeatSubmit
    @Operation(summary = "恢复销售订单明细")
    public ResponseDTO<String> executeReopenLine(@Valid @RequestBody SalesUpdateDTO.Selection input) {
        // 统一校验来源、动作权限、记录范围及状态。
        return ResponseDTO.ok(service.review("reopenLine", input));
    }

    /** 按款财审销售订单，提交同单行键与当前单头版本。 */
    @PostMapping("/financeStyle")
    @RepeatSubmit
    @Operation(summary = "按款财审销售订单")
    public ResponseDTO<String> executeFinanceStyle(@Valid @RequestBody SalesUpdateDTO.Selection input) {
        // 同时要求财审与按款财审权限。
        return ResponseDTO.ok(service.review("financeStyle", input));
    }

    /** 按款撤销财审，其他款的财审结果不受影响。 */
    @PostMapping("/unfinanceStyle")
    @RepeatSubmit
    @Operation(summary = "按款撤销销售订单财审")
    public ResponseDTO<String> executeUnfinanceStyle(@Valid @RequestBody SalesUpdateDTO.Selection input) {
        // 原单仍保持已审核，不能绕过独立反审。
        return ResponseDTO.ok(service.review("unfinanceStyle", input));
    }

    /** 按销售行记录的本次结案关联查询，不接受外部调拨或配货键。 */
    @GetMapping("/{id}/closing-transfers")
    @Operation(summary = "查询销售明细结案调拨")
    public ResponseDTO<List<SalesClosingTransferVO>> queryClosingTransfers(@PathVariable Long id) {
        return ResponseDTO.ok(automation.closingTransfers(id));
    }

    /** 销售来源与库存来源逐级复核后查询交付进度。 */
    @GetMapping("/{id}/delivery")
    @Operation(summary = "查询销售订单交付进度")
    public ResponseDTO<List<Map<String, Object>>> queryDelivery(@PathVariable Long id) {
        return ResponseDTO.ok(automation.delivery(id));
    }

    /** 独立手工转生产动作，源单与目标单据同一事务提交。 */
    @PostMapping("/produce")
    @RepeatSubmit
    @Operation(summary = "销售订单手工转生产")
    public ResponseDTO<String> executeProduce(@Valid @RequestBody SalesUpdateDTO.Transition input) {
        return ResponseDTO.ok(service.produce(input));
    }

    /** 勾选同单销售行，按已审核款号分别创建生产草稿。 */
    @PostMapping("/style-productions")
    @SaCheckPermission(value = "sales:order:produce", type = "admin")
    @RepeatSubmit
    @Operation(summary = "按已审核款号转生产订单")
    public ResponseDTO<String> executeStyleProductions(@Valid @RequestBody SalesUpdateDTO.Selection input) {
        // 只传原始行键，实际款及目标生产明细在服务端按锁内资料确定。
        return ResponseDTO.ok(service.produceStyles(input));
    }

    /** 按已审销售各行的整件数量预发件码。 */
    @PostMapping("/issue-codes")
    @SaCheckPermission(value = "sales:order:issueCodes", type = "admin")
    @RepeatSubmit
    @Operation(summary = "订单预发件码")
    public ResponseDTO<String> executeIssueCodes(@Valid @RequestBody SalesUpdateDTO.Transition input) {
        return ResponseDTO.ok(service.changeCodes(input, true));
    }

    /** 仅作废未领用的预发件码，已装箱件码保留原计划。 */
    @PostMapping("/discard-codes")
    @SaCheckPermission(value = "sales:order:discardCodes", type = "admin")
    @RepeatSubmit
    @Operation(summary = "作废待装件码")
    public ResponseDTO<String> executeDiscardCodes(@Valid @RequestBody SalesUpdateDTO.Transition input) {
        return ResponseDTO.ok(service.changeCodes(input, false));
    }

    /** 复核原订单和规格权限后返回尚未领用的件码。 */
    @GetMapping("/{id}/piece-codes")
    @SaCheckPermission(value = "sales:order:previewCodes", type = "admin")
    @Operation(summary = "预览待装件码")
    public ResponseDTO<List<SalesVO.PieceCode>> queryPieceCodes(@PathVariable Long id) {
        return ResponseDTO.ok(service.pieceCodes(id));
    }

    /** 专用动作只提交单据键与版本。 */
    @PostMapping("/transitions/{transition}")
    @RepeatSubmit
    @Operation(summary = "流转销售订单")
    public ResponseDTO<String> executeTransition(@PathVariable String transition,
        @Valid @RequestBody SalesUpdateDTO.Transition input) {
        return ResponseDTO.ok(service.transition(transition,input));
    }
}
