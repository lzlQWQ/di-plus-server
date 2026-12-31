package com.diluxue.diplus.boot.module.business.mps.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.mps.domain.dto.MpsSampleAddDTO;
import com.diluxue.diplus.boot.module.business.mps.domain.dto.MpsSampleQueryDTO;
import com.diluxue.diplus.boot.module.business.mps.domain.dto.MpsSampleUpdateDTO;
import com.diluxue.diplus.boot.module.business.mps.domain.vo.MpsSampleVO;
import com.diluxue.diplus.boot.module.business.mps.service.MpsSampleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 制单样衣借还。样品订单的借还仍从原样衣管理入口办理。
 * @author Codex
 * @since 2026/12/31
 */
@RestController
@RequestMapping("/admin/mps/sample")
@Tag(name = "制单样衣账")
@OperateLog(recordResponseData = false)
@RequiredArgsConstructor
public class MpsSampleController {
    private final MpsSampleService service;

    /** 按现有制单、成品批次和样衣账范围分页。 */
    @GetMapping("/page")
    @Operation(summary = "分页查询制单样衣账")
    @SaCheckPermission(value = "mps:sample:query", type = "admin")
    public ResponseDTO<PageResult<MpsSampleVO>> queryPage(@Valid @ModelAttribute MpsSampleQueryDTO query) {
        return ResponseDTO.ok(service.queryPage(query));
    }

    /** 读取已授权的借出或归还单。 */
    @GetMapping("/{id}")
    @Operation(summary = "查询制单样衣账详情")
    @SaCheckPermission(value = "mps:sample:query", type = "admin")
    public ResponseDTO<MpsSampleVO> queryDetail(@PathVariable @Positive Long id) {
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /** 返回仓库或借还人员的选项。 */
    @GetMapping("/options")
    @Operation(summary = "查询制单样衣账仓库或人员选项")
    @SaCheckPermission(value = "mps:sample:query", type = "admin")
    public ResponseDTO<List<SelectOptionVO>> queryOptions(@RequestParam String field,
            @RequestParam(required = false) @Size(max = 100) String keyword,
            @RequestParam(required = false) @Positive Long selectedId) {
        return ResponseDTO.ok(service.queryOptions(field, keyword, selectedId));
    }

    /** 浏览指定仓库中带制单和有效规格的可用批次。 */
    @GetMapping("/lots")
    @Operation(summary = "浏览制单样衣可借成品批次")
    @SaCheckPermission(value = {"mps:sample:query", "stock:otherout:query", "stock:finished:query",
            "basic:warehouse:query", "mps:order:query"}, type = "admin")
    public ResponseDTO<List<MpsSampleVO.Lot>> queryLots(@RequestParam @Positive Long warehouseId,
            @RequestParam(required = false) @Size(max = 100) String keyword,
            @RequestParam(required = false) @Positive Long selectedId) {
        return ResponseDTO.ok(service.queryLots(warehouseId, keyword, selectedId));
    }

    /** 新建借出草稿，不占用库存。 */
    @PostMapping
    @RepeatSubmit
    @Operation(summary = "新增制单样衣借出草稿")
    @SaCheckPermission(value = {"mps:sample:query", "mps:sample:add"}, type = "admin")
    public ResponseDTO<String> create(@Valid @RequestBody MpsSampleAddDTO input) {
        return ResponseDTO.ok(service.create(input));
    }

    /** 原单和版本均以请求体为准，只有未审核草稿可以修改。 */
    @PutMapping
    @RepeatSubmit
    @Operation(summary = "修改制单样衣草稿")
    @SaCheckPermission(value = {"mps:sample:query", "mps:sample:update"}, type = "admin")
    public ResponseDTO<String> update(@Valid @RequestBody MpsSampleUpdateDTO input) {
        return ResponseDTO.ok(service.update(input));
    }

    /** 一至五张借出单分别建归还单，按需联动审核。 */
    @PostMapping("/returns")
    @RepeatSubmit
    @Operation(summary = "按借出单办理制单样衣归还")
    @SaCheckPermission(value = {"mps:sample:query", "mps:sample:add", "mps:sample:return"}, type = "admin")
    public ResponseDTO<List<String>> createReturns(@Valid @RequestBody MpsSampleUpdateDTO.Returns input) {
        return ResponseDTO.ok(service.createReturns(input));
    }

    /** 整批审核、生成库存单、过账，失败整体回滚。 */
    @PutMapping("/approvals")
    @RepeatSubmit
    @Operation(summary = "审核制单样衣单并过账")
    @SaCheckPermission(value = {"mps:sample:query", "mps:sample:approve"}, type = "admin")
    public ResponseDTO<List<String>> batchApprove(@Valid @RequestBody MpsSampleUpdateDTO.Batch input) {
        return ResponseDTO.ok(service.batchApprove(input));
    }

    /** 先核对是否允许撤回，再冲销、作废联动库存单并还原额度。 */
    @PutMapping("/revocations")
    @RepeatSubmit
    @Operation(summary = "反审核制单样衣单并冲销")
    @SaCheckPermission(value = {"mps:sample:query", "mps:sample:revoke"}, type = "admin")
    public ResponseDTO<List<String>> batchRevoke(@Valid @RequestBody MpsSampleUpdateDTO.Batch input) {
        return ResponseDTO.ok(service.batchRevoke(input));
    }

    /** 只能删除没有归还或生效库存关联的草稿。 */
    @DeleteMapping
    @RepeatSubmit
    @Operation(summary = "删除制单样衣草稿")
    @SaCheckPermission(value = {"mps:sample:query", "mps:sample:delete"}, type = "admin")
    public ResponseDTO<List<String>> delete(@Valid @RequestBody MpsSampleUpdateDTO.Batch input) {
        return ResponseDTO.ok(service.delete(input));
    }
}
