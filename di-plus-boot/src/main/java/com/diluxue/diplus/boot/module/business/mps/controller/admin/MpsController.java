package com.diluxue.diplus.boot.module.business.mps.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.mps.domain.dto.MpsUpdateDTO;
import com.diluxue.diplus.boot.module.business.mps.domain.vo.MpsVO;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/** 生产制单。后台与开放接口共用业务和字段授权。 */
@RestController
@RequestMapping("/admin/mps/order")
@RequiredArgsConstructor
@SaCheckLogin(type = "admin")
@Tag(name = "生产制单")
@OperateLog(recordResponseData = false)
public class MpsController {
    private final MpsService service;

    /** 列表及 Excel 共用查询条件。 */
    public record Query(@Min(1) @Max(1000000) Integer pageNum, @Min(1) @Max(500) Integer pageSize,
                        @Size(max = 100) String keyword, @Positive Long productionId,
                        @Size(max = 16) String status, LocalDate startDate, LocalDate endDate, String extensionFilter) {
        public Query {
            if (pageNum == null) pageNum = 1;
            if (pageSize == null) pageSize = 20;
        }
    }

    /** 过滤结果按创建时间倒序。 */
    @GetMapping("/page")
    @Operation(summary = "查询生产制单列表")
    public ResponseDTO<MpsVO.Listing> queryPage(@Valid Query query) {
        return ResponseDTO.ok(service.page(query));
    }

    /** 已保存工艺按下达时的数据展示。 */
    @GetMapping("/{id}")
    @Operation(summary = "查询生产制单详情")
    public ResponseDTO<MpsVO> queryDetail(@PathVariable Long id) {
        return ResponseDTO.ok(new MpsVO(service.detail(id)));
    }

    /** 仅可选择已审且无待审调整的订单。 */
    @GetMapping("/options")
    @Operation(summary = "选择生产订单")
    public ResponseDTO<List<Map<String,Object>>> queryOptions(@RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long id) {
        return ResponseDTO.ok(service.options(keyword,id));
    }

    /**
     * 生产执行选单。校验查询参数 -> 服务层按订单及制单范围取数 -> 返回允许引用的头行。
     * @param productionId 可选生产单主键
     * @param keyword 可选制单号片段
     * @param productionLineId 可选生产单行主键
     * @return 当前可选的制单和配码，不具备来源权限时拒绝查询
     */
    @GetMapping("/executions")
    @Operation(summary = "选择生产执行可用的制单与配码")
    public ResponseDTO<List<MpsVO.Execution>> queryExecutions(@RequestParam(required = false) @Positive Long productionId,
            @RequestParam(required = false) @Size(max = 100) String keyword,
            @RequestParam(required = false) @Positive Long productionLineId) {
        // 选择条件只限制候选，提交时仍需在下游单据事务中锁定来源。
        return ResponseDTO.ok(service.executions(productionId, keyword, productionLineId));
    }

    /** 编辑时只排除当前用户有权修改的同源草稿。 */
    @GetMapping("/sources/{id}")
    @Operation(summary = "查询生产订单的可下达配码")
    public ResponseDTO<Map<String,Object>> querySource(@PathVariable Long id,
            @RequestParam(required = false) Long excludeId) {
        return ResponseDTO.ok(service.preview(id,excludeId));
    }

    /** 工价和工时按实际授权提供。 */
    @GetMapping("/operations")
    @Operation(summary = "选择制单工序")
    public ResponseDTO<List<Map<String,Object>>> queryOperations(@RequestParam(required = false) String keyword) {
        return ResponseDTO.ok(service.operations(keyword));
    }

    /** 变更历史不返回原文。 */
    @GetMapping("/{id}/history")
    @Operation(summary = "查询生产制单变更记录")
    public ResponseDTO<List<MpsVO.History>> queryHistory(@PathVariable Long id) {
        return ResponseDTO.ok(service.history(id));
    }

    /** 保存即占用生产行额度。 */
    @PostMapping
    @RepeatSubmit
    @Operation(summary = "从生产订单下达制单")
    public ResponseDTO<String> createRecord(@Valid @RequestBody MpsUpdateDTO input) {
        return ResponseDTO.ok(service.save(input,true));
    }

    /** 只可修改草稿。 */
    @PutMapping
    @RepeatSubmit
    @Operation(summary = "更新生产制单")
    public ResponseDTO<String> updateRecord(@Valid @RequestBody MpsUpdateDTO input) {
        return ResponseDTO.ok(service.save(input,false));
    }

    /** 操作授权彼此独立，重试旧版本不会重复执行。 */
    @PostMapping("/transitions/{transition}")
    @RepeatSubmit
    @Operation(summary = "流转生产制单")
    public ResponseDTO<String> executeTransition(@PathVariable String transition,
            @Valid @RequestBody MpsUpdateDTO.Transition input) {
        return ResponseDTO.ok(service.transition(transition,input));
    }
}
