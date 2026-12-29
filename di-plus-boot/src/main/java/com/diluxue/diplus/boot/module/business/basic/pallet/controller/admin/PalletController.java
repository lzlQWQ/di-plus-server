package com.diluxue.diplus.boot.module.business.basic.pallet.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.ResponseUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.basic.pallet.domain.dto.PalletAddDTO;
import com.diluxue.diplus.boot.module.business.basic.pallet.domain.dto.PalletQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.pallet.domain.dto.PalletUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.pallet.domain.vo.PalletVO;
import com.diluxue.diplus.boot.module.business.basic.pallet.domain.vo.PalletExcelVO;
import com.diluxue.diplus.boot.module.business.basic.pallet.service.PalletService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import java.io.IOException;
import java.util.List;
import java.util.Map;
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
 * 托盘档案和仓位报表。
 * @author Codex
 * @since 2026/12/29
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "基础档案·托盘档案")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/basic/pallet")
public class PalletController {
    private final PalletService service;
    private final PageWorkbook workbook;
    private final ResponseUtil responses;

    /** 校验访问权和入参 -> 分页查询托盘 -> 统一包装响应。 */
    @Operation(summary = "分页查询托盘")
    @GetMapping("/page")
    @SaCheckPermission(value = {"basic:pallet:query"}, type = "admin")
    public ResponseDTO<PageResult<PalletVO>> queryPage(@Valid @ModelAttribute PalletQueryDTO query) {
        // 由领域服务复核范围、来源和字段权限。
        return ResponseDTO.ok(service.queryPage(query));
    }

    /** 校验访问权和入参 -> 查询托盘仓库与库位 -> 统一包装响应。 */
    @Operation(summary = "查询托盘仓库与库位")
    @GetMapping("/options")
    @SaCheckPermission(value = {"basic:pallet:query", "basic:warehouse:query"}, type = "admin")
    public ResponseDTO<List<SelectOptionVO>> queryOptions(@Valid @ModelAttribute PalletQueryDTO.Options query) {
        // 由领域服务复核范围、来源和字段权限。
        return ResponseDTO.ok(service.queryOptions(query));
    }

    /** 校验访问权和入参 -> 查询托盘详情 -> 统一包装响应。 */
    @Operation(summary = "查询托盘详情")
    @GetMapping("/{id}")
    @SaCheckPermission(value = {"basic:pallet:query"}, type = "admin")
    public ResponseDTO<PalletVO> queryDetail(@PathVariable Long id) {
        // 由领域服务复核范围、来源和字段权限。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /** 校验访问权和入参 -> 查询托盘变更历史 -> 统一包装响应。 */
    @Operation(summary = "查询托盘变更历史")
    @GetMapping("/{id}/history")
    @SaCheckPermission(value = {"basic:pallet:query", "support:dataChangeLog:query"}, type = "admin")
    public ResponseDTO<List<PalletVO.History>> queryHistory(@PathVariable Long id) {
        // 由领域服务复核范围、来源和字段权限。
        return ResponseDTO.ok(service.history(id));
    }

    /** 校验访问权和入参 -> 查询托盘仓位报表 -> 统一包装响应。 */
    @Operation(summary = "查询托盘仓位报表")
    @GetMapping("/report")
    @SaCheckPermission(value = {"basic:pallet:query", "basic:pallet:report"}, type = "admin")
    public ResponseDTO<List<PalletVO.Report>> queryReport(@Validated(PageParam.Filter.class) @ModelAttribute PalletQueryDTO query) {
        // 由领域服务复核范围、来源和字段权限。
        return ResponseDTO.ok(service.report(query));
    }

    /** 校验访问权和入参 -> 新建托盘 -> 统一包装响应。 */
    @Operation(summary = "新建托盘")
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"basic:pallet:query", "basic:pallet:add"}, type = "admin")
    public ResponseDTO<String> create(@Valid @RequestBody PalletAddDTO input) {
        // 由领域服务复核范围、来源和字段权限。
        return ResponseDTO.ok(service.create(input));
    }

    /** 校验访问权和入参 -> 修改托盘 -> 统一包装响应。 */
    @Operation(summary = "修改托盘")
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"basic:pallet:query", "basic:pallet:update"}, type = "admin")
    public ResponseDTO<Void> update(@Valid @RequestBody PalletUpdateDTO input) {
        // 由领域服务复核范围、来源和字段权限。
        service.update(input);
        return ResponseDTO.ok();
    }

    /** 校验访问权和入参 -> 删除托盘 -> 统一包装响应。 */
    @Operation(summary = "删除托盘")
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"basic:pallet:query", "basic:pallet:delete"}, type = "admin")
    public ResponseDTO<Void> delete(@Valid @RequestBody PalletUpdateDTO.Key input) {
        // 由领域服务复核范围、来源和字段权限。
        service.delete(input);
        return ResponseDTO.ok();
    }

    /** 校验访问权和入参 -> 箱贴装盘 -> 统一包装响应。 */
    @Operation(summary = "箱贴装盘")
    @PostMapping("/lines")
    @RepeatSubmit
    @SaCheckPermission(value = {"basic:pallet:query", "basic:pallet:load", "stock:packing:query"}, type = "admin")
    public ResponseDTO<Void> addBox(@Valid @RequestBody PalletUpdateDTO.Key input) {
        // 由领域服务复核范围、来源和字段权限。
        service.load(input);
        return ResponseDTO.ok();
    }

    /** 校验访问权和入参 -> 箱贴卸盘 -> 统一包装响应。 */
    @Operation(summary = "箱贴卸盘")
    @DeleteMapping("/lines")
    @RepeatSubmit
    @SaCheckPermission(value = {"basic:pallet:query", "basic:pallet:unload", "stock:packing:query"}, type = "admin")
    public ResponseDTO<Void> removeBox(@Valid @RequestBody PalletUpdateDTO.Key input) {
        // 由领域服务复核范围、来源和字段权限。
        service.unload(input);
        return ResponseDTO.ok();
    }

    /** 全条件查询 -> 空结果提示 -> 输出裁剪后的主表。 */
    @GetMapping("/exports")
    @Operation(summary = "导出托盘档案")
    @SaCheckPermission(value = {"basic:pallet:query", "basic:pallet:export"}, type = "admin")
    public void exportExcel(@Validated(PageParam.Filter.class) @ModelAttribute PalletQueryDTO query,
                            HttpServletResponse response) throws IOException {
        // 不以当前页替代全部命中记录。
        var data = service.exportRows(query);
        if (data.rows().isEmpty()) {
            responses.write(response, ResponseDTO.userErrorParam("没有可导出的托盘"));
            return;
        }
        ExcelUtil.exportExcelWithDynamicColumns(response, "托盘档案.xlsx", PalletExcelVO.class, data.rows(), data.columns());
    }

    /** 核对明细访问权 -> 在原档案版本下生成工作簿。 */
    @GetMapping("/{id}/row-fields/export")
    @Operation(summary = "导出托盘明细动态列")
    @SaCheckPermission(value = {"basic:pallet:query", "basic:pallet:export"}, type = "admin")
    public void exportRows(@PathVariable Long id, @RequestParam @Pattern(regexp = "lines") String section,
                           HttpServletResponse response) throws IOException {
        // 工作簿只处理已保存行。
        var doc = service.workbook(id, false);
        workbook.exportRows(PageModule.basicPallet, section, doc, doc.getVersion(), response);
    }

    /** 核对可编辑范围 -> 预览原行动态值 -> 托盘更新时再次核对版本。 */
    @PostMapping(value = "/{id}/row-fields/import", consumes = "multipart/form-data")
    @Operation(summary = "预览托盘明细动态列导入")
    @RepeatSubmit
    @SaCheckPermission(value = {"basic:pallet:query", "basic:pallet:update", "basic:pallet:import"}, type = "admin")
    public ResponseDTO<Map<String, Map<String, List<String>>>> previewRows(@PathVariable Long id,
            @RequestParam @Pattern(regexp = "lines") String section, @RequestParam("file") MultipartFile file) {
        // 沿用动态明细工作簿统一响应结构。
        var doc = service.workbook(id, true);
        return ResponseDTO.ok(workbook.previewRows(PageModule.basicPallet, section, doc, doc.getVersion(), file));
    }
}
