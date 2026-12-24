package com.diluxue.diplus.boot.module.business.basic.currency.controller.admin;

import com.diluxue.diplus.base.common.util.ExcelUtil;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import com.diluxue.diplus.boot.module.business.basic.currency.domain.vo.BasicCurrencyExcelVO;
import java.util.List;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.basic.currency.domain.dto.BasicCurrencyAddDTO;
import com.diluxue.diplus.boot.module.business.basic.currency.domain.dto.BasicCurrencyUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.currency.domain.dto.query.BasicCurrencyQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.currency.domain.vo.BasicCurrencyVO;
import com.diluxue.diplus.boot.module.business.basic.currency.service.BasicCurrencyService;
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
 * 币种档案管理接口。
 *
 * @author Codex
 * @since 2026/12/23
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "基础档案·币种档案")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/basic/currency")
public class BasicCurrencyController {

    private final BasicCurrencyService service;

    /**
     * 分页查询币种档案。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param query 分页与筛选条件
     * @return 仅返回授权范围内的记录及其总数
     */
    @GetMapping("/page")
    @SaCheckPermission(value = "basic:currency:query", type = "admin")
    @Operation(summary = "分页查询币种档案")
    public ResponseDTO<PageResult<BasicCurrencyVO>> queryPage(@Valid @ModelAttribute BasicCurrencyQueryDTO query) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.queryPage(query));
    }

    /**
     * 查询币种档案详情。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param id 待查询主键
     * @return 范围内的档案
     */
    @GetMapping("/{id}")
    @SaCheckPermission(value = "basic:currency:query", type = "admin")
    @Operation(summary = "查询币种档案详情")
    public ResponseDTO<BasicCurrencyVO> queryDetail(@PathVariable Long id) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /**
     * 新增币种档案。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 新增资料
     * @return 新增的档案主键
     */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = "basic:currency:add", type = "admin")
    @Operation(summary = "新增币种档案")
    public ResponseDTO<String> create(@Valid @RequestBody BasicCurrencyAddDTO input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.create(input));
    }

    /**
     * 编辑币种档案。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 原版本及本次提交字段
     * @return 成功响应
     */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = "basic:currency:update", type = "admin")
    @Operation(summary = "编辑币种档案")
    public ResponseDTO<Void> update(@Valid @RequestBody BasicCurrencyUpdateDTO input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        service.update(input);
        // 事务成功后统一返回空成功结果。
        return ResponseDTO.ok();
    }

    /**
     * 删除币种档案。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 档案标识及原版本
     * @return 成功响应
     */
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = "basic:currency:delete", type = "admin")
    @Operation(summary = "删除币种档案")
    public ResponseDTO<Void> delete(@Valid @RequestBody BasicCurrencyUpdateDTO input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        service.delete(input);
        // 事务成功后统一返回空成功结果。
        return ResponseDTO.ok();
    }

    /** 查询币种档案下拉选项。 */
    @GetMapping("/options")
    @SaCheckPermission(value = "basic:currency:query", type = "admin")
    @Operation(summary = "查询币种档案下拉选项")
    public ResponseDTO<List<SelectOptionVO>> queryOptions() {
        return ResponseDTO.ok(service.queryOptions());
    }

    @GetMapping("/standards")
    @SaCheckPermission(value = "basic:currency:query", type = "admin")
    @Operation(summary = "本位币分组")
    public ResponseDTO<List<SelectOptionVO>> queryStandards() {
        return ResponseDTO.ok(service.standards());
    }

    @GetMapping("/default")
    @SaCheckPermission(value = "basic:currency:query", type = "admin")
    @Operation(summary = "当前有效的默认币种")
    public ResponseDTO<BasicCurrencyVO> queryDefaultCurrency() {
        return ResponseDTO.ok(service.defaultCurrency());
    }

    @PostMapping("/month")
    @RepeatSubmit
    @SaCheckPermission(value = {"basic:currency:query", "basic:currency:copy", "basic:currency:add"}, type = "admin")
    @Operation(summary = "复制选中汇率到当月，默认仅预览")
    public ResponseDTO<List<BasicCurrencyService.MonthResult>> batchCopyMonth(
            @org.springframework.web.bind.annotation.RequestParam(defaultValue = "true") boolean preview,
            @RequestBody List<BasicCurrencyService.Source> sources) {
        return ResponseDTO.ok(service.copyMonth(sources, preview));
    }

    @Operation(summary = "按筛选导出币种档案")
    @GetMapping("/exports")
    @SaCheckPermission(value = {"basic:currency:query", "basic:currency:export"}, type = "admin")
    public void export(@Valid @ModelAttribute BasicCurrencyQueryDTO query, HttpServletResponse response) throws IOException {
        ExcelUtil.exportExcel(response, "币种档案.xlsx", "币种档案", BasicCurrencyExcelVO.class, service.exportRows(query));
    }

    @GetMapping("/effective-rates")
    @SaCheckPermission(value = "basic:currency:query", type = "admin")
    @Operation(summary = "查询业务日有效的汇率候选")
    public ResponseDTO<List<BasicCurrencyVO>> queryEffectiveRates() {
        return ResponseDTO.ok(service.effectiveRates());
    }
}
