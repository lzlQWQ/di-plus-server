package com.diluxue.diplus.boot.module.business.srm.score.controller.admin;

import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.boot.module.business.srm.score.domain.dto.SrmScoreAddDTO;
import com.diluxue.diplus.boot.module.business.srm.score.domain.dto.SrmScoreUpdateDTO;
import com.diluxue.diplus.boot.module.business.srm.score.domain.dto.query.SrmScoreQueryDTO;
import com.diluxue.diplus.boot.module.business.srm.score.domain.vo.SrmScoreApplicationVO;
import com.diluxue.diplus.boot.module.business.srm.score.domain.vo.SrmScoreVO;
import jakarta.validation.Valid;
import java.util.List;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.srm.score.service.SrmScoreService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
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
 * 分类评分与申请管理接口。
 * @author Codex
 * @since 2026/12/29
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "往来单位·分类评分")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/srm/score")
public class SrmScoreController {

    private final SrmScoreService service;

    /** 校验用户操作与请求模型 -> 分类评分分页 -> 返回可见字段，失败交给统一异常链。 */
    @GetMapping("/page")
    @SaCheckPermission(value = {"srm:score:query"}, type = "admin")
    @Operation(summary = "分类评分分页")
    public ResponseDTO<PageResult<SrmScoreVO>> queryPage(@Valid @ModelAttribute SrmScoreQueryDTO input) {
        // 领域服务负责校验组合、来源和业务状态。
        return ResponseDTO.ok(service.queryPage(input));
    }

    /** 校验用户操作与请求模型 -> 查看组合评分 -> 返回可见字段，失败交给统一异常链。 */
    @GetMapping("/{relationId}")
    @SaCheckPermission(value = {"srm:score:query"}, type = "admin")
    @Operation(summary = "查看组合评分")
    public ResponseDTO<SrmScoreVO> queryDetail(@PathVariable("relationId") Long input) {
        // 领域服务负责校验组合、来源和业务状态。
        return ResponseDTO.ok(service.queryDetail(input));
    }

    /** 校验用户操作与请求模型 -> 查看评分版本历史 -> 返回可见字段，失败交给统一异常链。 */
    @GetMapping("/{relationId}/history")
    @SaCheckPermission(value = {"srm:score:query", "srm:score:history"}, type = "admin")
    @Operation(summary = "查看评分版本历史")
    public ResponseDTO<List<SrmScoreVO>> queryHistory(@PathVariable("relationId") Long input) {
        // 领域服务负责校验组合、来源和业务状态。
        return ResponseDTO.ok(service.queryHistory(input));
    }

    /** 校验用户操作与请求模型 -> 评分申请与待审批分页 -> 返回可见字段，失败交给统一异常链。 */
    @GetMapping("/applications/page")
    @SaCheckPermission(value = {"srm:score:query"}, type = "admin")
    @Operation(summary = "评分申请与待审批分页")
    public ResponseDTO<PageResult<SrmScoreApplicationVO>> queryApplications(@Valid @ModelAttribute SrmScoreQueryDTO input) {
        // 领域服务负责校验组合、来源和业务状态。
        return ResponseDTO.ok(service.queryApplications(input));
    }

    /** 校验用户操作与请求模型 -> 查看评分申请与最新试算 -> 返回可见字段，失败交给统一异常链。 */
    @GetMapping("/applications/{id}")
    @SaCheckPermission(value = {"srm:score:query"}, type = "admin")
    @Operation(summary = "查看评分申请与最新试算")
    public ResponseDTO<SrmScoreApplicationVO> queryApplication(@PathVariable("id") Long input) {
        // 领域服务负责校验组合、来源和业务状态。
        return ResponseDTO.ok(service.queryApplication(input));
    }

    /** 校验用户操作与请求模型 -> 试算评分申请 -> 返回可见字段，失败交给统一异常链。 */
    @PostMapping("/preview")
    @RepeatSubmit
    @SaCheckPermission(value = {"srm:score:query", "srm:score:submit"}, type = "admin")
    @Operation(summary = "试算评分申请")
    public ResponseDTO<SrmScoreApplicationVO> previewApplication(@Valid @RequestBody SrmScoreAddDTO input) {
        // 领域服务负责校验组合、来源和业务状态。
        return ResponseDTO.ok(service.previewApplication(input));
    }

    /** 校验用户操作与请求模型 -> 提交评分申请 -> 返回可见字段，失败交给统一异常链。 */
    @PostMapping("/applications")
    @RepeatSubmit
    @SaCheckPermission(value = {"srm:score:query", "srm:score:submit"}, type = "admin")
    @Operation(summary = "提交评分申请")
    public ResponseDTO<String> createApplication(@Valid @RequestBody SrmScoreAddDTO input) {
        // 领域服务负责校验组合、来源和业务状态。
        return ResponseDTO.ok(service.createApplication(input));
    }

    /** 校验用户操作与请求模型 -> 处理评分审批 -> 返回可见字段，失败交给统一异常链。 */
    @PutMapping("/approval")
    @RepeatSubmit
    @SaCheckPermission(value = {"srm:score:query", "srm:score:approve"}, type = "admin")
    @Operation(summary = "处理评分审批")
    public ResponseDTO<String> executeApproval(@Valid @RequestBody SrmScoreUpdateDTO input) {
        // 领域服务负责校验组合、来源和业务状态。
        return ResponseDTO.ok(service.executeApproval(input));
    }

    /** 校验用户操作与请求模型 -> 撤回评分申请 -> 返回可见字段，失败交给统一异常链。 */
    @PutMapping("/withdrawal")
    @RepeatSubmit
    @SaCheckPermission(value = {"srm:score:query", "srm:score:withdraw"}, type = "admin")
    @Operation(summary = "撤回评分申请")
    public ResponseDTO<String> updateWithdrawal(@Valid @RequestBody SrmScoreUpdateDTO input) {
        // 领域服务负责校验组合、来源和业务状态。
        return ResponseDTO.ok(service.withdrawApplication(input));
    }

    /** 核验独立操作权 -> 由接管主管按最新路由改派，禁止手选审批人。 */
    @PutMapping("/reassignment")
    @RepeatSubmit
    @SaCheckPermission(value = {"srm:score:query", "srm:score:reassign"}, type = "admin")
    @Operation(summary = "改派失效评分审批节点")
    public ResponseDTO<Void> updateAssignment(@Valid @RequestBody SrmScoreUpdateDTO input) {
        // 业务层核验接管人及原新节点。
        service.reassignApplication(input);
        return ResponseDTO.ok();
    }
}
