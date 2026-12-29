package com.diluxue.diplus.boot.module.business.mps.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.mps.domain.dto.MpsUpdateDTO;
import com.diluxue.diplus.boot.module.business.mps.domain.dto.MpsQueryDTO;
import com.diluxue.diplus.boot.module.business.mps.domain.vo.MpsVO;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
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

    /** 在授权范围内按表头条件筛选和排序，默认按创建时间倒序。 */
    @GetMapping("/page")
    @Operation(summary = "查询生产制单列表")
    public ResponseDTO<MpsVO.Listing> queryPage(@Valid MpsQueryDTO query) {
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

    /**
     * 选择可下达的套装组成。核权 → 读取生产行 → 区分已下达子款。
     * @param productionId 已审生产订单
     * @return 各子款本次总件数及占用状态
     */
    @GetMapping("/suit/candidates")
    @SaCheckPermission(value = {"mps:order:transfer", "mps:order:suit"}, type = "admin")
    @Operation(summary = "查询按子款下达制单的套装组成")
    public ResponseDTO<List<MpsVO.SuitOption>> querySuitCandidates(@RequestParam @Positive Long productionId) {
        // 下达时还要重新加锁复核，不能凭查询结果直接写入。
        return ResponseDTO.ok(service.querySuitCandidates(productionId));
    }

    /**
     * 按子款下达制单。校验选项 → 加锁重算配码 → 原子写入并按需审核。
     * @param input 订单版本、组成选择、编号方式及是否审核
     * @return 本次生成的制单主键
     */
    @PostMapping("/suit")
    @RepeatSubmit
    @SaCheckPermission(value = {"mps:order:transfer", "mps:order:suit"}, type = "admin")
    @Operation(summary = "按套装子款下达生产制单")
    public ResponseDTO<List<String>> createSuitOrders(@Valid @RequestBody MpsUpdateDTO.Suit input) {
        // 自动审核必须再具备制单审核权。
        return ResponseDTO.ok(service.createSuitOrders(input));
    }

    /**
     * 批量下达。校验来源标识和版本 -> 按订单及款色分组 -> 返回本批实际生成的制单。
     * @param input 勾选的生产订单、可选分色范围及审核指令
     * @return 制单主键列表，任一订单不可用时整批回滚
     */
    @PostMapping("/batches")
    @RepeatSubmit
    @SaCheckPermission(value = {"mps:order:transfer", "mps:order:batch"}, type = "admin")
    @Operation(summary = "批量按款或按色下达生产制单")
    public ResponseDTO<List<String>> createBatch(@Valid @RequestBody MpsUpdateDTO.Batch input) {
        // 只有服务端核验过的来源和分色组可进入下达及审核事务。
        return ResponseDTO.ok(service.createBatch(input));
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
