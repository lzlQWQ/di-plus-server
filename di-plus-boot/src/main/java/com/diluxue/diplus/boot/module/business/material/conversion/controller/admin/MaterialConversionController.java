package com.diluxue.diplus.boot.module.business.material.conversion.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.material.conversion.domain.dto.MaterialConversionAddDTO;
import com.diluxue.diplus.boot.module.business.material.conversion.domain.dto.MaterialConversionUpdateDTO;
import com.diluxue.diplus.boot.module.business.material.conversion.domain.dto.query.MaterialConversionQueryDTO;
import com.diluxue.diplus.boot.module.business.material.conversion.domain.vo.MaterialConversionVO;
import com.diluxue.diplus.boot.module.business.material.conversion.service.MaterialConversionService;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
import org.springframework.web.bind.annotation.RequestParam;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.math.BigDecimal;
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
 * 单位换算管理接口。
 *
 * @author Codex
 * @since 2026/12/23
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "物料管理·单位换算")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/material/conversion")
public class MaterialConversionController {

    private final MaterialConversionService service;

    /** 采购入库及生产领料只读取原单已授权的物料、单位和档案类别。 */
    @jakarta.annotation.Resource
    private SupplyService supplies;

    /** 按已选入库方式复核检验、收货或退货来源，不向前端返回采购价及其他单据内容。 */
    @GetMapping("/inbound-source")
    @SaCheckPermission(value = {"material:conversion:query", "supply:inbound:query"}, type = "admin")
    @Operation(summary = "读取采购入库换算来源")
    public ResponseDTO<java.util.Map<String, String>> queryInboundSource(@RequestParam Long sourceId,
                                                                   @RequestParam(required = false) String inboundMode) {
        return ResponseDTO.ok(supplies.conversionSource(SupplyKind.Inbound, sourceId, inboundMode));
    }

    /** 领料查询按实际批次复核来源单据和仓库操作权。 */
    @GetMapping("/issue-source")
    @SaCheckPermission(value = {"material:conversion:query", "supply:issue:query"}, type = "admin")
    @Operation(summary = "读取生产领料换算来源")
    public ResponseDTO<java.util.Map<String, String>> queryIssueSource(@RequestParam Long sourceId) {
        return ResponseDTO.ok(supplies.conversionSource(SupplyKind.Issue, sourceId, null));
    }

    /**
     * 分页查询单位换算。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param query 分页与筛选条件
     * @return 仅返回授权范围内的记录及其总数
     */
    @GetMapping("/page")
    @SaCheckPermission(value = "material:conversion:query", type = "admin")
    @Operation(summary = "分页查询单位换算")
    public ResponseDTO<PageResult<MaterialConversionVO>> queryPage(@Valid @ModelAttribute MaterialConversionQueryDTO query) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.queryPage(query));
    }

    /**
     * 查询单位换算详情。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param id 待查询主键
     * @return 范围内的档案
     */
    @GetMapping("/{id}")
    @SaCheckPermission(value = "material:conversion:query", type = "admin")
    @Operation(summary = "查询单位换算详情")
    public ResponseDTO<MaterialConversionVO> queryDetail(@PathVariable Long id) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /** 原档案查询和历史独立授权，限定为当前换算的操作摘要。 */
    @GetMapping("/{id}/history")
    @SaCheckPermission(value = {"material:conversion:query", "material:conversion:history"}, type = "admin")
    @Operation(summary = "查询单位换算变更历史")
    public ResponseDTO<java.util.List<MaterialConversionVO.History>> queryHistory(@PathVariable Long id) {
        return ResponseDTO.ok(service.history(id));
    }

    /**
     * 新增单位换算。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 新增资料
     * @return 新增或恢复的档案主键
     */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = "material:conversion:add", type = "admin")
    @Operation(summary = "新增单位换算")
    public ResponseDTO<String> create(@Valid @RequestBody MaterialConversionAddDTO input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.create(input));
    }

    /**
     * 编辑单位换算。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 原版本及本次提交字段
     * @return 成功响应
     */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = "material:conversion:update", type = "admin")
    @Operation(summary = "编辑单位换算")
    public ResponseDTO<Void> update(@Valid @RequestBody MaterialConversionUpdateDTO input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        service.update(input);
        // 事务成功后统一返回空成功结果。
        return ResponseDTO.ok();
    }

    /** 复核修改和移动操作权限后，按完整列表顺序调整相邻两行。 */
    @PutMapping("/position")
    @RepeatSubmit
    @SaCheckPermission(value = {"material:conversion:query", "material:conversion:update", "material:conversion:move"}, type = "admin")
    @Operation(summary = "调整单位换算顺序")
    public ResponseDTO<Void> updatePosition(@Valid @RequestBody MaterialConversionUpdateDTO.Position input) {
        service.updatePosition(input);
        return ResponseDTO.ok();
    }

    /**
     * 删除单位换算。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 档案标识及原版本
     * @return 成功响应
     */
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = "material:conversion:delete", type = "admin")
    @Operation(summary = "删除单位换算")
    public ResponseDTO<Void> delete(@Valid @RequestBody MaterialConversionUpdateDTO input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        service.delete(input);
        // 事务成功后统一返回空成功结果。
        return ResponseDTO.ok();
    }

    /**
     * 单位换算启停。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 档案标识、版本及目标停用状态
     * @return 成功响应
     */
    @PutMapping("/disabled")
    @RepeatSubmit
    @SaCheckPermission(value = "material:conversion:disabled", type = "admin")
    @Operation(summary = "单位换算启停")
    public ResponseDTO<Void> updateStatus(@Valid @RequestBody MaterialConversionUpdateDTO.Status input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        service.updateStatus(input);
        // 事务成功后统一返回空成功结果。
        return ResponseDTO.ok();
    }

    /** 按已保存的单位对试算。执行流程：校验参数 -> 按方向求值 -> 返回精确结果。 */
    @GetMapping("/result")
    @SaCheckPermission(value = "material:conversion:query", type = "admin")
    @Operation(summary = "单位换算试算")
    public ResponseDTO<BigDecimal> queryResult(@Valid @ModelAttribute MaterialConversionQueryDTO.Trial input) {
        // 规则取自数据库，禁止从客户端传入系数覆盖。
        return ResponseDTO.ok(service.calculate(input));
    }
}
