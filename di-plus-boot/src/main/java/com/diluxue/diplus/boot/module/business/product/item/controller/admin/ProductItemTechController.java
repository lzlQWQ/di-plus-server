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

    /** 获取单组已授权行，不将价格或文件详情记入操作日志。 */
    @GetMapping("/{itemId}/tech/{group}")
    @SaCheckPermission(value = {"product:item:query", "product:item:techQuery"}, type = "admin")
    @Operation(summary = "查看款号配色分码、包装、洗唛或其他费用", description = "group 依次为 consumption、pack、wash 或 fee。返回本组 version 和 rows。")
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ProductItemTechVO> queryDetail(@PathVariable @Positive Long itemId, @PathVariable String group) {
        return ResponseDTO.ok(service.queryDetail(itemId, group));
    }

    /** 整组保存后返回本组最新明细和版本。 */
    @PutMapping("/{itemId}/tech/{group}")
    @SaCheckPermission(value = {"product:item:query", "product:item:techQuery", "product:item:update", "product:item:techSave"}, type = "admin")
    @Operation(summary = "保存款号配色分码、包装、洗唛或其他费用",
            description = "按 consumption、pack、wash、fee 独立整组保存。提交 version 和 rows。已有行须携带原 id，缺行视作删除，缺字段保留，clearFields 显式清空。")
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
}
