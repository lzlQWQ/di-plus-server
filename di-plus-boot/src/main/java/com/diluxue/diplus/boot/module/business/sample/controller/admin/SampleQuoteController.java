package com.diluxue.diplus.boot.module.business.sample.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleQuoteDTO;
import com.diluxue.diplus.boot.module.business.sample.service.SampleQuoteService;
import com.diluxue.diplus.boot.module.business.sample.service.SampleService;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleUpdateDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;

/** 报价专用操作。批量制单和规格调价不能互相授予权限。 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/sample/quote")
@Tag(name="报价单")
@OperateLog(recordResponseData=false)
public class SampleQuoteController {
    private final SampleQuoteService service;
    private final SampleService samples;

    /** 依据已启用面辅料档案重算草稿单价。 */
    @PostMapping("/material-repricing")
    @SaCheckPermission(value={"sample:quote:query","sample:quote:update","sample:quote:reprice"},type="admin")
    @RepeatSubmit
    @Operation(summary="重算报价单料价")
    public ResponseDTO<String> updatePricesFromSource(@Valid @RequestBody SampleUpdateDTO.Transition input) {
        return ResponseDTO.ok(samples.reprice(input));
    }

    /**
     * 校验单据标识和版本 -> 按已保存的工序核算草稿工费 -> 返回报价主键。
     * @param input 报价标识与当前版本，不接受前端金额
     * @return 已重算的报价主键，权限不足、资料不全或版本变化时整单拒绝
     */
    @PutMapping("/labor-cost")
    @SaCheckPermission(value={"sample:quote:query","sample:quote:update","sample:quote:applyLabor"},type="admin")
    @RepeatSubmit
    @Operation(summary="按工序重算工费")
    public ResponseDTO<String> updateLaborCost(@Valid @RequestBody SampleUpdateDTO.Transition input) {
        // 工费、利润与各币种金额在同一报价版本上核算。
        return ResponseDTO.ok(samples.applyLabor(input));
    }

    /** 已审来源仅提供工序快照，绝不改写样单。 */
    @PostMapping("/craft-copies")
    @SaCheckPermission(value={"sample:quote:query","sample:quote:update","sample:quote:copyCrafts","sample:order:query"},type="admin")
    @RepeatSubmit
    @Operation(summary="从同款已审样品订单复制工序")
    public ResponseDTO<String> createCraftCopies(@Valid @RequestBody SampleQuoteDTO.CraftCopy input) {
        return ResponseDTO.ok(samples.copyCrafts(input));
    }

    /** 按用户选择的款号、客户及可选款色码生成报价草稿，按提交顺序返回主键。 */
    @PostMapping("/batches")
    @SaCheckPermission(value={"sample:quote:query","sample:quote:add","sample:quote:batchCreate","product:item:query"},type="admin")
    @RepeatSubmit
    @Operation(summary="按款号批量生成报价草稿")
    public ResponseDTO<List<String>> createBatch(@Valid @RequestBody SampleQuoteDTO.Batch input) {
        return ResponseDTO.ok(service.createBatch(input));
    }

    /** 以后台复核的已审金额更新选定的出货价，逐项校验定价权限及原值替换确认。 */
    @PostMapping("/price-transfers")
    @SaCheckPermission(value={"sample:quote:query","sample:quote:transferPrice","product:item:query","product:price:query"},type="admin")
    @RepeatSubmit
    @Operation(summary="从已审报价回写所选规格出货价")
    public ResponseDTO<List<String>> createPriceTransfers(@Valid @RequestBody SampleQuoteDTO.Transfers input) {
        return ResponseDTO.ok(service.transferPrices(input));
    }
}
