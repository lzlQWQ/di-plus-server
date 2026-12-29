package com.diluxue.diplus.boot.module.business.basic.contract.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.dto.BasicAgreementAddDTO;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.dto.BasicAgreementQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.dto.BasicAgreementUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.vo.BasicAgreementVO;
import com.diluxue.diplus.boot.module.business.basic.contract.service.BasicAgreementService;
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

/** 往来框架协议业务接口。 */
@RestController
@RequiredArgsConstructor
@Tag(name = "基础档案·往来框架协议")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/basic/agreement")
public class BasicAgreementController {
    private final BasicAgreementService service;

    /** 分页查询往来框架协议。校验权限及输入 -> 领域服务复核 -> 返回授权结果。 */
    @GetMapping("/page")
    @SaCheckPermission(value = {"basic:agreement:query"}, type = "admin")
    @Operation(summary = "分页查询往来框架协议")
    public ResponseDTO<PageResult<BasicAgreementVO>> queryPage(@Valid @ModelAttribute BasicAgreementQueryDTO query) {
        // 来源范围和业务状态由服务复核。
        return ResponseDTO.ok(service.queryPage(query));
    }

    /** 查看往来框架协议。校验权限及输入 -> 领域服务复核 -> 返回授权结果。 */
    @GetMapping("/{id}")
    @SaCheckPermission(value = {"basic:agreement:query"}, type = "admin")
    @Operation(summary = "查看往来框架协议")
    public ResponseDTO<BasicAgreementVO> queryDetail(@PathVariable Long id) {
        // 来源范围和业务状态由服务复核。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /** 新增往来框架协议。校验权限及输入 -> 领域服务复核 -> 返回授权结果。 */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"basic:agreement:query", "basic:agreement:add"}, type = "admin")
    @Operation(summary = "新增往来框架协议")
    public ResponseDTO<String> create(@Valid @RequestBody BasicAgreementAddDTO input) {
        // 来源范围和业务状态由服务复核。
        return ResponseDTO.ok(service.create(input));
    }

    /** 修改往来框架协议。校验权限及输入 -> 领域服务复核 -> 返回授权结果。 */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"basic:agreement:query", "basic:agreement:update"}, type = "admin")
    @Operation(summary = "修改往来框架协议")
    public ResponseDTO<Void> update(@Valid @RequestBody BasicAgreementUpdateDTO input) {
        // 来源范围和业务状态由服务复核。
        service.update(input);
        return ResponseDTO.ok();
    }

    /** 复制往来框架协议。校验权限及输入 -> 领域服务复核 -> 返回授权结果。 */
    @GetMapping("/{id}/copy")
    @SaCheckPermission(value = {"basic:agreement:query", "basic:agreement:add", "basic:agreement:copy"}, type = "admin")
    @Operation(summary = "复制往来框架协议")
    public ResponseDTO<BasicAgreementVO> queryCopy(@PathVariable Long id) {
        // 来源范围和业务状态由服务复核。
        return ResponseDTO.ok(service.copy(id));
    }

    /** 审核往来框架协议。校验权限及输入 -> 领域服务复核 -> 返回授权结果。 */
    @PutMapping("/approve")
    @RepeatSubmit
    @SaCheckPermission(value = {"basic:agreement:query", "basic:agreement:approve"}, type = "admin")
    @Operation(summary = "审核往来框架协议")
    public ResponseDTO<Void> executeApprove(@Valid @RequestBody BasicAgreementUpdateDTO.Action input) {
        // 来源范围和业务状态由服务复核。
        service.review(input, true);
        return ResponseDTO.ok();
    }

    /** 撤审往来框架协议。校验权限及输入 -> 领域服务复核 -> 返回授权结果。 */
    @PutMapping("/unapprove")
    @RepeatSubmit
    @SaCheckPermission(value = {"basic:agreement:query", "basic:agreement:unapprove"}, type = "admin")
    @Operation(summary = "撤审往来框架协议")
    public ResponseDTO<Void> executeUnapprove(@Valid @RequestBody BasicAgreementUpdateDTO.Action input) {
        // 来源范围和业务状态由服务复核。
        service.review(input, false);
        return ResponseDTO.ok();
    }
}
