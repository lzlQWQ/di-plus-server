package com.diluxue.diplus.boot.module.business.sample.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SamplePlanDTO;
import com.diluxue.diplus.boot.module.business.sample.domain.vo.SampleVO;
import com.diluxue.diplus.boot.module.business.sample.service.SampleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;

/** 独立试排权限只对样板排期开放，不扩大其他样衣入口的可调用路径。 */
@RestController
@RequestMapping("/admin/sample/schedule")
@RequiredArgsConstructor
@SaCheckLogin(type="admin")
@Tag(name="样板排期")
@OperateLog(recordResponseData=false)
public class SamplePlanController {
    private final SampleService service;

    /**
     * 接收样品订单主键 -> 核对排期与进度的可读范围 -> 返回按人和节点归集的计划与上报对照。
     * @param id 已审核样品订单主键
     * @param details 显式要求附上逐次报工，省略时只查原汇总
     * @return 仅含授权员工和节点的统计，无排期或上报时返回空列表
     * @throws BusinessException 授权、原单状态或读取上限不满足
     */
    @GetMapping("/orders/{id}/progress")
    @SaCheckPermission(value={"sample:progress:track","sample:progress:query","sample:schedule:query","sample:order:query"},type="admin")
    @Operation(summary="按样品订单跟踪样板节点进度")
    public ResponseDTO<List<SampleVO.ProgressRow>> queryProgress(@PathVariable Long id,
                                                                 @RequestParam(defaultValue = "false") boolean details) {
        // 汇总和来源复核均在同一个只读事务中完成。
        return ResponseDTO.ok(service.trackProgress(id, details));
    }

    /** 校验试算请求 -> 复核来源及字段 -> 仅返回各工序建议日期，不创建单据。 */
    @PostMapping("/plans")
    @SaCheckPermission(value={"sample:schedule:query","sample:schedule:plan"},type="admin")
    @Operation(summary="按工序顺序试排样板计划")
    public ResponseDTO<List<SampleService.PlannedDates>> previewPlan(@Valid @RequestBody SamplePlanDTO input) {
        // 业务范围及节点顺序均由服务层核验。
        return ResponseDTO.ok(service.plan(input));
    }
}
