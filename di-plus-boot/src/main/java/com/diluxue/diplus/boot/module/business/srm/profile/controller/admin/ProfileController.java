package com.diluxue.diplus.boot.module.business.srm.profile.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.dto.ProfileAddDTO;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.dto.ProfileAdmissionDTO;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.dto.ProfileUpdateDTO;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.dto.ProfileQueryDTO;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.dto.ProfileChangeQueryDTO;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.vo.ProfileVO;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.vo.ProfileChangeVO;
import com.diluxue.diplus.boot.module.business.srm.profile.service.ProfileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 供方资料准入及变更。每个入口独立登记开放平台授权。
 * @author DiPlus
 * @since 2026/12/29
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/srm/profile")
@Tag(name = "供方准入与变更")
@OperateLog(recordResponseData = false)
public class ProfileController {
    private final ProfileService service;

    /** 查询供方准入档案。校验入口 -> 执行业务 -> 包装响应。 */
    @GetMapping("/page")
    @Operation(summary = "查询供方准入档案")
    @SaCheckPermission(value = "srm:profile:query", type = "admin")
    public ResponseDTO<PageResult<ProfileVO>> queryPage(@Valid @ModelAttribute ProfileQueryDTO query) {
        // 委托服务查询供方准入档案并返回授权视图。
        return ResponseDTO.ok(service.queryPage(query));
    }

    /** 查看供方资料及影响范围。校验入口 -> 执行业务 -> 包装响应。 */
    @GetMapping("/{id}")
    @Operation(summary = "查看供方资料及影响范围")
    @SaCheckPermission(value = "srm:profile:query", type = "admin")
    public ResponseDTO<ProfileVO> queryDetail(@PathVariable Long id, @RequestParam Integer archiveType) {
        // 委托服务查看供方资料及影响范围并返回授权视图。
        return ResponseDTO.ok(service.queryDetail(id, archiveType));
    }

    /** 查询准入与变更申请。校验入口 -> 执行业务 -> 包装响应。 */
    @GetMapping("/changes/page")
    @Operation(summary = "查询准入与变更申请")
    @SaCheckPermission(value = "srm:profile:query", type = "admin")
    public ResponseDTO<PageResult<ProfileChangeVO>> queryChangePage(@Valid @ModelAttribute ProfileChangeQueryDTO query) {
        // 委托服务查询准入与变更申请并返回授权视图。
        return ResponseDTO.ok(service.queryChangePage(query));
    }

    /** 查看申请前后对比。校验入口 -> 执行业务 -> 包装响应。 */
    @GetMapping("/changes/{id}")
    @Operation(summary = "查看申请前后对比")
    @SaCheckPermission(value = "srm:profile:query", type = "admin")
    public ResponseDTO<ProfileChangeVO> queryChange(@PathVariable Long id) {
        // 委托服务查看申请前后对比并返回授权视图。
        return ResponseDTO.ok(service.queryChange(id));
    }

    /** 发起供方准入。校验入口 -> 执行业务 -> 包装响应。 */
    @PostMapping("/admissions")
    @RepeatSubmit
    @Operation(summary = "发起供方准入")
    @SaCheckPermission(value = "srm:profile:admit", type = "admin")
    public ResponseDTO<String> createAdmission(@Valid @RequestBody ProfileAdmissionDTO input) {
        // 委托服务发起供方准入并返回申请主键。
        return ResponseDTO.ok(String.valueOf(service.createAdmission(input)));
    }

    /** 发起资料变更。校验入口 -> 执行业务 -> 包装响应。 */
    @PostMapping("/changes")
    @RepeatSubmit
    @Operation(summary = "发起资料变更")
    @SaCheckPermission(value = "srm:profile:change", type = "admin")
    public ResponseDTO<String> createChange(@Valid @RequestBody ProfileAddDTO input) {
        // 委托服务发起资料变更并返回申请主键。
        return ResponseDTO.ok(String.valueOf(service.createChange(input)));
    }

    /** 发起整档启停或清退。校验入口 -> 执行业务 -> 包装响应。 */
    @PostMapping("/statuses")
    @RepeatSubmit
    @Operation(summary = "发起整档启停或清退")
    @SaCheckPermission(value = "srm:profile:status", type = "admin")
    public ResponseDTO<String> createStatus(@Valid @RequestBody ProfileAddDTO input) {
        // 委托服务发起整档启停或清退并返回申请主键。
        return ResponseDTO.ok(String.valueOf(service.createStatus(input)));
    }

    /** 总监审批档案申请。校验入口 -> 执行业务 -> 包装响应。 */
    @PutMapping("/decision")
    @RepeatSubmit
    @Operation(summary = "总监审批档案申请")
    @SaCheckPermission(value = "srm:profile:approve", type = "admin")
    public ResponseDTO<Void> updateDecision(@Valid @RequestBody ProfileUpdateDTO input) {
        // 委托服务总监审批档案申请并返回空结果。
        service.updateDecision(input);
        return ResponseDTO.ok();
    }

    /** 财务复核票据资料。校验入口 -> 执行业务 -> 包装响应。 */
    @PutMapping("/finance")
    @RepeatSubmit
    @Operation(summary = "财务复核票据资料")
    @SaCheckPermission(value = "srm:profile:finance", type = "admin")
    public ResponseDTO<Void> updateFinance(@Valid @RequestBody ProfileUpdateDTO input) {
        // 委托服务财务复核票据资料并返回空结果。
        service.updateFinance(input);
        return ResponseDTO.ok();
    }

    /** 撤回本人档案申请。校验入口 -> 执行业务 -> 包装响应。 */
    @PutMapping("/withdrawal")
    @RepeatSubmit
    @Operation(summary = "撤回本人档案申请")
    @SaCheckPermission(value = "srm:profile:withdraw", type = "admin")
    public ResponseDTO<Void> updateWithdrawal(@Valid @RequestBody ProfileUpdateDTO input) {
        // 委托服务撤回本人档案申请并返回空结果。
        service.updateWithdrawal(input);
        return ResponseDTO.ok();
    }

    /** 修改准入动态资料。校验入口 -> 执行业务 -> 包装响应。 */
    @PutMapping
    @RepeatSubmit
    @Operation(summary = "修改准入动态资料")
    @SaCheckPermission(value = "srm:profile:change", type = "admin")
    public ResponseDTO<Void> update(@Valid @RequestBody ProfileUpdateDTO input) {
        // 委托服务修改准入动态资料并返回空结果。
        service.update(input);
        return ResponseDTO.ok();
    }
}
