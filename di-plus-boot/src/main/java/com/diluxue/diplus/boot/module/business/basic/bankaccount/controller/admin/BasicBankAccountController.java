package com.diluxue.diplus.boot.module.business.basic.bankaccount.controller.admin;

import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.bind.annotation.RequestParam;
import com.diluxue.diplus.base.module.support.excelimport.domain.vo.ExcelImportResultVO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.boot.module.business.basic.bankaccount.domain.dto.BasicBankAccountImportDTO;
import com.diluxue.diplus.boot.module.business.basic.bankaccount.service.BasicBankAccountImporter;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import com.diluxue.diplus.boot.module.business.basic.bankaccount.domain.vo.BasicBankAccountExcelVO;
import java.util.List;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.basic.bankaccount.domain.dto.BasicBankAccountAddDTO;
import com.diluxue.diplus.boot.module.business.basic.bankaccount.domain.dto.BasicBankAccountUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.bankaccount.domain.dto.query.BasicBankAccountQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.bankaccount.domain.vo.BasicBankAccountVO;
import com.diluxue.diplus.boot.module.business.basic.bankaccount.service.BasicBankAccountService;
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
 * 银行账号档案管理接口。
 *
 * @author Codex
 * @since 2026/12/24
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "基础档案·银行账号档案")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/basic/bank-account")
public class BasicBankAccountController {

    private final BasicBankAccountService service;

    /**
     * 分页查询银行账号档案。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param query 分页与筛选条件
     * @return 仅返回授权范围内的记录及其总数
     */
    @GetMapping("/page")
    @SaCheckPermission(value = "basic:bankaccount:query", type = "admin")
    @Operation(summary = "分页查询银行账号档案")
    public ResponseDTO<PageResult<BasicBankAccountVO>> queryPage(@Valid @ModelAttribute BasicBankAccountQueryDTO query) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.queryPage(query));
    }

    /**
     * 查询银行账号档案详情。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param id 待查询主键
     * @return 范围内的档案
     */
    @GetMapping("/{id}")
    @SaCheckPermission(value = "basic:bankaccount:query", type = "admin")
    @Operation(summary = "查询银行账号档案详情")
    public ResponseDTO<BasicBankAccountVO> queryDetail(@PathVariable Long id) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /**
     * 新增银行账号档案。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 新增资料
     * @return 新增的档案主键
     */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = "basic:bankaccount:add", type = "admin")
    @Operation(summary = "新增银行账号档案")
    public ResponseDTO<String> create(@Valid @RequestBody BasicBankAccountAddDTO input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.create(input));
    }

    /**
     * 编辑银行账号档案。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 原版本及本次提交字段
     * @return 成功响应
     */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = "basic:bankaccount:update", type = "admin")
    @Operation(summary = "编辑银行账号档案")
    public ResponseDTO<Void> update(@Valid @RequestBody BasicBankAccountUpdateDTO input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        service.update(input);
        // 事务成功后统一返回空成功结果。
        return ResponseDTO.ok();
    }

    /**
     * 删除银行账号档案。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 档案标识及原版本
     * @return 成功响应
     */
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = "basic:bankaccount:delete", type = "admin")
    @Operation(summary = "删除银行账号档案")
    public ResponseDTO<Void> delete(@Valid @RequestBody BasicBankAccountUpdateDTO input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        service.delete(input);
        // 事务成功后统一返回空成功结果。
        return ResponseDTO.ok();
    }

    /**
     * 银行账号档案启停。
     *
     * 执行流程：步骤一 -> 校验操作权限和输入 -> 步骤二 -> 委托领域服务，失败交由统一异常处理，成功返回标准响应。
     *
     * @param input 档案标识、版本及目标停用状态
     * @return 成功响应
     */
    @PutMapping("/disabled")
    @RepeatSubmit
    @SaCheckPermission(value = "basic:bankaccount:disabled", type = "admin")
    @Operation(summary = "银行账号档案启停")
    public ResponseDTO<Void> updateStatus(@Valid @RequestBody BasicBankAccountUpdateDTO.Status input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        service.updateStatus(input);
        // 事务成功后统一返回空成功结果。
        return ResponseDTO.ok();
    }

    /** 查询银行账号档案下拉选项。 */
    @GetMapping("/options")
    @SaCheckPermission(value = "basic:bankaccount:query", type = "admin")
    @Operation(summary = "查询银行账号档案下拉选项")
    public ResponseDTO<List<SelectOptionVO>> queryOptions() {
        return ResponseDTO.ok(service.queryOptions());
    }

    @Operation(summary = "按筛选导出银行账号档案")
    @GetMapping("/exports")
    @SaCheckPermission(value = {"basic:bankaccount:query", "basic:bankaccount:export"}, type = "admin")
    public void export(@Valid @ModelAttribute BasicBankAccountQueryDTO query, HttpServletResponse response) throws IOException {
        ExcelUtil.exportExcel(response, "银行账号档案.xlsx", "银行账号档案", BasicBankAccountExcelVO.class, service.exportRows(query));
    }

    private final BasicBankAccountImporter importer;

    @Operation(summary = "下载银行账号导入模板")
    @GetMapping("/import-template")
    @SaCheckPermission(value = {"basic:bankaccount:query", "basic:bankaccount:import", "basic:bankaccount:add"}, type = "admin")
    public void downloadTemplate(HttpServletResponse response) throws IOException {
        importer.downloadTemplate(response);
    }

    /** 执行流程：解析文件，整批校验并保存。 */
    @Operation(summary = "导入银行账号")
    @PostMapping("/imports/excel")
    @SaCheckPermission(value = {"basic:bankaccount:query", "basic:bankaccount:import", "basic:bankaccount:add"}, type = "admin")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ExcelImportResultVO<BasicBankAccountImportDTO>> importExcel(@RequestParam("file") MultipartFile file) {
        return ResponseDTO.ok(importer.importExcel(file));
    }

    /** 执行流程：按原行号重新校验并保存全部修正行。 */
    @Operation(summary = "提交修正后的银行账号")
    @PostMapping("/imports")
    @SaCheckPermission(value = {"basic:bankaccount:query", "basic:bankaccount:import", "basic:bankaccount:add"}, type = "admin")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ExcelImportResultVO<BasicBankAccountImportDTO>> importRows(@RequestBody ExcelImportRequestDTO<BasicBankAccountImportDTO> request) {
        return ResponseDTO.ok(importer.importRows(request));
    }
}
