package com.diluxue.diplus.boot.module.business.cooperation.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.cooperation.domain.dto.CooperationAdjustmentDTO;
import com.diluxue.diplus.boot.module.business.cooperation.domain.vo.CooperationAdjustmentVO;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationAdjustmentService;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 在原单路径办理调整。服务按 process 和 material 分别核验原单与动作权限。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@RestController
@RequestMapping("/admin/cooperation/{kind}")
@SaCheckLogin(type = "admin")
@Tag(name = "外协管理")
@OperateLog(recordResponseData = false)
@RequiredArgsConstructor
public class CooperationAdjustmentController {
    private final CooperationAdjustmentService service;

    /** 读取原单范围 -> 查询当前可调整下限和裁剪后的申请记录。 */
    @GetMapping("/{id}/adjustments")
    @Operation(summary = "查询加工单调整、合同和付款计划")
    public ResponseDTO<CooperationAdjustmentVO> queryAdjustments(@PathVariable CooperationKind kind, @PathVariable Long id) {
        return ResponseDTO.ok(service.history(kind, id));
    }

    /** 提交前后差量 -> 返回申请主键，审批前原单数量与单价不变。 */
    @PostMapping("/adjustments")
    @RepeatSubmit
    @Operation(summary = "申请调整已审加工单")
    public ResponseDTO<String> createAdjustment(@PathVariable CooperationKind kind,
                                                 @Valid @RequestBody CooperationAdjustmentDTO input) {
        return ResponseDTO.ok(service.create(kind, input));
    }

    /** 复核执行下限 -> 原子写入调整结果。 */
    @PostMapping("/adjustments/approve")
    @RepeatSubmit
    @Operation(summary = "审核通过加工单调整")
    public ResponseDTO<String> updateApproveAdjustment(@PathVariable CooperationKind kind,
            @Valid @RequestBody CooperationAdjustmentDTO.Decision input) {
        return ResponseDTO.ok(service.decide(kind, input, true));
    }

    /** 驳回申请 -> 保留原单和差量快照供后续复核。 */
    @PostMapping("/adjustments/reject")
    @RepeatSubmit
    @Operation(summary = "驳回加工单调整")
    public ResponseDTO<String> updateRejectAdjustment(@PathVariable CooperationKind kind,
            @Valid @RequestBody CooperationAdjustmentDTO.Decision input) {
        return ResponseDTO.ok(service.decide(kind, input, false));
    }
}
