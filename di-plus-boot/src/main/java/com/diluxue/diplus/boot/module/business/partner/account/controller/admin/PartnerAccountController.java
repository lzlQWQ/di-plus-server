package com.diluxue.diplus.boot.module.business.partner.account.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.partner.account.domain.dto.PartnerAccountAddDTO;
import com.diluxue.diplus.boot.module.business.partner.account.domain.dto.PartnerAccountUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.account.domain.vo.PartnerAccountVO;
import com.diluxue.diplus.boot.module.business.partner.account.service.PartnerAccountService;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 往来单位收款账户管理端控制器，按固定 {@code /factory} 与 {@code /supplier} 路由隔离业务身份与操作权限。
 *
 * @author lzl
 * @since 2026/12/23
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "往来单位·收款账户")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/partner")
public class PartnerAccountController {

    private final PartnerAccountService partnerAccountService;

    /**
     * 查询加工厂档案下的有效收款账户列表。
     *
     * <p>执行流程：步骤一 -> 校验加工厂账户查询权 -> 步骤二 -> 传入固定工厂身份查询列表并包装响应。</p>
     *
     * @param id 加工厂档案主键 ID
     * @return 该加工厂全部有效收款账户列表
     */
    @GetMapping("/factory/{id}/accounts")
    @SaCheckPermission(value = "partner:factory:accountQuery", type = "admin")
    @Operation(summary = "查询加工厂收款账户列表")
    public ResponseDTO<List<PartnerAccountVO>> queryFactoryAccounts(@PathVariable Long id) {
        // 固定传入加工厂身份枚举，禁止由客户端参数切换身份
        return ResponseDTO.ok(partnerAccountService.queryList(PartnerArchiveEnum.FACTORY, id));
    }

    /**
     * 新增加工厂收款账户。
     *
     * <p>执行流程：校验防重、工厂账户新建权与受控入参 -> 整批登记成功后按提交顺序返回账户主键。</p>
     *
     * @param input 新增收款账户请求体
     * @return 与请求明细一一对应的账户主键字符串列表
     */
    @PostMapping("/factory/accounts")
    @RepeatSubmit
    @SaCheckPermission(value = "partner:factory:accountCreate", type = "admin")
    @Operation(summary = "新增加工厂收款账户")
    public ResponseDTO<List<String>> createFactoryAccounts(@Valid @RequestBody PartnerAccountAddDTO input) {
        // 仅返回本次新增的主键，不回显银行账号或其他账户资料。
        return ResponseDTO.ok(partnerAccountService.create(PartnerArchiveEnum.FACTORY, input));
    }

    /**
     * 编辑加工厂收款账户（支持单行或批量保存）。
     *
     * <p>执行流程：步骤一 -> 校验防重、工厂账户编辑权与受控入参 -> 步骤二 -> 委托服务事务更新后返回空成功响应。</p>
     *
     * @param input 编辑收款账户请求体
     * @return 空成功响应
     */
    @PutMapping("/factory/accounts")
    @RepeatSubmit
    @SaCheckPermission(value = "partner:factory:accountUpdate", type = "admin")
    @Operation(summary = "编辑加工厂收款账户")
    public ResponseDTO<Void> updateFactoryAccounts(@Valid @RequestBody PartnerAccountUpdateDTO input) {
        // 固定传入加工厂身份枚举执行差异合并与事务更新
        partnerAccountService.update(PartnerArchiveEnum.FACTORY, input);
        return ResponseDTO.ok();
    }

    /**
     * 删除加工厂收款账户。
     *
     * <p>执行流程：步骤一 -> 校验防重、工厂账户删除权与定位参数 -> 步骤二 -> 委托服务事务逻辑删除后返回空成功响应。</p>
     *
     * @param input 删除收款账户请求体
     * @return 空成功响应
     */
    @DeleteMapping("/factory/accounts")
    @RepeatSubmit
    @SaCheckPermission(value = "partner:factory:accountDelete", type = "admin")
    @Operation(summary = "删除加工厂收款账户")
    public ResponseDTO<Void> deleteFactoryAccounts(@Valid @RequestBody PartnerAccountUpdateDTO input) {
        // 固定传入加工厂身份枚举执行整批校验与逻辑删除
        partnerAccountService.delete(PartnerArchiveEnum.FACTORY, input);
        return ResponseDTO.ok();
    }

    /**
     * 启停加工厂收款账户（服务层按目标状态进一步精确校验启用或停用权及状态字段修改权）。
     *
     * <p>执行流程：步骤一 -> 校验防重、工厂账户启停任一入口权与定位参数 ->
     * 步骤二 -> 委托服务层按目标状态严格校验权限与前置状态并条件更新。</p>
     *
     * @param input 启停收款账户请求体
     * @return 空成功响应
     */
    @PutMapping("/factory/accounts/status")
    @RepeatSubmit
    @SaCheckPermission(value = {"partner:factory:accountEnable", "partner:factory:accountDisable"}, mode = SaMode.OR, type = "admin")
    @Operation(summary = "启停加工厂收款账户")
    public ResponseDTO<Void> updateFactoryAccountsStatus(@Valid @RequestBody PartnerAccountUpdateDTO input) {
        // 固定传入加工厂身份枚举，由服务层按目标状态复核精确启停操作权与字段修改权
        partnerAccountService.changeStatus(PartnerArchiveEnum.FACTORY, input);
        return ResponseDTO.ok();
    }

    /**
     * 查询供应商档案下的有效收款账户列表（供应商基本资料选户复用本接口，不按付款业务过滤）。
     *
     * <p>执行流程：步骤一 -> 校验供应商账户查询权 -> 步骤二 -> 传入固定供应商身份查询列表并包装响应。</p>
     *
     * @param id 供应商档案主键 ID
     * @return 该供应商全部有效收款账户列表
     */
    @GetMapping("/supplier/{id}/accounts")
    @SaCheckPermission(value = "partner:supplier:accountQuery", type = "admin")
    @Operation(summary = "查询供应商收款账户列表")
    public ResponseDTO<List<PartnerAccountVO>> querySupplierAccounts(@PathVariable Long id) {
        // 固定传入供应商身份枚举，禁止由客户端参数切换身份
        return ResponseDTO.ok(partnerAccountService.queryList(PartnerArchiveEnum.SUPPLIER, id));
    }

    /**
     * 新增供应商收款账户。
     *
     * <p>执行流程：校验防重、供应商账户新建权与受控入参 -> 整批登记成功后按提交顺序返回账户主键。</p>
     *
     * @param input 新增收款账户请求体
     * @return 与请求明细一一对应的账户主键字符串列表
     */
    @PostMapping("/supplier/accounts")
    @RepeatSubmit
    @SaCheckPermission(value = "partner:supplier:accountCreate", type = "admin")
    @Operation(summary = "新增供应商收款账户")
    public ResponseDTO<List<String>> createSupplierAccounts(@Valid @RequestBody PartnerAccountAddDTO input) {
        // 仅返回本次新增的主键，不回显银行账号或其他账户资料。
        return ResponseDTO.ok(partnerAccountService.create(PartnerArchiveEnum.SUPPLIER, input));
    }

    /**
     * 编辑供应商收款账户（支持单行或批量保存）。
     *
     * <p>执行流程：步骤一 -> 校验防重、供应商账户编辑权与受控入参 -> 步骤二 -> 委托服务事务更新后返回空成功响应。</p>
     *
     * @param input 编辑收款账户请求体
     * @return 空成功响应
     */
    @PutMapping("/supplier/accounts")
    @RepeatSubmit
    @SaCheckPermission(value = "partner:supplier:accountUpdate", type = "admin")
    @Operation(summary = "编辑供应商收款账户")
    public ResponseDTO<Void> updateSupplierAccounts(@Valid @RequestBody PartnerAccountUpdateDTO input) {
        // 固定传入供应商身份枚举执行差异合并与事务更新
        partnerAccountService.update(PartnerArchiveEnum.SUPPLIER, input);
        return ResponseDTO.ok();
    }

    /**
     * 删除供应商收款账户。
     *
     * <p>执行流程：步骤一 -> 校验防重、供应商账户删除权与定位参数 -> 步骤二 -> 委托服务事务逻辑删除后返回空成功响应。</p>
     *
     * @param input 删除收款账户请求体
     * @return 空成功响应
     */
    @DeleteMapping("/supplier/accounts")
    @RepeatSubmit
    @SaCheckPermission(value = "partner:supplier:accountDelete", type = "admin")
    @Operation(summary = "删除供应商收款账户")
    public ResponseDTO<Void> deleteSupplierAccounts(@Valid @RequestBody PartnerAccountUpdateDTO input) {
        // 固定传入供应商身份枚举执行整批校验与逻辑删除
        partnerAccountService.delete(PartnerArchiveEnum.SUPPLIER, input);
        return ResponseDTO.ok();
    }

    /**
     * 启停供应商收款账户（服务层按目标状态进一步精确校验启用或停用权及状态字段修改权）。
     *
     * <p>执行流程：步骤一 -> 校验防重、供应商账户启停任一入口权与定位参数 ->
     * 步骤二 -> 委托服务层按目标状态严格校验权限与前置状态并条件更新。</p>
     *
     * @param input 启停收款账户请求体
     * @return 空成功响应
     */
    @PutMapping("/supplier/accounts/status")
    @RepeatSubmit
    @SaCheckPermission(value = {"partner:supplier:accountEnable", "partner:supplier:accountDisable"}, mode = SaMode.OR, type = "admin")
    @Operation(summary = "启停供应商收款账户")
    public ResponseDTO<Void> updateSupplierAccountsStatus(@Valid @RequestBody PartnerAccountUpdateDTO input) {
        // 固定传入供应商身份枚举，由服务层按目标状态复核精确启停操作权与字段修改权
        partnerAccountService.changeStatus(PartnerArchiveEnum.SUPPLIER, input);
        return ResponseDTO.ok();
    }

    /** 复核供应商账户与原文操作权 -> 只取指定一条账号，不记录原文。 */
    @GetMapping("/supplier/{id}/accounts/{accountId}/plaintext")
    @SaCheckPermission(value = {"partner:supplier:accountQuery", "partner:accountChange:plaintext"}, type = "admin")
    @Operation(summary = "查看供应商收款账号原文")
    public ResponseDTO<PartnerAccountVO> querySupplierPlaintext(@PathVariable Long id, @PathVariable Long accountId) {
        // 从路由传入可信档案类型。
        return ResponseDTO.ok(partnerAccountService.queryPlaintext(PartnerArchiveEnum.SUPPLIER, id, accountId));
    }

    /** 复核加工厂账户与原文操作权 -> 只取指定一条账号，不记录原文。 */
    @GetMapping("/factory/{id}/accounts/{accountId}/plaintext")
    @SaCheckPermission(value = {"partner:factory:accountQuery", "partner:accountChange:plaintext"}, type = "admin")
    @Operation(summary = "查看加工厂收款账号原文")
    public ResponseDTO<PartnerAccountVO> queryFactoryPlaintext(@PathVariable Long id, @PathVariable Long accountId) {
        // 从路由传入可信档案类型。
        return ResponseDTO.ok(partnerAccountService.queryPlaintext(PartnerArchiveEnum.FACTORY, id, accountId));
    }
}
