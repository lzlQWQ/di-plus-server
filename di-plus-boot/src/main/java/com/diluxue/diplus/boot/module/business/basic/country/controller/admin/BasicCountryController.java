package com.diluxue.diplus.boot.module.business.basic.country.controller.admin;

import com.diluxue.diplus.base.common.util.ExcelUtil;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import com.diluxue.diplus.boot.module.business.basic.country.domain.vo.BasicCountryExcelVO;
import java.util.List;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.basic.country.domain.dto.BasicCountryAddDTO;
import com.diluxue.diplus.boot.module.business.basic.country.domain.dto.BasicCountryUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.country.domain.dto.query.BasicCountryQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.country.domain.vo.BasicCountryVO;
import com.diluxue.diplus.boot.module.business.basic.country.service.BasicCountryService;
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
 * 国家地区档案管理接口。
 *
 * @author Codex
 * @since 2026/12/23
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "基础档案·国家地区档案")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/basic/country")
public class BasicCountryController {

    private final BasicCountryService service;

    /**
     * 分页查询国家地区档案。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param query 分页与筛选条件
     * @return 仅返回授权范围内的记录及其总数
     */
    @GetMapping("/page")
    @SaCheckPermission(value = "basic:country:query", type = "admin")
    @Operation(summary = "分页查询国家地区档案")
    public ResponseDTO<PageResult<BasicCountryVO>> queryPage(@Valid @ModelAttribute BasicCountryQueryDTO query) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.queryPage(query));
    }

    /**
     * 查询国家地区档案详情。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param id 待查询主键
     * @return 范围内的档案
     */
    @GetMapping("/{id}")
    @SaCheckPermission(value = "basic:country:query", type = "admin")
    @Operation(summary = "查询国家地区档案详情")
    public ResponseDTO<BasicCountryVO> queryDetail(@PathVariable Long id) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /**
     * 新增国家地区档案。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 新增资料
     * @return 新增的档案主键
     */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = "basic:country:add", type = "admin")
    @Operation(summary = "新增国家地区档案")
    public ResponseDTO<String> create(@Valid @RequestBody BasicCountryAddDTO input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.create(input));
    }

    /**
     * 编辑国家地区档案。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 原版本及本次提交字段
     * @return 成功响应
     */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = "basic:country:update", type = "admin")
    @Operation(summary = "编辑国家地区档案")
    public ResponseDTO<Void> update(@Valid @RequestBody BasicCountryUpdateDTO input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        service.update(input);
        // 事务成功后统一返回空成功结果。
        return ResponseDTO.ok();
    }

    /**
     * 删除国家地区档案。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 档案标识及原版本
     * @return 成功响应
     */
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = "basic:country:delete", type = "admin")
    @Operation(summary = "删除国家地区档案")
    public ResponseDTO<Void> delete(@Valid @RequestBody BasicCountryUpdateDTO input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        service.delete(input);
        // 事务成功后统一返回空成功结果。
        return ResponseDTO.ok();
    }

    /** 查询国家地区档案下拉选项。 */
    @GetMapping("/options")
    @SaCheckPermission(value = "basic:country:query", type = "admin")
    @Operation(summary = "查询国家地区档案下拉选项")
    public ResponseDTO<List<SelectOptionVO>> queryOptions() {
        return ResponseDTO.ok(service.queryOptions());
    }

    /** 查询国家地区档案树形列表。 */
    @GetMapping("/list")
    @SaCheckPermission(value = "basic:country:query", type = "admin")
    @Operation(summary = "查询国家地区档案树形列表")
    public ResponseDTO<List<BasicCountryVO>> queryList(@ModelAttribute BasicCountryQueryDTO query) {
        return ResponseDTO.ok(service.queryList(query));
    }

    /** 调整同级记录的显示顺序。 */
    @PutMapping("/position")
    @RepeatSubmit
    @SaCheckPermission(value = "basic:country:update", type = "admin")
    @Operation(summary = "调整国家地区同级顺序")
    public ResponseDTO<Void> updatePosition(@Valid @RequestBody BasicCountryUpdateDTO.Position input) {
        service.updatePosition(input);
        return ResponseDTO.ok();
    }

    @Operation(summary = "按筛选导出国家地区档案")
    @GetMapping("/exports")
    @SaCheckPermission(value = {"basic:country:query", "basic:country:export"}, type = "admin")
    public void export(@Valid @ModelAttribute BasicCountryQueryDTO query, HttpServletResponse response) throws IOException {
        ExcelUtil.exportExcel(response, "国家地区档案.xlsx", "国家地区档案", BasicCountryExcelVO.class, service.exportRows(query));
    }
}
