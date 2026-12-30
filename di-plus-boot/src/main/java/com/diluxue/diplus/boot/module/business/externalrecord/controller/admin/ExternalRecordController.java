package com.diluxue.diplus.boot.module.business.externalrecord.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.dto.ExternalRecordActionDTO;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.dto.ExternalRecordAddDTO;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.dto.ExternalRecordEditDTO;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.dto.ExternalRecordUpdateDTO;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.dto.query.ExternalRecordQueryDTO;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.vo.ExternalRecordModuleVO;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.vo.ExternalRecordVO;
import com.diluxue.diplus.boot.module.business.externalrecord.service.ExternalRecordService;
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
 * 外部已办记录。网页可按字段更正资料，开放应用按模块和动作独立授权。
 *
 * @author lzl
 * @since 2026/12/30
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "外部已办记录")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/external-record")
public class ExternalRecordController {

    /** 外部已办记录服务。 */
    private final ExternalRecordService service;

    /**
     * 查询外部已办业务模块。
     * 执行流程：步骤一 -> 校验查看权限 -> 步骤二 -> 按业务可见范围读取。
     *
     * @return 可见业务模块列表
     */
    @GetMapping("/modules")
    @SaCheckPermission(value = "system:externalRecord:query", type = "admin")
    @Operation(summary = "查询外部已办业务模块")
    public ResponseDTO<List<ExternalRecordModuleVO>> queryModules() {
        // 由服务层统一限定可访问模块。
        return ResponseDTO.ok(service.modules());
    }

    /**
     * 分页查询外部已办记录。
     * 执行流程：步骤一 -> 校验查看权限及参数 -> 步骤二 -> 按业务可见范围读取。
     *
     * @param kind 业务模块
     * @param query 分页与筛选条件
     * @return 已授权记录及总数
     */
    @GetMapping("/{kind}/page")
    @SaCheckPermission(value = "system:externalRecord:query", type = "admin")
    @Operation(summary = "分页查询外部已办记录")
    public ResponseDTO<PageResult<ExternalRecordVO>> queryPage(@PathVariable String kind, @Valid @ModelAttribute ExternalRecordQueryDTO query) {
        // 由服务层统一限定可访问模块。
        return ResponseDTO.ok(service.queryPage(kind, query));
    }

    /**
     * 查询外部已办详情。
     * 执行流程：步骤一 -> 校验查看权限及参数 -> 步骤二 -> 按业务可见范围读取。
     *
     * @param kind 业务模块
     * @param id 已办记录主键
     * @return 已授权记录及明细
     */
    @GetMapping("/{kind}/{id}")
    @SaCheckPermission(value = "system:externalRecord:query", type = "admin")
    @Operation(summary = "查询外部已办详情")
    public ResponseDTO<ExternalRecordVO> queryDetail(@PathVariable String kind, @PathVariable Long id) {
        // 由服务层统一限定可访问模块。
        return ResponseDTO.ok(service.queryDetail(kind, id));
    }

    /**
     * 新增外部已办记录。
     * 执行流程：步骤一 -> 校验应用操作权限及参数 -> 步骤二 -> 核验来源和版本后受理。
     *
     * @param kind 业务模块
     * @param input 来源版本和办结资料
     * @return 当前来源键对应的已办记录主键
     */
    @PostMapping("/{kind}")
    @RepeatSubmit
    @SaCheckPermission(value = {"system:externalRecord:query", "system:externalRecord:add"}, type = "admin")
    @Operation(summary = "新增外部已办记录")
    public ResponseDTO<String> add(@PathVariable String kind, @Valid @RequestBody ExternalRecordAddDTO input) {
        // 服务层仅接受已完成应用身份绑定的请求。
        return ResponseDTO.ok(service.add(kind, input));
    }

    /**
     * 更正外部已办记录。
     * 执行流程：步骤一 -> 校验应用操作权限及参数 -> 步骤二 -> 核验来源和版本后受理。
     *
     * @param kind 业务模块
     * @param input 来源版本和办结资料
     * @return 当前来源键对应的已办记录主键
     */
    @PutMapping("/{kind}")
    @RepeatSubmit
    @SaCheckPermission(value = {"system:externalRecord:query", "system:externalRecord:edit"}, type = "admin")
    @Operation(summary = "更正外部已办记录")
    public ResponseDTO<String> update(@PathVariable String kind, @Valid @RequestBody ExternalRecordEditDTO input) {
        // 服务层仅接受已完成应用身份绑定的请求。
        return ResponseDTO.ok(service.edit(kind, input));
    }

    /**
     * 本地更正已办资料。验证查询与更正权限后，按原模块和本地版本更新。
     *
     * @param kind 已办所属业务模块
     * @param input 本地主键、版本和本次更正项
     * @return 更正后的本地记录主键
     */
    @PutMapping("/{kind}/local")
    @RepeatSubmit
    @SaCheckPermission(value = {"system:externalRecord:query", "system:externalRecord:edit"}, type = "admin")
    @Operation(summary = "本地更正外部已办资料")
    public ResponseDTO<String> updateLocal(@PathVariable String kind, @Valid @RequestBody ExternalRecordUpdateDTO input) {
        // 与来源更正入口隔离，网页既不提交也不改变来源标识。
        return ResponseDTO.ok(service.updateLocal(kind, input));
    }

    /**
     * 撤销外部已办记录。
     * 执行流程：步骤一 -> 校验应用操作权限及参数 -> 步骤二 -> 核验来源和版本后受理。
     *
     * @param kind 业务模块
     * @param input 来源版本和变更原因
     * @return 当前来源键对应的已办记录主键
     */
    @PutMapping("/{kind}/withdrawal")
    @RepeatSubmit
    @SaCheckPermission(value = {"system:externalRecord:query", "system:externalRecord:withdraw"}, type = "admin")
    @Operation(summary = "撤销外部已办记录")
    public ResponseDTO<String> updateWithdrawal(@PathVariable String kind, @Valid @RequestBody ExternalRecordActionDTO input) {
        // 服务层仅接受已完成应用身份绑定的请求。
        return ResponseDTO.ok(service.withdraw(kind, input));
    }

    /**
     * 恢复外部已办记录。
     * 执行流程：步骤一 -> 校验应用操作权限及参数 -> 步骤二 -> 核验来源和版本后受理。
     *
     * @param kind 业务模块
     * @param input 来源版本和变更原因
     * @return 当前来源键对应的已办记录主键
     */
    @PutMapping("/{kind}/restoration")
    @RepeatSubmit
    @SaCheckPermission(value = {"system:externalRecord:query", "system:externalRecord:restore"}, type = "admin")
    @Operation(summary = "恢复外部已办记录")
    public ResponseDTO<String> updateRestoration(@PathVariable String kind, @Valid @RequestBody ExternalRecordActionDTO input) {
        // 服务层仅接受已完成应用身份绑定的请求。
        return ResponseDTO.ok(service.restore(kind, input));
    }
}
