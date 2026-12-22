package com.diluxue.diplus.boot.module.business.product.style.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.product.style.domain.dto.ProductStyleAddDTO;
import com.diluxue.diplus.boot.module.business.product.style.domain.dto.ProductStyleUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.style.domain.dto.query.ProductStyleQueryDTO;
import com.diluxue.diplus.boot.module.business.product.style.domain.vo.ProductStyleVO;
import com.diluxue.diplus.boot.module.business.product.style.service.ProductStyleService;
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

import java.util.List;

/**
 * 款式风格管理接口。
 *
 * @author Codex
 * @since 2026/12/22
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "款号管理·款式风格")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/product/style")
public class ProductStyleController {

    private final ProductStyleService service;

    /**
     * 分页查询款式风格。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param query 分页与筛选条件
     * @return 仅返回授权范围内的记录及其总数
     */
    @GetMapping("/page")
    @SaCheckPermission(value = "product:style:query", type = "admin")
    @Operation(summary = "分页查询款式风格")
    public ResponseDTO<PageResult<ProductStyleVO>> queryPage(@Valid @ModelAttribute ProductStyleQueryDTO query) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.queryPage(query));
    }

    /**
     * 查询款式风格列表。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param query 筛选条件
     * @return 范围内的有序档案
     */
    @GetMapping("/list")
    @SaCheckPermission(value = "product:style:query", type = "admin")
    @Operation(summary = "查询款式风格列表")
    public ResponseDTO<List<ProductStyleVO>> queryList(@ModelAttribute ProductStyleQueryDTO query) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.queryList(query));
    }

    /**
     * 查询款式风格详情。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param id 待查询主键
     * @return 范围内的档案
     */
    @GetMapping("/{id}")
    @SaCheckPermission(value = "product:style:query", type = "admin")
    @Operation(summary = "查询款式风格详情")
    public ResponseDTO<ProductStyleVO> queryDetail(@PathVariable Long id) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /**
     * 新增款式风格。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 新增资料
     * @return 新增或恢复的档案主键
     */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = "product:style:add", type = "admin")
    @Operation(summary = "新增款式风格")
    public ResponseDTO<String> create(@Valid @RequestBody ProductStyleAddDTO input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.create(input));
    }

    /**
     * 编辑款式风格。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 原版本及本次提交字段
     * @return 成功响应
     */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = "product:style:update", type = "admin")
    @Operation(summary = "编辑款式风格")
    public ResponseDTO<Void> update(@Valid @RequestBody ProductStyleUpdateDTO input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        service.update(input);
        // 事务成功后统一返回空成功结果。
        return ResponseDTO.ok();
    }

    /**
     * 删除款式风格。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 档案标识及原版本
     * @return 成功响应
     */
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = "product:style:delete", type = "admin")
    @Operation(summary = "删除款式风格")
    public ResponseDTO<Void> delete(@Valid @RequestBody ProductStyleUpdateDTO input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        service.delete(input);
        // 事务成功后统一返回空成功结果。
        return ResponseDTO.ok();
    }

    /**
     * 查询款式风格可选项。
     *
     * 执行流程：步骤一 -> 校验操作权限 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @return 按字段权限拼接的可选项
     */
    @GetMapping("/options")
    @SaCheckPermission(value = "product:style:query", type = "admin")
    @Operation(summary = "查询款式风格可选项")
    public ResponseDTO<List<SelectOptionVO>> queryOptions() {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.queryOptions());
    }
}
