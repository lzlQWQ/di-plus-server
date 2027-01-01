package com.diluxue.diplus.boot.module.business.annual.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.annual.domain.dto.AnnualPlanUpdateDTO;
import com.diluxue.diplus.boot.module.business.annual.domain.dto.query.AnnualPlanQueryDTO;
import com.diluxue.diplus.boot.module.business.annual.domain.vo.AnnualPlanExcelVO;
import com.diluxue.diplus.boot.module.business.annual.domain.vo.AnnualPlanVO;
import com.diluxue.diplus.boot.module.business.annual.service.AnnualPlanReader;
import com.diluxue.diplus.boot.module.business.annual.service.AnnualPlanService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * 年度企划和真实派工来源。参数由校验器检查，所有业务范围在服务层执行。
 * @author DiPlus
 * @since 2026/12/31
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "研发·年度企划")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/annual/plan")
public class AnnualPlanController {
    private final AnnualPlanReader reader;
    private final PageWorkbook workbook;
    private final AnnualPlanService service;

    /** 分页查询。复核输入与来源权限后返回授权范围内结果。 */
    @GetMapping("/page")
    @SaCheckPermission(value = {"annual:plan:query"}, type = "admin")
    @Operation(summary = "年度企划·分页查询")
    public ResponseDTO<PageResult<AnnualPlanVO>> queryPage(@Valid @ModelAttribute AnnualPlanQueryDTO input) {
        return ResponseDTO.ok(reader.queryPage(input));
    }

    /** 查看详情。复核输入与来源权限后返回授权范围内结果。 */
    @GetMapping("/{id}")
    @SaCheckPermission(value = {"annual:plan:query"}, type = "admin")
    @Operation(summary = "年度企划·查看详情")
    public ResponseDTO<AnnualPlanVO> queryDetail(@PathVariable @Positive Long id) {
        return ResponseDTO.ok(reader.queryDetail(id));
    }

    /** 查询授权来源。复核输入与来源权限后返回授权范围内结果。 */
    @GetMapping("/options")
    @SaCheckPermission(value = {"annual:plan:query"}, type = "admin")
    @Operation(summary = "年度企划·查询授权来源")
    public ResponseDTO<List<SelectOptionVO>> queryOptions(@RequestParam @Size(max = 16) String source,
            @RequestParam(required = false) @Positive Long parentId,
            @RequestParam(required = false) @Size(max = 100) String keyword) {
        return ResponseDTO.ok(reader.queryOptions(source, parentId, keyword));
    }

    /** 新增草稿。复核输入与来源权限后返回授权范围内结果。 */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"annual:plan:query", "annual:plan:add"}, type = "admin")
    @Operation(summary = "年度企划·新增草稿")
    public ResponseDTO<String> create(@Valid @RequestBody AnnualPlanUpdateDTO input) {
        return ResponseDTO.ok(service.create(input));
    }

    /** 保存草稿。复核输入与来源权限后返回授权范围内结果。 */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"annual:plan:query", "annual:plan:update"}, type = "admin")
    @Operation(summary = "年度企划·保存草稿")
    public ResponseDTO<String> update(@Valid @RequestBody AnnualPlanUpdateDTO input) {
        return ResponseDTO.ok(service.update(input));
    }

    /** 审核年度企划。复核输入与来源权限后返回授权范围内结果。 */
    @PutMapping("/approval")
    @RepeatSubmit
    @SaCheckPermission(value = {"annual:plan:query", "annual:plan:approve"}, type = "admin")
    @Operation(summary = "年度企划·审核年度企划")
    public ResponseDTO<Void> updateApproval(@Valid @RequestBody AnnualPlanUpdateDTO.Action input) {
        service.approve(input);
        return ResponseDTO.ok();
    }

    /** 撤销审核。复核输入与来源权限后返回授权范围内结果。 */
    @PutMapping("/revocation")
    @RepeatSubmit
    @SaCheckPermission(value = {"annual:plan:query", "annual:plan:unapprove"}, type = "admin")
    @Operation(summary = "年度企划·撤销审核")
    public ResponseDTO<Void> updateRevocation(@Valid @RequestBody AnnualPlanUpdateDTO.Action input) {
        service.unapprove(input);
        return ResponseDTO.ok();
    }

    /** 作废草稿。复核输入与来源权限后返回授权范围内结果。 */
    @PutMapping("/cancellation")
    @RepeatSubmit
    @SaCheckPermission(value = {"annual:plan:query", "annual:plan:void"}, type = "admin")
    @Operation(summary = "年度企划·作废草稿")
    public ResponseDTO<Void> updateCancellation(@Valid @RequestBody AnnualPlanUpdateDTO.Action input) {
        service.cancel(input);
        return ResponseDTO.ok();
    }

    /** 同条件全量导出，受限字段由服务投影和统一 Excel 组件双重过滤。 */
    @GetMapping("/exports")
    @SaCheckPermission(value = {"annual:plan:query", "annual:plan:export"}, type = "admin")
    @Operation(summary = "年度企划·导出")
    public void export(@Valid @ModelAttribute AnnualPlanQueryDTO input, HttpServletResponse response) throws IOException {
        var sheet = reader.exportRows(input);
        ExcelUtil.exportExcelWithDynamicColumns(response, "年度企划.xlsx", AnnualPlanExcelVO.class, sheet.rows(), sheet.columns());
    }

    /** 仅导出指定单据的授权明细，动态列按当前有效布局处理。 */
    @GetMapping("/{id}/lines/exports")
    @SaCheckPermission(value = {"annual:plan:query", "annual:plan:export"}, type = "admin")
    @Operation(summary = "年度企划·导出明细")
    public void exportLines(@PathVariable @Positive Long id, HttpServletResponse response) throws IOException {
        var sheet = reader.exportLines(id);
        ExcelUtil.exportExcelWithDynamicColumns(response, "年度企划明细.xlsx", AnnualPlanExcelVO.Line.class, sheet.rows(), sheet.columns());
    }

    /**
     * 读取原单和现有行，在当前可见列内输出含行键和版本的工作簿。
     * @param id 已保存的年度企划主键
     * @param section 仅接受 lines
     * @param response 下载响应
     * @throws IOException 工作簿输出失败
     */
    @GetMapping("/{id}/row-fields/export")
    @SaCheckPermission(value = {"annual:plan:query", "annual:plan:export"}, type = "admin")
    @Operation(summary = "年度企划·导出明细动态字段")
    public void exportRowFields(@PathVariable @Positive Long id, @RequestParam String section,
                                HttpServletResponse response) throws IOException {
        var doc = reader.lineDocument(id, section, false);
        workbook.exportRows(PageModule.annualPlan, section, doc, doc.getVersion(), response);
    }

    /**
     * 校验当前草稿、原行和工作簿版本，返回可合并到原单草稿的补丁。
     * @param id 已保存的年度企划主键
     * @param section 仅接受 lines
     * @param file 由本单授权导出后填写的明细工作簿
     * @return 按持久化明细主键索引的动态列补丁，不保存单据
     */
    @RepeatSubmit
    @PostMapping(value = "/{id}/row-fields/import", consumes = "multipart/form-data")
    @SaCheckPermission(value = {"annual:plan:query", "annual:plan:import", "annual:plan:update"}, type = "admin")
    @Operation(summary = "年度企划·预览明细动态字段导入")
    public ResponseDTO<Map<String, Map<String, List<String>>>> previewRowFields(@PathVariable @Positive Long id,
            @RequestParam String section, @RequestParam("file") MultipartFile file) {
        var doc = reader.lineDocument(id, section, true);
        return ResponseDTO.ok(workbook.previewRows(PageModule.annualPlan, section, doc, doc.getVersion(), file));
    }
}
