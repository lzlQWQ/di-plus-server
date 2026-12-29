package com.diluxue.diplus.boot.module.business.basic.purpose.controller.admin;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.basic.purpose.domain.dto.BasicPurposeAddDTO;
import com.diluxue.diplus.boot.module.business.basic.purpose.domain.dto.BasicPurposeUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.purpose.domain.dto.query.BasicPurposeQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.purpose.domain.vo.BasicPurposeVO;
import com.diluxue.diplus.boot.module.business.basic.purpose.service.BasicPurposeService;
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
 * 结算用途管理入口。
 * @author Codex
 * @since 2026/12/29
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "基础档案·结算用途")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/basic/purpose")
public class BasicPurposeController {

    private final BasicPurposeService service;

    /** 步骤一 -> 校验入口权限和参数 -> 步骤二 -> 分页查询结算用途，失败由统一异常处理。 */
    @GetMapping("/page")
    @SaCheckPermission(value = {"basic:purpose:query"}, type = "admin")
    @Operation(summary = "分页查询结算用途")
    public ResponseDTO<PageResult<BasicPurposeVO>> queryPage(@Valid @ModelAttribute BasicPurposeQueryDTO query) {
        // 领域服务复核业务与数据权限。
        return ResponseDTO.ok(service.queryPage(query));
    }

    /** 步骤一 -> 校验入口权限和参数 -> 步骤二 -> 查看结算用途，失败由统一异常处理。 */
    @GetMapping("/{id}")
    @SaCheckPermission(value = {"basic:purpose:query"}, type = "admin")
    @Operation(summary = "查看结算用途")
    public ResponseDTO<BasicPurposeVO> queryDetail(@PathVariable Long id) {
        // 领域服务复核业务与数据权限。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /** 步骤一 -> 校验入口权限和参数 -> 步骤二 -> 新建结算用途，失败由统一异常处理。 */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"basic:purpose:query", "basic:purpose:add"}, type = "admin")
    @Operation(summary = "新建结算用途")
    public ResponseDTO<String> create(@Valid @RequestBody BasicPurposeAddDTO input) {
        // 领域服务复核业务与数据权限。
        return ResponseDTO.ok(service.create(input));
    }

    /** 步骤一 -> 校验入口权限和参数 -> 步骤二 -> 修改结算用途，失败由统一异常处理。 */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"basic:purpose:query", "basic:purpose:update"}, type = "admin")
    @Operation(summary = "修改结算用途")
    public ResponseDTO<Void> update(@Valid @RequestBody BasicPurposeUpdateDTO input) {
        // 领域服务复核业务与数据权限。
        service.update(input);
        return ResponseDTO.ok();
    }

    /** 步骤一 -> 校验入口权限和参数 -> 步骤二 -> 删除结算用途，失败由统一异常处理。 */
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"basic:purpose:query", "basic:purpose:delete"}, type = "admin")
    @Operation(summary = "删除结算用途")
    public ResponseDTO<Void> delete(@Valid @RequestBody BasicPurposeUpdateDTO.Action input) {
        // 领域服务复核业务与数据权限。
        service.delete(input);
        return ResponseDTO.ok();
    }

    /** 步骤一 -> 核对查询和审计权限 -> 步骤二 -> 仅返回本单的脱敏动作。 */
    @GetMapping("/{id}/history")
    @SaCheckPermission(value = {"basic:purpose:query", "support:dataChangeLog:query"}, type = "admin")
    @Operation(summary = "查询结算用途变更记录")
    public ResponseDTO<List<BasicPurposeVO.History>> queryHistory(@PathVariable Long id) {
        return ResponseDTO.ok(service.queryHistory(id));
    }
}
