package com.diluxue.diplus.boot.module.business.basic.warehouse.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.vo.ExcelImportResultVO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.dto.BasicWarehouseAddDTO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.dto.BasicWarehouseImportDTO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.dto.BasicWarehouseUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.dto.query.BasicWarehouseQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.vo.BasicWarehouseVO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.service.BasicWarehouseImporter;
import com.diluxue.diplus.boot.module.business.basic.warehouse.service.BasicWarehouseService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.groups.Default;
import java.io.IOException;
import java.util.List;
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
 * 仓库档案管理接口。
 * @author lzl
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "基础档案·仓库")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/basic/warehouse")
public class BasicWarehouseController {

    private final BasicWarehouseService service;
    private final BasicWarehouseImporter importer;

    /**
     * 查询仓库树或按用途选仓。执行流程：核实权限和参数 -> 按当前范围处理，失败交由统一异常处理。
     * @param query 本次筛选与用途
     * @return 授权范围内的处理结果
     */
    @GetMapping("/tree")
    @SaCheckPermission(value = {"basic:warehouse:query", "system:role:query", "system:role:dataScope:update", "system:user:permission:update"}, mode = SaMode.OR, type = "admin")
    @Operation(summary = "查询仓库树或按用途选仓")
    public ResponseDTO<List<BasicWarehouseVO>> queryTree(@Validated(PageParam.Filter.class) @ModelAttribute BasicWarehouseQueryDTO query) {
        // 查询仓库树或按用途选仓，由业务层核实数据和字段范围。
        return ResponseDTO.ok(service.queryTree(query));
    }

    /**
     * 查询仓库详情。执行流程：核实权限和参数 -> 按当前范围处理，失败交由统一异常处理。
     * @param id 记录标识
     * @return 授权范围内的处理结果
     */
    @GetMapping("/{id}")
    @SaCheckPermission(value = "basic:warehouse:query", type = "admin")
    @Operation(summary = "查询仓库详情")
    public ResponseDTO<BasicWarehouseVO> queryDetail(@PathVariable Long id) {
        // 查询仓库详情，由业务层核实数据和字段范围。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /**
     * 新建仓库。执行流程：核实权限和参数 -> 按当前范围处理，失败交由统一异常处理。
     * @param input 本次提交的定位或业务字段
     * @return 有权查看时返回新标识
     */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = "basic:warehouse:add", type = "admin")
    @Operation(summary = "新建仓库")
    public ResponseDTO<Long> create(@Valid @RequestBody BasicWarehouseAddDTO input) {
        // 新建仓库，由业务层核实数据和字段范围。
        Long id = service.create(input);
        // 审计取得真实主键后，再按查询范围收窄响应。
        return ResponseDTO.ok(service.visibleId(id));
    }

    /**
     * 修改仓库。执行流程：核实权限和参数 -> 按当前范围处理，失败交由统一异常处理。
     * @param input 本次提交的定位或业务字段
     * @return 空成功响应
     */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = "basic:warehouse:update", type = "admin")
    @Operation(summary = "修改仓库")
    public ResponseDTO<Void> update(@Valid @RequestBody BasicWarehouseUpdateDTO input) {
        // 修改仓库，由业务层核实数据和字段范围。
        service.update(input);
        return ResponseDTO.ok();
    }

    /**
     * 移动仓库。执行流程：核实权限和参数 -> 按当前范围处理，失败交由统一异常处理。
     * @param input 本次提交的定位或业务字段
     * @return 空成功响应
     */
    @PutMapping("/parent")
    @RepeatSubmit
    @SaCheckPermission(value = "basic:warehouse:move", type = "admin")
    @Operation(summary = "移动仓库")
    public ResponseDTO<Void> updateParent(@Validated({Default.class, BasicWarehouseUpdateDTO.Move.class}) @RequestBody BasicWarehouseUpdateDTO input) {
        // 移动仓库，由业务层核实数据和字段范围。
        service.move(input);
        return ResponseDTO.ok();
    }

    /**
     * 调换相邻仓库顺序。执行流程：核实权限和参数 -> 按当前范围处理，失败交由统一异常处理。
     * @param input 本次提交的定位或业务字段
     * @return 空成功响应
     */
    @PutMapping("/order")
    @RepeatSubmit
    @SaCheckPermission(value = {"basic:warehouse:up", "basic:warehouse:down"}, mode = SaMode.OR, type = "admin")
    @Operation(summary = "调换相邻仓库顺序")
    public ResponseDTO<Void> updateOrder(@Validated({Default.class, BasicWarehouseUpdateDTO.Order.class}) @RequestBody BasicWarehouseUpdateDTO input) {
        // 调换相邻仓库顺序，由业务层核实数据和字段范围。
        service.order(input);
        return ResponseDTO.ok();
    }

    /**
     * 删除仓库。执行流程：核实权限和参数 -> 按当前范围处理，失败交由统一异常处理。
     * @param input 本次提交的定位或业务字段
     * @return 空成功响应
     */
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = "basic:warehouse:delete", type = "admin")
    @Operation(summary = "删除仓库")
    public ResponseDTO<Void> delete(@Valid @RequestBody BasicWarehouseUpdateDTO input) {
        // 删除仓库，由业务层核实数据和字段范围。
        service.delete(input);
        return ResponseDTO.ok();
    }

    /**
     * 导出仓库。执行流程：核实权限和参数 -> 按当前范围处理，失败交由统一异常处理。
     * @param query 本次筛选与用途
     * @param response 下载响应
     */
    @GetMapping("/exports")
    @SaCheckPermission(value = {"basic:warehouse:query", "basic:warehouse:export"}, type = "admin")
    @Operation(summary = "导出仓库")
    public void export(@Validated(PageParam.Filter.class) @ModelAttribute BasicWarehouseQueryDTO query, HttpServletResponse response) throws IOException {
        // 导出仓库，由业务层核实数据和字段范围。
        service.export(query, response);
    }

    /**
     * 下载仓库模板。执行流程：核实权限和参数 -> 按当前范围处理，失败交由统一异常处理。
     * @param response 下载响应
     */
    @GetMapping("/import-template")
    @SaCheckPermission(value = "basic:warehouse:import", type = "admin")
    @Operation(summary = "下载仓库模板")
    public void downloadTemplate(HttpServletResponse response) throws IOException {
        // 下载仓库模板，由业务层核实数据和字段范围。
        importer.downloadTemplate(response);
    }

    /**
     * 导入仓库。执行流程：核实权限和参数 -> 按当前范围处理，失败交由统一异常处理。
     * @param file 首张工作表为业务数据的文件
     * @return 授权范围内的处理结果
     */
    @PostMapping("/imports/excel")
    @RepeatSubmit
    @SaCheckPermission(value = "basic:warehouse:import", type = "admin")
    @Operation(summary = "导入仓库")
    public ResponseDTO<ExcelImportResultVO<BasicWarehouseImportDTO>> importExcel(@RequestParam("file") MultipartFile file) {
        // 导入仓库，由业务层核实数据和字段范围。
        return ResponseDTO.ok(importer.importExcel(file));
    }

    /**
     * 提交修正后的仓库导入行。执行流程：核实权限和参数 -> 按当前范围处理，失败交由统一异常处理。
     * @param request 全量修正行
     * @return 授权范围内的处理结果
     */
    @PostMapping("/imports")
    @RepeatSubmit
    @SaCheckPermission(value = "basic:warehouse:import", type = "admin")
    @Operation(summary = "提交修正后的仓库导入行")
    public ResponseDTO<ExcelImportResultVO<BasicWarehouseImportDTO>> importRows(@RequestBody ExcelImportRequestDTO<BasicWarehouseImportDTO> request) {
        // 提交修正后的仓库导入行，由业务层核实数据和字段范围。
        return ResponseDTO.ok(importer.importRows(request));
    }
}
