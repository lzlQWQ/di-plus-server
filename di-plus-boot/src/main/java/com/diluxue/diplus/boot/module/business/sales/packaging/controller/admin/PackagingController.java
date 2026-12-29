package com.diluxue.diplus.boot.module.business.sales.packaging.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.sales.packaging.domain.dto.PackagingAddDTO;
import com.diluxue.diplus.boot.module.business.sales.packaging.domain.dto.PackagingUpdateDTO;
import com.diluxue.diplus.boot.module.business.sales.packaging.domain.dto.PackagingQueryDTO;
import com.diluxue.diplus.boot.module.business.sales.packaging.domain.vo.PackagingVO;
import com.diluxue.diplus.boot.module.business.sales.packaging.service.PackagingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import java.io.IOException;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.multipart.MultipartFile;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 客户包装方案维护与试算。
 * @author DiPlus
 * @since 2026/12/29
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "销售管理·客户包装与短溢")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/sales/packaging")
public class PackagingController {
    private final PackagingService service;
    private final PageWorkbook workbook;

    /** 按包装方案核对来源范围 -> 按明细稳定键输出有权动态列。 */
    @GetMapping("/{id}/row-fields/export")
    @SaCheckPermission(value = {"sales:packaging:query", "sales:packaging:export"}, type = "admin")
    @Operation(summary = "导出包装物明细动态列")
    public void exportRowFields(@PathVariable Long id, @RequestParam String section,
                                HttpServletResponse response) throws IOException {
        // 业务服务先读取授权的已保存明细。
        var row = service.workbook(id, false);
        workbook.exportRows(PageModule.valueOf("salesPackaging"), section, row, row.getVersion(), response);
    }

    /** 核对包装物行与停用状态 -> 预览导入差异，另走方案保存提交。 */
    @PostMapping(value = "/{id}/row-fields/import", consumes = "multipart/form-data")
    @SaCheckPermission(value = {"sales:packaging:query", "sales:packaging:update", "sales:packaging:import"}, type = "admin")
    @Operation(summary = "预览包装物明细动态列导入")
    @RepeatSubmit
    public ResponseDTO<Map<String, Map<String, List<String>>>> previewRowFields(
            @PathVariable Long id, @RequestParam String section, @RequestParam("file") MultipartFile file) {
        // 统一按页面版本、已保存方案版本与原行键检查，预览不落库。
        var row = service.workbook(id, true);
        return ResponseDTO.ok(workbook.previewRows(PageModule.valueOf("salesPackaging"), section, row, row.getVersion(), file));
    }

    /** 当前用户能看到的方案节点 -> 按客户或通用组展示。 */
    @GetMapping("/tree")
    @SaCheckPermission(value = "sales:packaging:query", type = "admin")
    @Operation(summary = "查询客户包装方案树")
    public ResponseDTO<List<PackagingVO>> queryTree() {
        // 选择器仅需名称和方案编号，不附动态值和价格。
        return ResponseDTO.ok(service.queryTree());
    }

    /** 先复核当前方案 -> 返回启用时冻结的各版包装物及其金额。 */
    @GetMapping("/{id}/snapshots")
    @SaCheckPermission(value = {"sales:packaging:query", "sales:packaging:history"}, type = "admin")
    @Operation(summary = "查询包装方案启用历史")
    public ResponseDTO<List<PackagingVO>> querySnapshots(@PathVariable Long id) {
        // 逐版复核来源与现有权限。
        return ResponseDTO.ok(service.querySnapshots(id));
    }

    /** 分页查询包装方案。检查权限和入参 -> 由服务校验业务条件 -> 返回授权结果。 */
    @GetMapping("/page")
    @SaCheckPermission(value = {"sales:packaging:query"}, type = "admin")
    @Operation(summary = "分页查询包装方案")
    public ResponseDTO<PageResult<PackagingVO>> queryPage(@Valid @ModelAttribute PackagingQueryDTO query) {
        // 分页查询包装方案失败由统一异常处理器返回。
        return ResponseDTO.ok(service.queryPage(query));
    }

    /** 查询包装方案详情。检查权限和入参 -> 由服务校验业务条件 -> 返回授权结果。 */
    @GetMapping("/{id}")
    @SaCheckPermission(value = {"sales:packaging:query"}, type = "admin")
    @Operation(summary = "查询包装方案详情")
    public ResponseDTO<PackagingVO> queryDetail(@PathVariable Long id) {
        // 查询包装方案详情失败由统一异常处理器返回。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /** 按销售订单试算短溢与箱价。检查权限和入参 -> 由服务校验业务条件 -> 返回授权结果。 */
    @GetMapping("/orders/{id}")
    @SaCheckPermission(value = {"sales:packaging:query", "sales:packaging:quote", "sales:order:query"}, type = "admin")
    @Operation(summary = "按销售订单试算短溢与箱价")
    public ResponseDTO<List<PackagingVO>> queryQuote(@PathVariable Long id, @Valid @ModelAttribute PackagingQueryDTO.Trial trial) {
        // 按销售订单试算短溢与箱价失败由统一异常处理器返回。
        return ResponseDTO.ok(service.quote(id, trial.getPackedQty()));
    }

    /** 新增包装方案。检查权限和入参 -> 由服务校验业务条件 -> 返回授权结果。 */
    @PostMapping
    @SaCheckPermission(value = {"sales:packaging:query", "sales:packaging:add"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "新增包装方案")
    public ResponseDTO<String> create(@Valid @RequestBody PackagingAddDTO input) {
        // 新增包装方案失败由统一异常处理器返回。
        return ResponseDTO.ok(service.create(input));
    }

    /** 复制包装方案。检查权限和入参 -> 由服务校验业务条件 -> 返回授权结果。 */
    @PostMapping("/copies")
    @SaCheckPermission(value = {"sales:packaging:query", "sales:packaging:add", "sales:packaging:copy"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "复制包装方案")
    public ResponseDTO<String> createCopy(@Valid @RequestBody PackagingUpdateDTO.Copy input) {
        // 复制包装方案失败由统一异常处理器返回。
        return ResponseDTO.ok(service.copy(input));
    }

    /** 修改停用的包装方案。检查权限和入参 -> 由服务校验业务条件 -> 返回授权结果。 */
    @PutMapping
    @SaCheckPermission(value = {"sales:packaging:query", "sales:packaging:update"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "修改停用的包装方案")
    public ResponseDTO<String> update(@Valid @RequestBody PackagingUpdateDTO input) {
        // 修改停用的包装方案失败由统一异常处理器返回。
        return ResponseDTO.ok(service.update(input));
    }

    /** 启停包装方案。检查权限和入参 -> 由服务校验业务条件 -> 返回授权结果。 */
    @PutMapping("/status")
    @SaCheckPermission(value = {"sales:packaging:query", "sales:packaging:disabled"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "启停包装方案")
    public ResponseDTO<String> updateSchemeStatus(@Valid @RequestBody PackagingUpdateDTO.Status input) {
        // 启停包装方案失败由统一异常处理器返回。
        return ResponseDTO.ok(service.changeStatus(input));
    }

    /** 删除停用的包装方案。检查权限和入参 -> 由服务校验业务条件 -> 返回授权结果。 */
    @DeleteMapping
    @SaCheckPermission(value = {"sales:packaging:query", "sales:packaging:delete"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "删除停用的包装方案")
    public ResponseDTO<String> delete(@Valid @RequestBody PackagingUpdateDTO.Key input) {
        // 删除停用的包装方案失败由统一异常处理器返回。
        return ResponseDTO.ok(service.delete(input));
    }
}
