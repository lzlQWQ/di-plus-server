package com.diluxue.diplus.boot.module.business.srm.relation.controller.admin;

import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.boot.module.business.srm.relation.constant.RelationAction;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.dto.RelationChangeAddDTO;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.dto.RelationChangeUpdateDTO;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.dto.RelationUpdateDTO;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.dto.query.RelationChangeQueryDTO;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.dto.query.RelationQueryDTO;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.vo.RelationVO;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.vo.RelationChangeVO;
import java.util.List;
import java.io.IOException;
import jakarta.servlet.http.HttpServletResponse;
import com.diluxue.diplus.boot.module.business.srm.relation.service.RelationService;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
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
 * 入口按授权动作拆分，开放应用不能用一种动作权限发起另一种申请。
 * @author Codex
 * @since 2026/12/29
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "往来单位·供货组合与交接")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/srm/relation")
public class RelationController {

    private final RelationService service;

    /** 复核申请及凭据权限 -> 直接读取私有文件，不下发对象键。 */
    @GetMapping("/changes/{id}/attachment")
    @SaCheckPermission(value = {"srm:relation:query"}, type = "admin")
    @Operation(summary = "读取供货组合变更附件")
    public void downloadAttachment(@PathVariable Long id, HttpServletResponse response) throws IOException {
        // 仅允许按申请主键定位服务器上已登记的附件。
        service.readAttachment(id, response);
    }

    /** 分页查询供货组合，校验权限及参数 -> 交领域服务处理，冲突由统一异常链返回。 */
    @GetMapping("/page")
    @SaCheckPermission(value = {"srm:relation:query"}, type = "admin")
    @Operation(summary = "分页查询供货组合")
    public ResponseDTO<PageResult<RelationVO>> queryPage(@Valid @ModelAttribute RelationQueryDTO query) {
        // 执行分页查询供货组合并保留业务权限边界。
        return ResponseDTO.ok(service.queryPage(query));
    }

    /** 查看供货组合，校验权限及参数 -> 交领域服务处理，冲突由统一异常链返回。 */
    @GetMapping("/{id}")
    @SaCheckPermission(value = {"srm:relation:query"}, type = "admin")
    @Operation(summary = "查看供货组合")
    public ResponseDTO<RelationVO> queryDetail(@PathVariable Long id) {
        // 执行查看供货组合并保留业务权限边界。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /** 查询同档供货组合，校验权限及参数 -> 交领域服务处理，冲突由统一异常链返回。 */
    @GetMapping("/archive/{archiveId}")
    @SaCheckPermission(value = {"srm:relation:query"}, type = "admin")
    @Operation(summary = "查询同档供货组合")
    public ResponseDTO<List<RelationVO>> queryArchive(@PathVariable Long archiveId) {
        // 执行查询同档供货组合并保留业务权限边界。
        return ResponseDTO.ok(service.queryArchive(archiveId));
    }

    /** 检查供货组合影响，校验权限及参数 -> 交领域服务处理，冲突由统一异常链返回。 */
    @GetMapping("/{id}/impact")
    @SaCheckPermission(value = {"srm:relation:query"}, type = "admin")
    @Operation(summary = "检查供货组合影响")
    public ResponseDTO<RelationChangeVO> queryImpact(@PathVariable Long id) {
        // 执行检查供货组合影响并保留业务权限边界。
        return ResponseDTO.ok(service.queryImpact(id));
    }

    /** 分页查询供货组合变更，校验权限及参数 -> 交领域服务处理，冲突由统一异常链返回。 */
    @GetMapping("/changes/page")
    @SaCheckPermission(value = {"srm:relation:query"}, type = "admin")
    @Operation(summary = "分页查询供货组合变更")
    public ResponseDTO<PageResult<RelationChangeVO>> queryChanges(@Valid @ModelAttribute RelationChangeQueryDTO query) {
        // 执行分页查询供货组合变更并保留业务权限边界。
        return ResponseDTO.ok(service.queryChanges(query));
    }

    /** 查看组合变更申请，校验权限及参数 -> 交领域服务处理，冲突由统一异常链返回。 */
    @GetMapping("/changes/{id}")
    @SaCheckPermission(value = {"srm:relation:query"}, type = "admin")
    @Operation(summary = "查看组合变更申请")
    public ResponseDTO<RelationChangeVO> queryChange(@PathVariable Long id) {
        // 执行查看组合变更申请并保留业务权限边界。
        return ResponseDTO.ok(service.queryChange(id));
    }

    /** 修改供货组合说明，校验权限及参数 -> 交领域服务处理，冲突由统一异常链返回。 */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"srm:relation:query", "srm:relation:update"}, type = "admin")
    @Operation(summary = "修改供货组合说明")
    public ResponseDTO<Void> update(@Valid @RequestBody RelationUpdateDTO input) {
        // 执行修改供货组合说明并保留业务权限边界。
        service.update(input);
        return ResponseDTO.ok();
    }

    /** 追加分类，校验权限及参数 -> 交领域服务处理，冲突由统一异常链返回。 */
    @PostMapping("/changes/addition")
    @RepeatSubmit
    @SaCheckPermission(value = {"srm:relation:query", "srm:relation:add"}, type = "admin")
    @Operation(summary = "追加分类")
    public ResponseDTO<String> createAddition(@Valid @RequestBody RelationChangeAddDTO input) {
        // 执行追加分类并保留业务权限边界。
        return ResponseDTO.ok(service.create(input, RelationAction.ADD));
    }

    /** 切换主要分类，校验权限及参数 -> 交领域服务处理，冲突由统一异常链返回。 */
    @PostMapping("/changes/primary")
    @RepeatSubmit
    @SaCheckPermission(value = {"srm:relation:query", "srm:relation:primary"}, type = "admin")
    @Operation(summary = "切换主要分类")
    public ResponseDTO<String> createPrimary(@Valid @RequestBody RelationChangeAddDTO input) {
        // 执行切换主要分类并保留业务权限边界。
        return ResponseDTO.ok(service.create(input, RelationAction.PRIMARY));
    }

    /** 解除分类，校验权限及参数 -> 交领域服务处理，冲突由统一异常链返回。 */
    @PostMapping("/changes/removal")
    @RepeatSubmit
    @SaCheckPermission(value = {"srm:relation:query", "srm:relation:remove"}, type = "admin")
    @Operation(summary = "解除分类")
    public ResponseDTO<String> createRemoval(@Valid @RequestBody RelationChangeAddDTO input) {
        // 执行解除分类并保留业务权限边界。
        return ResponseDTO.ok(service.create(input, RelationAction.REMOVE));
    }

    /** 恢复分类，校验权限及参数 -> 交领域服务处理，冲突由统一异常链返回。 */
    @PostMapping("/changes/restoration")
    @RepeatSubmit
    @SaCheckPermission(value = {"srm:relation:query", "srm:relation:restore"}, type = "admin")
    @Operation(summary = "恢复分类")
    public ResponseDTO<String> createRestoration(@Valid @RequestBody RelationChangeAddDTO input) {
        // 执行恢复分类并保留业务权限边界。
        return ResponseDTO.ok(service.create(input, RelationAction.RESTORE));
    }

    /** 变更合作状态，校验权限及参数 -> 交领域服务处理，冲突由统一异常链返回。 */
    @PostMapping("/changes/state")
    @RepeatSubmit
    @SaCheckPermission(value = {"srm:relation:query", "srm:relation:state"}, type = "admin")
    @Operation(summary = "变更合作状态")
    public ResponseDTO<String> createState(@Valid @RequestBody RelationChangeAddDTO input) {
        // 执行变更合作状态并保留业务权限边界。
        return ResponseDTO.ok(service.create(input, RelationAction.STATE));
    }

    /** 发起维护人交接，校验权限及参数 -> 交领域服务处理，冲突由统一异常链返回。 */
    @PostMapping("/changes/transfer")
    @RepeatSubmit
    @SaCheckPermission(value = {"srm:relation:query", "srm:relation:transfer"}, type = "admin")
    @Operation(summary = "发起维护人交接")
    public ResponseDTO<String> createTransfer(@Valid @RequestBody RelationChangeAddDTO input) {
        // 执行发起维护人交接并保留业务权限边界。
        return ResponseDTO.ok(service.create(input, RelationAction.TRANSFER));
    }

    /** 审批组合变更，校验权限及参数 -> 交领域服务处理，冲突由统一异常链返回。 */
    @PutMapping("/decision")
    @RepeatSubmit
    @SaCheckPermission(value = {"srm:relation:query", "srm:relation:approve"}, type = "admin")
    @Operation(summary = "审批组合变更")
    public ResponseDTO<Void> updateDecision(@Valid @RequestBody RelationChangeUpdateDTO input) {
        // 执行审批组合变更并保留业务权限边界。
        service.decide(input, false);
        return ResponseDTO.ok();
    }

    /** 确认维护人交接，校验权限及参数 -> 交领域服务处理，冲突由统一异常链返回。 */
    @PutMapping("/acceptance")
    @RepeatSubmit
    @SaCheckPermission(value = {"srm:relation:query", "srm:relation:accept"}, type = "admin")
    @Operation(summary = "确认维护人交接")
    public ResponseDTO<Void> updateAcceptance(@Valid @RequestBody RelationChangeUpdateDTO input) {
        // 执行确认维护人交接并保留业务权限边界。
        service.decide(input, true);
        return ResponseDTO.ok();
    }

    /** 撤回组合申请，校验权限及参数 -> 交领域服务处理，冲突由统一异常链返回。 */
    @PutMapping("/withdrawal")
    @RepeatSubmit
    @SaCheckPermission(value = {"srm:relation:query", "srm:relation:withdraw"}, type = "admin")
    @Operation(summary = "撤回组合申请")
    public ResponseDTO<Void> updateWithdrawal(@Valid @RequestBody RelationChangeUpdateDTO input) {
        // 执行撤回组合申请并保留业务权限边界。
        service.withdraw(input);
        return ResponseDTO.ok();
    }
}
