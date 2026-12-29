package com.diluxue.diplus.boot.module.business.basic.paymethod.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.basic.paymethod.domain.dto.BasicPayMethodAddDTO;
import com.diluxue.diplus.boot.module.business.basic.paymethod.domain.dto.BasicPayMethodUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.paymethod.domain.dto.query.BasicPayMethodQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.paymethod.domain.vo.BasicPayMethodVO;
import com.diluxue.diplus.boot.module.business.basic.paymethod.service.BasicPayMethodService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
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
 * 付款方式管理入口。
 * @author Codex
 * @since 2026/12/29
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "基础档案·付款方式")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/basic/pay-method")
public class BasicPayMethodController {

    private final BasicPayMethodService service;

    /** 步骤一 -> 校验入口权限和参数 -> 步骤二 -> 分页查询付款方式，失败由统一异常处理。 */
    @GetMapping("/page")
    @SaCheckPermission(value = {"basic:payMethod:query"}, type = "admin")
    @Operation(summary = "分页查询付款方式")
    public ResponseDTO<PageResult<BasicPayMethodVO>> queryPage(@Valid @ModelAttribute BasicPayMethodQueryDTO query) {
        // 领域服务复核业务与数据权限。
        return ResponseDTO.ok(service.queryPage(query));
    }

    /** 步骤一 -> 校验入口权限和参数 -> 步骤二 -> 查看付款方式，失败由统一异常处理。 */
    @GetMapping("/{id}")
    @SaCheckPermission(value = {"basic:payMethod:query"}, type = "admin")
    @Operation(summary = "查看付款方式")
    public ResponseDTO<BasicPayMethodVO> queryDetail(@PathVariable Long id) {
        // 领域服务复核业务与数据权限。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /** 步骤一 -> 校验入口权限和参数 -> 步骤二 -> 新建付款方式，失败由统一异常处理。 */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"basic:payMethod:query", "basic:payMethod:add"}, type = "admin")
    @Operation(summary = "新建付款方式")
    public ResponseDTO<String> create(@Valid @RequestBody BasicPayMethodAddDTO input) {
        // 领域服务复核业务与数据权限。
        return ResponseDTO.ok(service.create(input));
    }

    /** 步骤一 -> 校验入口权限和参数 -> 步骤二 -> 修改付款方式，失败由统一异常处理。 */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"basic:payMethod:query", "basic:payMethod:update"}, type = "admin")
    @Operation(summary = "修改付款方式")
    public ResponseDTO<Void> update(@Valid @RequestBody BasicPayMethodUpdateDTO input) {
        // 领域服务复核业务与数据权限。
        service.update(input);
        return ResponseDTO.ok();
    }

    /** 步骤一 -> 校验入口权限和参数 -> 步骤二 -> 删除付款方式，失败由统一异常处理。 */
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"basic:payMethod:query", "basic:payMethod:delete"}, type = "admin")
    @Operation(summary = "删除付款方式")
    public ResponseDTO<Void> delete(@Valid @RequestBody BasicPayMethodUpdateDTO.Action input) {
        // 领域服务复核业务与数据权限。
        service.delete(input);
        return ResponseDTO.ok();
    }

    /** 步骤一 -> 校验入口权限和参数 -> 步骤二 -> 选择上级付款方式，失败由统一异常处理。 */
    @GetMapping("/categories")
    @SaCheckPermission(value = {"basic:payMethod:query"}, type = "admin")
    @Operation(summary = "选择上级付款方式")
    public ResponseDTO<List<BasicPayMethodVO>> queryCategories() {
        // 领域服务复核业务与数据权限。
        return ResponseDTO.ok(service.queryCategories());
    }

    /** 步骤一 -> 校验入口权限和参数 -> 步骤二 -> 移动付款方式，失败由统一异常处理。 */
    @PutMapping("/position")
    @RepeatSubmit
    @SaCheckPermission(value = {"basic:payMethod:query", "basic:payMethod:move"}, type = "admin")
    @Operation(summary = "移动付款方式")
    public ResponseDTO<Void> updatePosition(@Valid @RequestBody BasicPayMethodUpdateDTO.Position input) {
        // 领域服务复核业务与数据权限。
        service.move(input);
        return ResponseDTO.ok();
    }

    /** 步骤一 -> 核对查询和审计权限 -> 步骤二 -> 仅返回本单的脱敏动作。 */
    @GetMapping("/{id}/history")
    @SaCheckPermission(value = {"basic:payMethod:query", "support:dataChangeLog:query"}, type = "admin")
    @Operation(summary = "查询付款方式变更记录")
    public ResponseDTO<List<BasicPayMethodVO.History>> queryHistory(@PathVariable Long id) {
        return ResponseDTO.ok(service.queryHistory(id));
    }
}
