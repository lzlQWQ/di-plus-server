package com.diluxue.diplus.boot.module.business.basic.trade.controller.admin;

import com.diluxue.diplus.base.common.util.ExcelUtil;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import com.diluxue.diplus.boot.module.business.basic.trade.domain.vo.BasicTradeExcelVO;
import java.util.List;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.basic.trade.domain.dto.BasicTradeAddDTO;
import com.diluxue.diplus.boot.module.business.basic.trade.domain.dto.BasicTradeUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.trade.domain.dto.query.BasicTradeQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.trade.domain.vo.BasicTradeVO;
import com.diluxue.diplus.boot.module.business.basic.trade.service.BasicTradeService;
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
 * 港口与进出口费用管理接口。
 *
 * @author Codex
 * @since 2026/12/29
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "基础档案·港口与进出口费用")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/basic/trade")
public class BasicTradeController {

    private final BasicTradeService service;

    /**
     * 分页查询港口与进出口费用。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param query 分页与筛选条件
     * @return 仅返回授权范围内的记录及其总数
     */
    @GetMapping("/page")
    @SaCheckPermission(value = "basic:trade:query", type = "admin")
    @Operation(summary = "分页查询港口与进出口费用")
    public ResponseDTO<PageResult<BasicTradeVO>> queryPage(@Valid @ModelAttribute BasicTradeQueryDTO query) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.queryPage(query));
    }

    /**
     * 查询港口与进出口费用详情。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param id 待查询主键
     * @return 范围内的档案
     */
    @GetMapping("/{id}")
    @SaCheckPermission(value = "basic:trade:query", type = "admin")
    @Operation(summary = "查询港口与进出口费用详情")
    public ResponseDTO<BasicTradeVO> queryDetail(@PathVariable Long id) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /**
     * 新增港口与进出口费用。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 新增资料
     * @return 新增的档案主键
     */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"basic:trade:query", "basic:trade:add"}, type = "admin")
    @Operation(summary = "新增港口与进出口费用")
    public ResponseDTO<String> create(@Valid @RequestBody BasicTradeAddDTO input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.create(input));
    }

    /**
     * 编辑港口与进出口费用。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 原版本及本次提交字段
     * @return 成功响应
     */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"basic:trade:query", "basic:trade:update"}, type = "admin")
    @Operation(summary = "编辑港口与进出口费用")
    public ResponseDTO<Void> update(@Valid @RequestBody BasicTradeUpdateDTO input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        service.update(input);
        // 事务成功后统一返回空成功结果。
        return ResponseDTO.ok();
    }

    /**
     * 删除港口与进出口费用。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 档案标识及原版本
     * @return 成功响应
     */
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"basic:trade:query", "basic:trade:delete"}, type = "admin")
    @Operation(summary = "删除港口与进出口费用")
    public ResponseDTO<Void> delete(@Valid @RequestBody BasicTradeUpdateDTO input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        service.delete(input);
        // 事务成功后统一返回空成功结果。
        return ResponseDTO.ok();
    }

    /**
     * 港口与进出口费用启停。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 档案标识、版本及目标停用状态
     * @return 成功响应
     */
    @PutMapping("/disabled")
    @RepeatSubmit
    @SaCheckPermission(value = {"basic:trade:query", "basic:trade:disabled"}, type = "admin")
    @Operation(summary = "港口与进出口费用启停")
    public ResponseDTO<Void> updateStatus(@Valid @RequestBody BasicTradeUpdateDTO.Status input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        service.updateStatus(input);
        // 事务成功后统一返回空成功结果。
        return ResponseDTO.ok();
    }

    /** 查询港口与进出口费用下拉选项。 */
    @GetMapping("/tree")
    @SaCheckPermission(value = "basic:trade:query", type = "admin")
    @Operation(summary = "查询港口与进出口费用树")
    public ResponseDTO<List<BasicTradeVO>> queryTree() {
        // 目录只展示获准的启用项目。
        return ResponseDTO.ok(service.queryTree());
    }

    /** 按类别和名称列出有效费用项目。 */
    @GetMapping("/options")
    @SaCheckPermission(value = "basic:trade:query", type = "admin")
    @Operation(summary = "查询港口与进出口费用下拉选项")
    public ResponseDTO<List<SelectOptionVO>> queryOptions() {
        return ResponseDTO.ok(service.queryOptions());
    }

    @Operation(summary = "按筛选导出港口与进出口费用")
    @GetMapping("/exports")
    @SaCheckPermission(value = {"basic:trade:query", "basic:trade:export"}, type = "admin")
    public void export(@Valid @ModelAttribute BasicTradeQueryDTO query, HttpServletResponse response) throws IOException {
        // 固定列仍由 ExcelUtil 复核逐字段权限，动态列只取本次业务结果上的可见值。
        var sheet = service.exportRows(query);
        ExcelUtil.exportExcelWithDynamicColumns(response, "港口与进出口费用.xlsx", BasicTradeExcelVO.class,
                sheet.rows(), sheet.dynamic());
    }

}
