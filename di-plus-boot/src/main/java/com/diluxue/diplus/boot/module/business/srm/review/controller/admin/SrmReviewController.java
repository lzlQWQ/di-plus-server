package com.diluxue.diplus.boot.module.business.srm.review.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.dto.query.RelationQueryDTO;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.vo.RelationVO;
import com.diluxue.diplus.boot.module.business.srm.relation.service.RelationService;
import com.diluxue.diplus.boot.module.business.srm.review.domain.dto.SrmReviewRetryDTO;
import com.diluxue.diplus.boot.module.business.srm.review.domain.dto.SrmReviewUpdateDTO;
import com.diluxue.diplus.boot.module.business.srm.review.domain.dto.query.SrmReviewQueryDTO;
import com.diluxue.diplus.boot.module.business.srm.review.domain.vo.SrmReviewVO;
import com.diluxue.diplus.boot.module.business.srm.review.service.SrmReviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 我的评估待办。评分提交及审批使用评分申请的独立权限与入口。
 * @author Codex
 * @since 2026/12/29
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "供应商评估待办")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/srm/review")
public class SrmReviewController {

    private final SrmReviewService service;
    private final RelationService relations;

    /** 校验条件 -> 在当前任务范围内查询，查询错误由统一异常处理。 */
    @GetMapping("/page")
    @SaCheckPermission(value = "srm:review:query", type = "admin")
    @Operation(summary = "分页查询我的评估待办")
    public ResponseDTO<PageResult<SrmReviewVO>> queryPage(@Valid @ModelAttribute SrmReviewQueryDTO query) {
        // 服务按授权范围分页和裁剪动态字段。
        return ResponseDTO.ok(service.queryPage(query));
    }

    /** 校验查看授权 -> 返回指定任务，范围外不揭示记录存在性。 */
    @GetMapping("/{id}")
    @SaCheckPermission(value = "srm:review:query", type = "admin")
    @Operation(summary = "查询中心评估任务")
    public ResponseDTO<SrmReviewVO> queryDetail(@PathVariable Long id) {
        // 与分页复用同一范围。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /** 校验单条动作权 -> 保持当前分数，失效时返回行级原因。 */
    @PutMapping("/keep")
    @RepeatSubmit
    @SaCheckPermission(value = {"srm:review:query", "srm:review:keep"}, type = "admin")
    @Operation(summary = "保持本中心原评分")
    public ResponseDTO<List<SrmReviewVO.Result>> markKept(@Valid @RequestBody SrmReviewUpdateDTO input) {
        // 单条保持不取得批量权限。
        return ResponseDTO.ok(service.keep(List.of(input), false));
    }

    /** 校验批量操作权 -> 分别复核每行并返回回执。 */
    @PutMapping("/batch-keep")
    @OperateLog(recordResponseData = true)
    @RepeatSubmit
    @SaCheckPermission(value = {"srm:review:query", "srm:review:batchKeep"}, type = "admin")
    @Operation(summary = "批量保持本中心原评分")
    public ResponseDTO<List<SrmReviewVO.Result>> batchMarkKept(@Valid @RequestBody SrmReviewUpdateDTO.Batch input) {
        // 服务逐行独立提交并保留冲突原因。
        return ResponseDTO.ok(service.keep(input.items(), true));
    }

    /** 校验人工补扫权限 -> 执行幂等补扫并汇总失败。 */
    @PostMapping("/scans")
    @RepeatSubmit
    @SaCheckPermission(value = {"srm:review:query", "srm:review:scan"}, type = "admin")
    @Operation(summary = "补扫供应商评估并重试站内提醒")
    public ResponseDTO<SrmReviewVO.Scan> executeScan() {
        // 不接受外部指定日期、接收人或强制开关。
        return ResponseDTO.ok(service.scan());
    }

    /** 校验异常与来源操作权 -> 在原组合台账范围内筛选补扫失败的记录。 */
    @GetMapping("/incidents/page")
    @SaCheckPermission(value = {"srm:incident:query", "srm:review:query", "srm:review:exceptions", "srm:relation:query"}, type = "admin")
    @Operation(summary = "分页查询供应商评估补扫失败组合")
    public ResponseDTO<PageResult<RelationVO>> queryIncidents(@Valid @ModelAttribute RelationQueryDTO query) {
        // 复用原组合分页与档案身份限制，异常不构成新授权来源。
        return ResponseDTO.ok(relations.queryScanIncidents(query));
    }

    /** 核验重试和补扫权限 -> 按版本补扫一个异常组合 -> 返回评估与提醒的实际处理数。 */
    @PostMapping("/scan-retries")
    @RepeatSubmit
    @SaCheckPermission(value = {"srm:incident:query", "srm:incident:retry", "srm:review:query",
            "srm:review:exceptions", "srm:review:scan", "srm:relation:query"}, type = "admin")
    @Operation(summary = "重试指定供应商评估补扫")
    public ResponseDTO<SrmReviewVO.Scan> executeScanRetry(@Valid @RequestBody SrmReviewRetryDTO input) {
        // 无失败记录或版本冲突时拒绝，不扩大到其他组合。
        return ResponseDTO.ok(service.retryScan(input));
    }

    /** 核验提醒重试权限 -> 按当前来源重新匹配接收人 -> 返回指定提醒的实际投递数。 */
    @PostMapping("/retries")
    @RepeatSubmit
    @SaCheckPermission(value = {"srm:incident:query", "srm:incident:retry", "srm:review:query",
            "srm:review:exceptions", "srm:review:scan"}, type = "admin")
    @Operation(summary = "重试指定供应商评估提醒")
    public ResponseDTO<SrmReviewVO.Scan> executeNoticeRetry(@Valid @RequestBody SrmReviewRetryDTO input) {
        // 服务端校验提醒阶段、公司开关和实际活动人员。
        return ResponseDTO.ok(service.retryNotice(input));
    }
}
