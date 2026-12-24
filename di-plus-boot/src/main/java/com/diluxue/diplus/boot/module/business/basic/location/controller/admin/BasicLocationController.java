package com.diluxue.diplus.boot.module.business.basic.location.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.vo.ExcelImportResultVO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.basic.location.domain.dto.BasicLocationAddDTO;
import com.diluxue.diplus.boot.module.business.basic.location.domain.dto.BasicLocationImportDTO;
import com.diluxue.diplus.boot.module.business.basic.location.domain.dto.BasicLocationUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.location.domain.dto.query.BasicLocationQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.location.domain.vo.BasicLocationVO;
import com.diluxue.diplus.boot.module.business.basic.location.service.BasicLocationImporter;
import com.diluxue.diplus.boot.module.business.basic.location.service.BasicLocationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.groups.Default;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 库位档案管理接口。
 * @author lzl
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "基础档案·库位")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/basic/location")
public class BasicLocationController {

    private final BasicLocationService service;
    private final BasicLocationImporter importer;

    /**
     * 分页查询直属库位。执行流程：核实权限和参数 -> 按当前范围处理，失败交由统一异常处理。
     * @param query 本次筛选与用途
     * @return 授权范围内的处理结果
     */
    @GetMapping("/page")
    @SaCheckPermission(value = "basic:location:query", type = "admin")
    @Operation(summary = "分页查询直属库位")
    public ResponseDTO<PageResult<BasicLocationVO>> queryPage(@Valid @ModelAttribute BasicLocationQueryDTO query) {
        // 分页查询直属库位，由业务层核实数据和字段范围。
        return ResponseDTO.ok(service.queryPage(query));
    }

    /**
     * 查询库位详情。执行流程：核实权限和参数 -> 按当前范围处理，失败交由统一异常处理。
     * @param id 记录标识
     * @return 授权范围内的处理结果
     */
    @GetMapping("/{id}")
    @SaCheckPermission(value = "basic:location:query", type = "admin")
    @Operation(summary = "查询库位详情")
    public ResponseDTO<BasicLocationVO> queryDetail(@PathVariable Long id) {
        // 查询库位详情，由业务层核实数据和字段范围。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /**
     * 新建库位。执行流程：核实权限和参数 -> 按当前范围处理，失败交由统一异常处理。
     * @param input 本次提交的定位或业务字段
     * @return 有权查看时返回新标识
     */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = "basic:location:add", type = "admin")
    @Operation(summary = "新建库位")
    public ResponseDTO<Long> create(@Valid @RequestBody BasicLocationAddDTO input) {
        // 新建库位，由业务层核实数据和字段范围。
        Long id = service.create(input);
        // 审计取得真实主键后，再按查询范围收窄响应。
        return ResponseDTO.ok(service.visibleId(id));
    }

    /**
     * 修改库位。执行流程：核实权限和参数 -> 按当前范围处理，失败交由统一异常处理。
     * @param input 本次提交的定位或业务字段
     * @return 空成功响应
     */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = "basic:location:update", type = "admin")
    @Operation(summary = "修改库位")
    public ResponseDTO<Void> update(@Validated({Default.class, BasicLocationUpdateDTO.Edit.class}) @RequestBody BasicLocationUpdateDTO input) {
        // 修改库位，由业务层核实数据和字段范围。
        service.update(input);
        return ResponseDTO.ok();
    }

    /**
     * 移动库位。执行流程：核实权限和参数 -> 按当前范围处理，失败交由统一异常处理。
     * @param input 本次提交的定位或业务字段
     * @return 空成功响应
     */
    @PutMapping("/warehouse")
    @RepeatSubmit
    @SaCheckPermission(value = "basic:location:move", type = "admin")
    @Operation(summary = "移动库位")
    public ResponseDTO<Void> updateOwnership(@Validated({Default.class, BasicLocationUpdateDTO.Move.class}) @RequestBody BasicLocationUpdateDTO input) {
        // 移动库位，由业务层核实数据和字段范围。
        service.move(input);
        return ResponseDTO.ok();
    }

    /**
     * 批量启停库位。执行流程：核实权限和参数 -> 按当前范围处理，失败交由统一异常处理。
     * @param input 本次提交的定位或业务字段
     * @return 空成功响应
     */
    @PutMapping("/status")
    @RepeatSubmit
    @SaCheckPermission(value = {"basic:location:enable", "basic:location:disable"}, mode = SaMode.OR, type = "admin")
    @Operation(summary = "批量启停库位")
    public ResponseDTO<Void> updateStatus(@Validated({Default.class, BasicLocationUpdateDTO.Batch.class}) @RequestBody BasicLocationUpdateDTO input) {
        // 批量启停库位，由业务层核实数据和字段范围。
        service.updateStatus(input);
        return ResponseDTO.ok();
    }

    /**
     * 批量设置空箱。执行流程：核实权限和参数 -> 按当前范围处理，失败交由统一异常处理。
     * @param input 本次提交的定位或业务字段
     * @return 空成功响应
     */
    @PutMapping("/empty-box")
    @RepeatSubmit
    @SaCheckPermission(value = "basic:location:emptyBox", type = "admin")
    @Operation(summary = "批量设置空箱")
    public ResponseDTO<Void> updateEmptyBox(@Validated({Default.class, BasicLocationUpdateDTO.EmptyBox.class}) @RequestBody BasicLocationUpdateDTO input) {
        // 批量设置空箱，由业务层核实数据和字段范围。
        service.updateEmptyBox(input);
        return ResponseDTO.ok();
    }

    /**
     * 删除库位。执行流程：核实权限和参数 -> 按当前范围处理，失败交由统一异常处理。
     * @param input 本次提交的定位或业务字段
     * @return 空成功响应
     */
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = "basic:location:delete", type = "admin")
    @Operation(summary = "删除库位")
    public ResponseDTO<Void> delete(@Validated({Default.class, BasicLocationUpdateDTO.Batch.class}) @RequestBody BasicLocationUpdateDTO input) {
        // 删除库位，由业务层核实数据和字段范围。
        service.delete(input);
        return ResponseDTO.ok();
    }

    /**
     * 导出库位。执行流程：核实权限和参数 -> 按当前范围处理，失败交由统一异常处理。
     * @param query 本次筛选与用途
     * @param response 下载响应
     */
    @GetMapping("/exports")
    @SaCheckPermission(value = {"basic:location:query", "basic:location:export"}, type = "admin")
    @Operation(summary = "导出库位")
    public void export(@Validated(BasicLocationQueryDTO.Export.class) @ModelAttribute BasicLocationQueryDTO query, HttpServletResponse response) throws IOException {
        // 导出库位，由业务层核实数据和字段范围。
        service.export(query, response);
    }

    /**
     * 下载库位模板。执行流程：核实权限和参数 -> 按当前范围处理，失败交由统一异常处理。
     * @param response 下载响应
     */
    @GetMapping("/import-template")
    @SaCheckPermission(value = "basic:location:import", type = "admin")
    @Operation(summary = "下载库位模板")
    public void downloadTemplate(HttpServletResponse response) throws IOException {
        // 下载库位模板，由业务层核实数据和字段范围。
        importer.downloadTemplate(response);
    }

    /**
     * 导入库位。执行流程：核实权限和参数 -> 按当前范围处理，失败交由统一异常处理。
     * @param file 首张工作表为业务数据的文件
     * @return 授权范围内的处理结果
     */
    @PostMapping("/imports/excel")
    @RepeatSubmit
    @SaCheckPermission(value = "basic:location:import", type = "admin")
    @Operation(summary = "导入库位")
    public ResponseDTO<ExcelImportResultVO<BasicLocationImportDTO>> importExcel(@RequestParam("file") MultipartFile file) {
        // 导入库位，由业务层核实数据和字段范围。
        return ResponseDTO.ok(importer.importExcel(file));
    }

    /**
     * 提交修正后的库位导入行。执行流程：核实权限和参数 -> 按当前范围处理，失败交由统一异常处理。
     * @param request 全量修正行
     * @return 授权范围内的处理结果
     */
    @PostMapping("/imports")
    @RepeatSubmit
    @SaCheckPermission(value = "basic:location:import", type = "admin")
    @Operation(summary = "提交修正后的库位导入行")
    public ResponseDTO<ExcelImportResultVO<BasicLocationImportDTO>> importRows(@RequestBody ExcelImportRequestDTO<BasicLocationImportDTO> request) {
        // 提交修正后的库位导入行，由业务层核实数据和字段范围。
        return ResponseDTO.ok(importer.importRows(request));
    }
}
