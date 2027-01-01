package com.diluxue.diplus.boot.module.business.material.process.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.material.process.constant.MaterialProcessSource;
import com.diluxue.diplus.boot.module.business.material.process.domain.dto.MaterialProcessActionDTO;
import com.diluxue.diplus.boot.module.business.material.process.domain.dto.MaterialProcessAddDTO;
import com.diluxue.diplus.boot.module.business.material.process.domain.dto.MaterialProcessUpdateDTO;
import com.diluxue.diplus.boot.module.business.material.process.domain.dto.query.MaterialProcessQueryDTO;
import com.diluxue.diplus.boot.module.business.material.process.domain.vo.MaterialProcessExcelVO;
import com.diluxue.diplus.boot.module.business.material.process.domain.vo.MaterialProcessVO;
import com.diluxue.diplus.boot.module.business.material.process.service.MaterialProcessService;
import com.diluxue.diplus.boot.module.business.material.process.service.MaterialProcessSources;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * 面料加工工序按开发单或正式面料独立维护。
 * @author Codex
 * @since 2026/12/31
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "物料管理·面料加工工序")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/material/process")
public class MaterialProcessController {

    private final MaterialProcessService service;
    private final MaterialProcessSources sources;
    private final PageWorkbook workbook;

    /** 原档选项逐一经过实际来源范围、字段和开放路径复核，名称仅用于显示。 */
    @GetMapping("/options/{field}")
    @SaCheckPermission(value = {"material:process:query"}, type = "admin")
    @Operation(summary = "面料加工工序·选择来源档案")
    public ResponseDTO<List<MaterialProcessVO.Option>> queryOptions(@PathVariable String field,
            @RequestParam MaterialProcessSource source, @RequestParam(required = false) String keyword) {
        return ResponseDTO.ok(sources.options(field, source, keyword));
    }

    /** 回读当前原档版本和受控标签，不按名称自动推断原档。 */
    @GetMapping("/owners/{id}")
    @SaCheckPermission(value = {"material:process:query"}, type = "admin")
    @Operation(summary = "面料加工工序·读取原档版本")
    public ResponseDTO<MaterialProcessVO.Option> queryOwnerOption(@PathVariable Long id, @RequestParam String ownerKind) {
        return ResponseDTO.ok(service.ownerOption(ownerKind, id));
    }

    /** 面料加工工序·分页查询，校验入参 -> 调用同范围业务服务 -> 返回授权结果。 */
    @GetMapping("/page")
    @SaCheckPermission(value = {"material:process:query"}, type = "admin")
    @Operation(summary = "面料加工工序·分页查询")
    public ResponseDTO<PageResult<MaterialProcessVO>> queryPage(@Valid @ModelAttribute MaterialProcessQueryDTO query) {
        // 服务层处理来源、字段和状态校验。
        return ResponseDTO.ok(service.queryPage(query));
    }

    /** 面料加工工序·查询详情，校验入参 -> 调用同范围业务服务 -> 返回授权结果。 */
    @GetMapping("/{id}")
    @SaCheckPermission(value = {"material:process:query"}, type = "admin")
    @Operation(summary = "面料加工工序·查询详情")
    public ResponseDTO<MaterialProcessVO> queryDetail(@PathVariable Long id) {
        // 服务层处理来源、字段和状态校验。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /** 面料加工工序·新增，校验入参 -> 调用同范围业务服务 -> 返回授权结果。 */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"material:process:query", "material:process:add"}, type = "admin")
    @Operation(summary = "面料加工工序·新增")
    public ResponseDTO<String> create(@Valid @RequestBody MaterialProcessAddDTO input) {
        // 服务层处理来源、字段和状态校验。
        return ResponseDTO.ok(service.create(input));
    }

    /** 面料加工工序·修改，校验入参 -> 调用同范围业务服务 -> 返回授权结果。 */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"material:process:query", "material:process:update"}, type = "admin")
    @Operation(summary = "面料加工工序·修改")
    public ResponseDTO<Void> update(@Valid @RequestBody MaterialProcessUpdateDTO input) {
        // 服务层处理来源、字段和状态校验。
        service.update(input);
        // 更新不回显受控数据，调用方重新读取当前版本。
        return ResponseDTO.ok();
    }

    /** 面料加工工序·删除，校验入参 -> 调用同范围业务服务 -> 返回授权结果。 */
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"material:process:query", "material:process:delete"}, type = "admin")
    @Operation(summary = "面料加工工序·删除")
    public ResponseDTO<Void> delete(@Valid @RequestBody MaterialProcessActionDTO input) {
        // 服务层处理来源、字段和状态校验。
        service.delete(input);
        // 删除成功不返回旧内容。
        return ResponseDTO.ok();
    }

    /** 面料加工工序·导出，校验入参 -> 调用同范围业务服务 -> 返回授权结果。 */
    @GetMapping("/exports")
    @SaCheckPermission(value = {"material:process:query", "material:process:export"}, type = "admin")
    @Operation(summary = "面料加工工序·导出")
    public void export(@Valid @ModelAttribute MaterialProcessQueryDTO query, HttpServletResponse response) throws IOException {
        // 服务层处理来源、字段和状态校验。
        var sheet = service.exportRows(query);
        // 固定列由统一字段注册裁剪，动态列按同次查询的授权布局追加。
        ExcelUtil.exportExcelWithDynamicColumns(response, "面料加工工序.xlsx", MaterialProcessExcelVO.class, sheet.rows(), sheet.columns());
    }

    /** 审核前由服务核实原档版本、当前状态及权限。 */
    @PutMapping("/approve")
    @RepeatSubmit
    @SaCheckPermission(value = {"material:process:query", "material:process:approve"}, type = "admin")
    @Operation(summary = "面料加工工序·审核")
    public ResponseDTO<Void> updateApproval(@Valid @RequestBody MaterialProcessActionDTO input) {
        service.approve(input);
        return ResponseDTO.ok();
    }

    /** 撤销审核前由服务核实原档版本、当前状态及权限。 */
    @PutMapping("/unapprove")
    @RepeatSubmit
    @SaCheckPermission(value = {"material:process:query", "material:process:unapprove"}, type = "admin")
    @Operation(summary = "面料加工工序·撤销审核")
    public ResponseDTO<Void> removeApproval(@Valid @RequestBody MaterialProcessActionDTO input) {
        service.unapprove(input);
        return ResponseDTO.ok();
    }

    /** 同步至正式面料前由服务核实原档版本、当前状态及权限。 */
    @PutMapping("/transfer")
    @RepeatSubmit
    @SaCheckPermission(value = {"material:process:query", "material:process:transfer", "material:item:query", "material:item:update"}, type = "admin")
    @Operation(summary = "面料加工工序·同步至正式面料")
    public ResponseDTO<String> executeTransfer(@Valid @RequestBody MaterialProcessActionDTO.Transfer input) {
        return ResponseDTO.ok(service.transfer(input));
    }

    /**
     * 核实已保存行及原单权限 -> 交给通用明细工作簿按授权导出。
     * @param id 工序档案主键
     * @param section 工序、用料或工艺明细组
     * @param response 文件响应，校验失败时不打开下载流
     * @throws IOException 工作簿输出失败
     */
    @GetMapping("/{id}/row-fields/export")
    @SaCheckPermission(value = {"material:process:query", "material:process:export"}, type = "admin")
    @Operation(summary = "导出面料加工工序明细动态字段")
    public void exportRowFields(@PathVariable Long id, @RequestParam String section, HttpServletResponse response)
            throws IOException {
        // 不接收前端提供的原行集合。
        var document = service.lineDocument(id, section, false);
        workbook.exportRows(PageModule.materialProcess, section, document, document.getVersion(), response);
    }

    /**
     * 核对草稿原行 -> 校验工作簿 -> 返回预览，由原工序档案的保存动作最终写入。
     * @param id 工序档案主键
     * @param section 工序、用料或工艺明细组
     * @param file 已授权的明细工作簿
     * @return 公共预览结构，行键不匹配或导入权限失效时拒绝
     */
    @RepeatSubmit
    @PostMapping(value = "/{id}/row-fields/import", consumes = "multipart/form-data")
    @SaCheckPermission(value = {"material:process:query", "material:process:import",
            "material:process:update"}, type = "admin")
    @Operation(summary = "预览面料加工工序明细动态字段导入")
    public ResponseDTO<Map<String, Map<String, List<String>>>> previewRowFields(@PathVariable Long id,
            @RequestParam String section, @RequestParam("file") MultipartFile file) {
        // 按原工作簿协议返回草稿预览，不在文件上传阶段保存业务值。
        var document = service.lineDocument(id, section, true);
        return ResponseDTO.ok(workbook.previewRows(PageModule.materialProcess, section, document, document.getVersion(), file));
    }
}
