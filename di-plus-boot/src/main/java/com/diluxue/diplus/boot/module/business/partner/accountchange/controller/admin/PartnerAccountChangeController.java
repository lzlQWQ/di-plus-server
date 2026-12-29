package com.diluxue.diplus.boot.module.business.partner.accountchange.controller.admin;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.partner.accountchange.domain.dto.PartnerAccountChangeAddDTO;
import com.diluxue.diplus.boot.module.business.partner.accountchange.domain.dto.PartnerAccountChangeUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.accountchange.domain.dto.query.PartnerAccountChangeQueryDTO;
import com.diluxue.diplus.boot.module.business.partner.accountchange.domain.vo.PartnerAccountChangeVO;
import com.diluxue.diplus.boot.module.business.partner.accountchange.service.PartnerAccountChangeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 收款账户变更管理入口。
 * @author Codex
 * @since 2026/12/29
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "往来单位·收款账户变更")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/partner/account-change")
public class PartnerAccountChangeController {

    private final PartnerAccountChangeService service;

    /** 步骤一 -> 校验入口权限和参数 -> 步骤二 -> 分页查询收款账户变更，失败由统一异常处理。 */
    @GetMapping("/page")
    @SaCheckPermission(value = {"partner:accountChange:query"}, type = "admin")
    @Operation(summary = "分页查询收款账户变更")
    public ResponseDTO<PageResult<PartnerAccountChangeVO>> queryPage(@Valid @ModelAttribute PartnerAccountChangeQueryDTO query) {
        // 领域服务复核业务与数据权限。
        return ResponseDTO.ok(service.queryPage(query));
    }

    /** 步骤一 -> 校验入口权限和参数 -> 步骤二 -> 查看收款账户变更，失败由统一异常处理。 */
    @GetMapping("/{id}")
    @SaCheckPermission(value = {"partner:accountChange:query"}, type = "admin")
    @Operation(summary = "查看收款账户变更")
    public ResponseDTO<PartnerAccountChangeVO> queryDetail(@PathVariable Long id) {
        // 领域服务复核业务与数据权限。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /** 步骤一 -> 校验入口权限和参数 -> 步骤二 -> 新建收款账户变更，失败由统一异常处理。 */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"partner:accountChange:query", "partner:accountChange:add"}, type = "admin")
    @Operation(summary = "新建收款账户变更")
    public ResponseDTO<String> create(@Valid @RequestBody PartnerAccountChangeAddDTO input) {
        // 领域服务复核业务与数据权限。
        return ResponseDTO.ok(service.create(input));
    }

    /** 步骤一 -> 校验入口权限和参数 -> 步骤二 -> 修改收款账户变更，失败由统一异常处理。 */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"partner:accountChange:query", "partner:accountChange:update"}, type = "admin")
    @Operation(summary = "修改收款账户变更")
    public ResponseDTO<Void> update(@Valid @RequestBody PartnerAccountChangeUpdateDTO input) {
        // 领域服务复核业务与数据权限。
        service.update(input);
        return ResponseDTO.ok();
    }

    /** 步骤一 -> 校验入口权限和参数 -> 步骤二 -> 删除收款账户变更，失败由统一异常处理。 */
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"partner:accountChange:query", "partner:accountChange:delete"}, type = "admin")
    @Operation(summary = "删除收款账户变更")
    public ResponseDTO<Void> delete(@Valid @RequestBody PartnerAccountChangeUpdateDTO.Action input) {
        // 领域服务复核业务与数据权限。
        service.delete(input);
        return ResponseDTO.ok();
    }

    /** 步骤一 -> 校验入口权限和参数 -> 步骤二 -> 审核收款账户变更，失败由统一异常处理。 */
    @PutMapping("/approval")
    @RepeatSubmit
    @SaCheckPermission(value = {"partner:accountChange:query", "partner:accountChange:approve"}, type = "admin")
    @Operation(summary = "审核收款账户变更")
    public ResponseDTO<Void> executeApprove(@Valid @RequestBody PartnerAccountChangeUpdateDTO.Action input) {
        // 领域服务复核业务与数据权限。
        service.approve(input);
        return ResponseDTO.ok();
    }

    /** 步骤一 -> 校验入口权限和参数 -> 步骤二 -> 撤审收款账户变更，失败由统一异常处理。 */
    @PutMapping("/revocation")
    @RepeatSubmit
    @SaCheckPermission(value = {"partner:accountChange:query", "partner:accountChange:revoke"}, type = "admin")
    @Operation(summary = "撤审收款账户变更")
    public ResponseDTO<Void> executeRevoke(@Valid @RequestBody PartnerAccountChangeUpdateDTO.Action input) {
        // 领域服务复核业务与数据权限。
        service.revoke(input);
        return ResponseDTO.ok();
    }

    /** 步骤一 -> 核对查询和审计权限 -> 步骤二 -> 仅返回本单的脱敏动作。 */
    @GetMapping("/{id}/history")
    @SaCheckPermission(value = {"partner:accountChange:query", "support:dataChangeLog:query"}, type = "admin")
    @Operation(summary = "查询收款账户变更变更记录")
    public ResponseDTO<List<PartnerAccountChangeVO.History>> queryHistory(@PathVariable Long id) {
        return ResponseDTO.ok(service.queryHistory(id));
    }

    /** 校验原文操作权 -> 按当前单据范围返回两侧账号。 */
    @GetMapping("/{id}/plaintext")
    @SaCheckPermission(value = {"partner:accountChange:query", "partner:accountChange:plaintext"}, type = "admin")
    @Operation(summary = "查看变更前后收款账号原文")
    public ResponseDTO<PartnerAccountChangeVO> queryPlaintext(@PathVariable Long id) {
        // 复用同一记录范围和字段控制。
        return ResponseDTO.ok(service.queryPlaintext(id));
    }
}
