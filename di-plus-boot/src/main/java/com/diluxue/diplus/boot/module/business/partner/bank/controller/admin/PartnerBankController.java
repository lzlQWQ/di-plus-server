package com.diluxue.diplus.boot.module.business.partner.bank.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.partner.bank.domain.dto.PartnerBankAddDTO;
import com.diluxue.diplus.boot.module.business.partner.bank.domain.dto.PartnerBankUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.bank.domain.dto.query.PartnerBankQueryDTO;
import com.diluxue.diplus.boot.module.business.partner.bank.domain.vo.PartnerBankVO;
import com.diluxue.diplus.boot.module.business.partner.bank.service.PartnerBankService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 往来单位银行目录管理端控制器（加工厂档案与供应商档案共用）。
 *
 * @author lzl
 * @since 2026/12/23
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "往来单位·银行目录")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/partner/bank")
public class PartnerBankController {

    private final PartnerBankService partnerBankService;

    /**
     * 分页查询银行目录。
     *
     * <p>执行流程：步骤一 -> 校验查询操作权限与查询参数 ->
     * 步骤二 -> 委托银行目录服务分页检索并包装统一响应。</p>
     *
     * @param query 分页与筛选参数
     * @return 银行目录分页结果响应
     */
    @GetMapping("/page")
    @SaCheckPermission(value = "partner:bank:query", type = "admin")
    @Operation(summary = "分页查询银行目录")
    public ResponseDTO<PageResult<PartnerBankVO>> queryPage(@Valid @ModelAttribute PartnerBankQueryDTO query) {
        // 委托领域服务完成受控表头解析与分页查询
        return ResponseDTO.ok(partnerBankService.queryPage(query));
    }

    /**
     * 新增银行目录项。
     *
     * <p>执行流程：步骤一 -> 校验防重、新增权限与受控输入 ->
     * 步骤二 -> 委托银行目录服务落库并返回新建主键 ID。</p>
     *
     * @param input 新增银行目录参数
     * @return 新建银行目录主键 ID（由全局 JsonConfig 序列化为字符串）
     */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = "partner:bank:create", type = "admin")
    @Operation(summary = "新增银行目录")
    public ResponseDTO<Long> create(@Valid @RequestBody PartnerBankAddDTO input) {
        // 委托领域服务执行字段权复核与持久化并返回主键 ID
        return ResponseDTO.ok(partnerBankService.create(input));
    }

    /**
     * 删除银行目录项。
     *
     * <p>执行流程：步骤一 -> 校验防重、删除权限与定位版本参数 ->
     * 步骤二 -> 委托银行目录服务加锁查引用并逻辑删除后返回空成功响应。</p>
     *
     * @param input 删除定位参数（主键与乐观锁版本号）
     * @return 空成功响应
     */
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = "partner:bank:delete", type = "admin")
    @Operation(summary = "删除银行目录")
    public ResponseDTO<Void> delete(@Valid @RequestBody PartnerBankUpdateDTO input) {
        // 委托领域服务执行锁行、引用检查与乐观锁逻辑删除
        partnerBankService.delete(input);
        // 事务成功后统一返回空成功响应
        return ResponseDTO.ok();
    }
}
