package com.diluxue.diplus.boot.module.business.product.item.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemTechUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemTechReviewDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemTechVO;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemTechService;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.util.List;
import org.springframework.util.StringUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/** 款号技术明细，已保存的款号可分组维护，各组有独立的并发版本。 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/admin/product/item")
@Tag(name = "款号档案")
public class ProductItemTechController {

    private final ProductItemTechService service;
    private final PageDesignService pageDesign;

    /** 查看跨款模板。校验两个款号标识 -> 服务层复核来源、目标权限与审核状态 -> 返回可带入的箱规草稿。 */
    @GetMapping("/{itemId}/tech/box/templates")
    @SaCheckPermission(value = {"product:item:query", "product:item:techQuery", "product:item:update",
            "product:item:techSave", "product:item:boxCopy"}, type = "admin")
    @Operation(summary = "选择其他款已审包装模板",
            description = "itemId 为目标款号，sourceItemId 为来源。按 schemeName 选择行，另行保存至目标款号。来源行主键、动态值和审核状态不复制。")
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ProductItemTechVO> queryTemplates(@PathVariable @Positive Long itemId,
                                                        @RequestParam @Positive Long sourceItemId) {
        return ResponseDTO.ok(service.queryTemplates(itemId, sourceItemId));
    }

    /** 获取单组已授权行，不将价格或文件详情记入操作日志。 */
    @GetMapping("/{itemId}/tech/{group}")
    @SaCheckPermission(value = {"product:item:query", "product:item:techQuery"}, type = "admin")
    @Operation(summary = "查看款号分组技术资料", description = "group 依次为 consumption、pack、standard、customs、paper、pattern、customer、wash、fee、grade、fitting、fill 或 box。返回本组 version 和 rows。")
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ProductItemTechVO> queryDetail(@PathVariable @Positive Long itemId, @PathVariable String group) {
        return ResponseDTO.ok(service.queryDetail(itemId, group));
    }

    /** 整组保存后返回本组最新明细和版本。 */
    @PutMapping("/{itemId}/tech/{group}")
    @SaCheckPermission(value = {"product:item:query", "product:item:techQuery", "product:item:update", "product:item:techSave"}, type = "admin")
    @Operation(summary = "保存款号分组技术资料",
            description = "按 consumption、pack、standard、customs、paper、pattern、customer、wash、fee、grade、fitting、fill、box 独立整组保存。提交 version 和 rows。已有行须携带原 id，缺行视作删除，缺字段保留，clearFields 显式清空。standard 子包装另传本套装组成行 packPartId，同分类和款色须有主行，已保存行不能改挂。")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ProductItemTechVO> update(@PathVariable @Positive Long itemId, @PathVariable String group,
                                                @Valid @RequestBody ProductItemTechUpdateDTO input) {
        var result = service.update(itemId, group, input);
        pageDesign.notifySuccess("productItem", "tech" + StringUtils.capitalize(group), List.of(itemId));
        return ResponseDTO.ok(result);
    }

    private ResponseDTO<ProductItemTechVO> review(Long itemId, String group, ProductItemTechReviewDTO input, boolean approve) {
        var result = service.review(itemId, group, input.getVersion(), approve);
        pageDesign.notifySuccess("productItem", "tech" + StringUtils.capitalize(group)
                + (approve ? "Approve" : "Revoke"), List.of(itemId));
        return ResponseDTO.ok(result);
    }

    /** 审核款号纸样。校验版本 -> 校验同款引用和审核状态 -> 更新分组及通知。 */
    @PostMapping("/{itemId}/tech/paper/approve")
    @SaCheckPermission(value = {"product:item:query", "product:item:techQuery", "product:item:paperApprove"}, type = "admin")
    @Operation(summary = "审核款号纸样", description = "提交已保存分组的 version，返回最新分组、审核状态及版本。")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ProductItemTechVO> executePaperApproval(@PathVariable @Positive Long itemId,
                                                @Valid @RequestBody ProductItemTechReviewDTO input) {
        // 复用分组审核事务和按钮通知。
        return review(itemId, "paper", input, true);
    }

    /** 撤审款号纸样。校验版本 -> 校验同款引用和审核状态 -> 更新分组及通知。 */
    @PostMapping("/{itemId}/tech/paper/revoke")
    @SaCheckPermission(value = {"product:item:query", "product:item:techQuery", "product:item:paperRevoke"}, type = "admin")
    @Operation(summary = "撤审款号纸样", description = "提交已保存分组的 version，返回最新分组、审核状态及版本。")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ProductItemTechVO> executePaperRevocation(@PathVariable @Positive Long itemId,
                                                @Valid @RequestBody ProductItemTechReviewDTO input) {
        // 复用分组审核事务和按钮通知。
        return review(itemId, "paper", input, false);
    }

    /** 审核款号包装，不修改其他分组或未提交的款号资料。 */
    @PostMapping("/{itemId}/tech/pack/approve")
    @SaCheckPermission(value = {"product:item:query", "product:item:techQuery", "product:item:packApprove"}, type = "admin")
    @Operation(summary = "审核款号包装", description = "提交已保存分组的 version，返回最新分组、审核状态及版本。")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ProductItemTechVO> executePackApproval(@PathVariable @Positive Long itemId,
                                                @Valid @RequestBody ProductItemTechReviewDTO input) {
        return review(itemId, "pack", input, true);
    }

    /** 撤审款号包装，不修改其他分组或未提交的款号资料。 */
    @PostMapping("/{itemId}/tech/pack/revoke")
    @SaCheckPermission(value = {"product:item:query", "product:item:techQuery", "product:item:packRevoke"}, type = "admin")
    @Operation(summary = "撤审款号包装", description = "提交已保存分组的 version，返回最新分组、审核状态及版本。")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ProductItemTechVO> executePackRevocation(@PathVariable @Positive Long itemId,
                                                @Valid @RequestBody ProductItemTechReviewDTO input) {
        return review(itemId, "pack", input, false);
    }

    /** 审核款号其他费用，不修改其他分组或未提交的款号资料。 */
    @PostMapping("/{itemId}/tech/fee/approve")
    @SaCheckPermission(value = {"product:item:query", "product:item:techQuery", "product:item:feeApprove"}, type = "admin")
    @Operation(summary = "审核款号其他费用", description = "提交已保存分组的 version，返回最新分组、审核状态及版本。")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ProductItemTechVO> executeFeeApproval(@PathVariable @Positive Long itemId,
                                                @Valid @RequestBody ProductItemTechReviewDTO input) {
        return review(itemId, "fee", input, true);
    }

    /** 撤审款号其他费用，不修改其他分组或未提交的款号资料。 */
    @PostMapping("/{itemId}/tech/fee/revoke")
    @SaCheckPermission(value = {"product:item:query", "product:item:techQuery", "product:item:feeRevoke"}, type = "admin")
    @Operation(summary = "撤审款号其他费用", description = "提交已保存分组的 version，返回最新分组、审核状态及版本。")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ProductItemTechVO> executeFeeRevocation(@PathVariable @Positive Long itemId,
                                                @Valid @RequestBody ProductItemTechReviewDTO input) {
        return review(itemId, "fee", input, false);
    }

    /** 审核客户尺寸。校验款号和已保存版本 -> 按本组独立授权变更审核状态 -> 返回最新版本及授权行。 */
    @PostMapping("/{itemId}/tech/customer/approve")
    @SaCheckPermission(value = {"product:item:query", "product:item:techQuery", "product:item:customerApprove"}, type = "admin")
    @Operation(summary = "审核款号客户尺寸", description = "提交已保存的客户尺寸分组 version，返回最新分组、审核状态及版本。")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ProductItemTechVO> executeCustomerApproval(@PathVariable @Positive Long itemId,
                                                @Valid @RequestBody ProductItemTechReviewDTO input) {
        // 组码与方向由本端点固定，不能由请求替换。
        return review(itemId, "customer", input, true);
    }

    /** 撤审客户尺寸。校验款号和已保存版本 -> 按本组独立授权变更审核状态 -> 返回最新版本及授权行。 */
    @PostMapping("/{itemId}/tech/customer/revoke")
    @SaCheckPermission(value = {"product:item:query", "product:item:techQuery", "product:item:customerRevoke"}, type = "admin")
    @Operation(summary = "撤审款号客户尺寸", description = "提交已保存的客户尺寸分组 version，返回最新分组、审核状态及版本。")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ProductItemTechVO> executeCustomerRevocation(@PathVariable @Positive Long itemId,
                                                @Valid @RequestBody ProductItemTechReviewDTO input) {
        // 组码与方向由本端点固定，不能由请求替换。
        return review(itemId, "customer", input, false);
    }

    /** 审核款号尺寸推码，不修改其他分组或未提交的款号资料。 */
    @PostMapping("/{itemId}/tech/grade/approve")
    @SaCheckPermission(value = {"product:item:query", "product:item:techQuery", "product:item:gradeApprove"}, type = "admin")
    @Operation(summary = "审核款号尺寸推码", description = "提交已保存分组的 version，返回最新分组、审核状态及版本。")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ProductItemTechVO> executeGradeApproval(@PathVariable @Positive Long itemId,
                                                @Valid @RequestBody ProductItemTechReviewDTO input) {
        return review(itemId, "grade", input, true);
    }

    /** 撤审款号尺寸推码，不修改其他分组或未提交的款号资料。 */
    @PostMapping("/{itemId}/tech/grade/revoke")
    @SaCheckPermission(value = {"product:item:query", "product:item:techQuery", "product:item:gradeRevoke"}, type = "admin")
    @Operation(summary = "撤审款号尺寸推码", description = "提交已保存分组的 version，返回最新分组、审核状态及版本。")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ProductItemTechVO> executeGradeRevocation(@PathVariable @Positive Long itemId,
                                                @Valid @RequestBody ProductItemTechReviewDTO input) {
        return review(itemId, "grade", input, false);
    }

    /** 审核款号充绒，不修改其他分组或未提交的款号资料。 */
    @PostMapping("/{itemId}/tech/fill/approve")
    @SaCheckPermission(value = {"product:item:query", "product:item:techQuery", "product:item:fillApprove"}, type = "admin")
    @Operation(summary = "审核款号充绒", description = "提交已保存分组的 version，返回最新分组、审核状态及版本。")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ProductItemTechVO> executeFillApproval(@PathVariable @Positive Long itemId,
                                                @Valid @RequestBody ProductItemTechReviewDTO input) {
        return review(itemId, "fill", input, true);
    }

    /** 撤审款号充绒，不修改其他分组或未提交的款号资料。 */
    @PostMapping("/{itemId}/tech/fill/revoke")
    @SaCheckPermission(value = {"product:item:query", "product:item:techQuery", "product:item:fillRevoke"}, type = "admin")
    @Operation(summary = "撤审款号充绒", description = "提交已保存分组的 version，返回最新分组、审核状态及版本。")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ProductItemTechVO> executeFillRevocation(@PathVariable @Positive Long itemId,
                                                @Valid @RequestBody ProductItemTechReviewDTO input) {
        return review(itemId, "fill", input, false);
    }

    /** 审核款号箱规，不修改其他分组或未提交的款号资料。 */
    @PostMapping("/{itemId}/tech/box/approve")
    @SaCheckPermission(value = {"product:item:query", "product:item:techQuery", "product:item:boxApprove"}, type = "admin")
    @Operation(summary = "审核款号箱规", description = "提交已保存分组的 version，返回最新分组、审核状态及版本。")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ProductItemTechVO> executeBoxApproval(@PathVariable @Positive Long itemId,
                                                @Valid @RequestBody ProductItemTechReviewDTO input) {
        return review(itemId, "box", input, true);
    }

    /** 撤审款号箱规，不修改其他分组或未提交的款号资料。 */
    @PostMapping("/{itemId}/tech/box/revoke")
    @SaCheckPermission(value = {"product:item:query", "product:item:techQuery", "product:item:boxRevoke"}, type = "admin")
    @Operation(summary = "撤审款号箱规", description = "提交已保存分组的 version，返回最新分组、审核状态及版本。")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ProductItemTechVO> executeBoxRevocation(@PathVariable @Positive Long itemId,
                                                @Valid @RequestBody ProductItemTechReviewDTO input) {
        return review(itemId, "box", input, false);
    }
}
