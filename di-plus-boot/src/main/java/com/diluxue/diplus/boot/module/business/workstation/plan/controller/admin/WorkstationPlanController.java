package com.diluxue.diplus.boot.module.business.workstation.plan.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.workstation.plan.domain.dto.WorkstationPlanUpdateDTO;
import com.diluxue.diplus.boot.module.business.workstation.plan.domain.dto.query.WorkstationPlanQueryDTO;
import com.diluxue.diplus.boot.module.business.workstation.plan.domain.vo.WorkstationPlanExcelVO;
import com.diluxue.diplus.boot.module.business.workstation.plan.domain.vo.WorkstationPlanVO;
import com.diluxue.diplus.boot.module.business.workstation.plan.service.WorkstationDispatchService;
import com.diluxue.diplus.boot.module.business.workstation.plan.service.WorkstationPlanReader;
import com.diluxue.diplus.boot.module.business.workstation.plan.service.WorkstationPlanService;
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
 * 工位方案和真实派工来源。参数由校验器检查，所有业务范围在服务层执行。
 * @author DiPlus
 * @since 2026/12/31
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "生产执行·工位方案")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/workstation/plan")
public class WorkstationPlanController {
    private final WorkstationPlanReader reader;
    private final PageWorkbook workbook;
    private final WorkstationPlanService service;
    private final WorkstationDispatchService dispatch;

    /** 分页查询。复核输入与来源权限后返回授权范围内结果。 */
    @GetMapping("/page")
    @SaCheckPermission(value = {"workstation:plan:query"}, type = "admin")
    @Operation(summary = "工位方案·分页查询")
    public ResponseDTO<PageResult<WorkstationPlanVO>> queryPage(@Valid @ModelAttribute WorkstationPlanQueryDTO input) {
        return ResponseDTO.ok(reader.queryPage(input));
    }

    /** 查看详情。复核输入与来源权限后返回授权范围内结果。 */
    @GetMapping("/{id}")
    @SaCheckPermission(value = {"workstation:plan:query"}, type = "admin")
    @Operation(summary = "工位方案·查看详情")
    public ResponseDTO<WorkstationPlanVO> queryDetail(@PathVariable @Positive Long id) {
        return ResponseDTO.ok(reader.queryDetail(id));
    }

    /** 查询授权来源。复核输入与来源权限后返回授权范围内结果。 */
    @GetMapping("/options")
    @SaCheckPermission(value = {"workstation:plan:query"}, type = "admin")
    @Operation(summary = "工位方案·查询授权来源")
    public ResponseDTO<List<SelectOptionVO>> queryOptions(@RequestParam @Size(max = 16) String source,
            @RequestParam(required = false) @Positive Long ownerId,
            @RequestParam(defaultValue = "false") boolean borrowed,
            @RequestParam(required = false) @Size(max = 100) String keyword) {
        return ResponseDTO.ok(reader.queryOptions(source, ownerId, borrowed, keyword));
    }

    /** 查询制单工序。复核输入与来源权限后返回授权范围内结果。 */
    @GetMapping("/operations")
    @SaCheckPermission(value = {"workstation:plan:query"}, type = "admin")
    @Operation(summary = "工位方案·查询制单工序")
    public ResponseDTO<WorkstationPlanVO.Operations> queryOperations(@RequestParam @Positive Long mpsId) {
        return ResponseDTO.ok(reader.operations(mpsId));
    }

    /** 预览复制工序。复核输入与来源权限后返回授权范围内结果。 */
    @GetMapping("/copies/preview")
    @SaCheckPermission(value = {"workstation:plan:query", "workstation:plan:copy"}, type = "admin")
    @Operation(summary = "工位方案·预览复制工序")
    public ResponseDTO<WorkstationPlanVO.Preview> previewCopy(@RequestParam @Positive Long sourceId,
            @RequestParam @PositiveOrZero Integer sourceVersion, @RequestParam @Positive Long mpsId,
            @RequestParam(defaultValue = "false") boolean skipBorrowed,
            @RequestParam(defaultValue = "false") boolean append) {
        return ResponseDTO.ok(service.copyPreview(sourceId, sourceVersion, mpsId, skipBorrowed, append));
    }

    /** 选择派工来源。复核输入与来源权限后返回授权范围内结果。 */
    @GetMapping("/dispatch-lines")
    @SaCheckPermission(value = {"workstation:plan:query", "workstation:plan:dispatch", "dispatch:job:query", "dispatch:job:add"}, type = "admin")
    @Operation(summary = "工位方案·选择派工来源")
    public ResponseDTO<List<WorkstationPlanVO.Choice>> queryDispatchLines(@RequestParam @Positive Long ticketId,
            @RequestParam @Positive Long operationId, @RequestParam(required = false) @Positive Long employeeId,
            @RequestParam(required = false) @Positive Long stepId) {
        return ResponseDTO.ok(dispatch.choices(ticketId, operationId, employeeId, stepId));
    }

    /** 只按当前可查的派工单追溯实际绑定的方案。 */
    @GetMapping("/dispatches/{id}")
    @SaCheckPermission(value = {"workstation:plan:query", "dispatch:job:query"}, type = "admin")
    @Operation(summary = "工位方案·追溯派工来源")
    public ResponseDTO<List<WorkstationPlanVO.Trace>> queryTrace(@PathVariable @Positive Long id) {
        return ResponseDTO.ok(dispatch.trace(id));
    }

    /** 新增草稿。复核输入与来源权限后返回授权范围内结果。 */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"workstation:plan:query", "workstation:plan:add"}, type = "admin")
    @Operation(summary = "工位方案·新增草稿")
    public ResponseDTO<String> create(@Valid @RequestBody WorkstationPlanUpdateDTO input) {
        return ResponseDTO.ok(service.create(input));
    }

    /** 保存草稿。复核输入与来源权限后返回授权范围内结果。 */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"workstation:plan:query", "workstation:plan:update"}, type = "admin")
    @Operation(summary = "工位方案·保存草稿")
    public ResponseDTO<String> update(@Valid @RequestBody WorkstationPlanUpdateDTO input) {
        return ResponseDTO.ok(service.update(input));
    }

    /** 复制已审方案。复核输入与来源权限后返回授权范围内结果。 */
    @PostMapping("/copies")
    @RepeatSubmit
    @SaCheckPermission(value = {"workstation:plan:query", "workstation:plan:add", "workstation:plan:copy"}, type = "admin")
    @Operation(summary = "工位方案·复制已审方案")
    public ResponseDTO<String> createCopy(@Valid @RequestBody WorkstationPlanUpdateDTO.Copy input) {
        return ResponseDTO.ok(service.copy(input));
    }

    /** 按当前目标草稿版本追加未分配的工序关系。 */
    @PutMapping("/copies")
    @RepeatSubmit
    @SaCheckPermission(value = {"workstation:plan:query", "workstation:plan:update", "workstation:plan:copy"}, type = "admin")
    @Operation(summary = "工位方案·追加工位分配")
    public ResponseDTO<String> updateCopy(@Valid @RequestBody WorkstationPlanUpdateDTO.Copy input) {
        return ResponseDTO.ok(service.append(input));
    }

    /** 审核方案。复核输入与来源权限后返回授权范围内结果。 */
    @PutMapping("/approval")
    @RepeatSubmit
    @SaCheckPermission(value = {"workstation:plan:query", "workstation:plan:approve"}, type = "admin")
    @Operation(summary = "工位方案·审核方案")
    public ResponseDTO<Void> updateApproval(@Valid @RequestBody WorkstationPlanUpdateDTO.Action input) {
        service.approve(input);
        return ResponseDTO.ok();
    }

    /** 撤销审核。复核输入与来源权限后返回授权范围内结果。 */
    @PutMapping("/revocation")
    @RepeatSubmit
    @SaCheckPermission(value = {"workstation:plan:query", "workstation:plan:unapprove"}, type = "admin")
    @Operation(summary = "工位方案·撤销审核")
    public ResponseDTO<Void> updateRevocation(@Valid @RequestBody WorkstationPlanUpdateDTO.Action input) {
        service.unapprove(input);
        return ResponseDTO.ok();
    }

    /** 作废草稿。复核输入与来源权限后返回授权范围内结果。 */
    @PutMapping("/cancellation")
    @RepeatSubmit
    @SaCheckPermission(value = {"workstation:plan:query", "workstation:plan:void"}, type = "admin")
    @Operation(summary = "工位方案·作废草稿")
    public ResponseDTO<Void> updateCancellation(@Valid @RequestBody WorkstationPlanUpdateDTO.Action input) {
        service.cancel(input);
        return ResponseDTO.ok();
    }

    /** 依方案派工。复核输入与来源权限后返回授权范围内结果。 */
    @PostMapping("/dispatches")
    @RepeatSubmit
    @SaCheckPermission(value = {"workstation:plan:query", "workstation:plan:dispatch", "dispatch:job:query", "dispatch:job:add"}, type = "admin")
    @Operation(summary = "工位方案·依方案派工")
    public ResponseDTO<String> createDispatch(@Valid @RequestBody WorkstationPlanUpdateDTO.Dispatch input) {
        return ResponseDTO.ok(dispatch.dispatch(input));
    }

    /** 同条件全量导出，受限字段由服务投影和统一 Excel 组件双重过滤。 */
    @GetMapping("/exports")
    @SaCheckPermission(value = {"workstation:plan:query", "workstation:plan:export"}, type = "admin")
    @Operation(summary = "工位方案·导出")
    public void export(@Valid @ModelAttribute WorkstationPlanQueryDTO input, HttpServletResponse response) throws IOException {
        var sheet = reader.exportRows(input);
        ExcelUtil.exportExcelWithDynamicColumns(response, "工位方案.xlsx", WorkstationPlanExcelVO.class, sheet.rows(), sheet.columns());
    }

    /** 仅导出指定方案的授权分配明细，动态列按当前有效布局处理。 */
    @GetMapping("/{id}/lines/exports")
    @SaCheckPermission(value = {"workstation:plan:query", "workstation:plan:export"}, type = "admin")
    @Operation(summary = "工位方案·导出明细")
    public void exportLines(@PathVariable @Positive Long id, HttpServletResponse response) throws IOException {
        var sheet = reader.exportLines(id);
        ExcelUtil.exportExcelWithDynamicColumns(response, "工位分配.xlsx", WorkstationPlanExcelVO.Line.class, sheet.rows(), sheet.columns());
    }

    /**
     * 读取原单和现有行，在当前可见列内输出含行键和版本的工作簿。
     * @param id 已保存的工位方案主键
     * @param section 仅接受 lines
     * @param response 下载响应
     * @throws IOException 工作簿输出失败
     */
    @GetMapping("/{id}/row-fields/export")
    @SaCheckPermission(value = {"workstation:plan:query", "workstation:plan:export"}, type = "admin")
    @Operation(summary = "工位方案·导出明细动态字段")
    public void exportRowFields(@PathVariable @Positive Long id, @RequestParam String section,
                                HttpServletResponse response) throws IOException {
        var doc = reader.lineDocument(id, section, false);
        workbook.exportRows(PageModule.workstationPlan, section, doc, doc.getVersion(), response);
    }

    /**
     * 校验当前草稿、原行和工作簿版本，返回可合并到原单草稿的补丁。
     * @param id 已保存的工位方案主键
     * @param section 仅接受 lines
     * @param file 由本单授权导出后填写的明细工作簿
     * @return 按持久化明细主键索引的动态列补丁，不保存单据
     */
    @RepeatSubmit
    @PostMapping(value = "/{id}/row-fields/import", consumes = "multipart/form-data")
    @SaCheckPermission(value = {"workstation:plan:query", "workstation:plan:import", "workstation:plan:update"}, type = "admin")
    @Operation(summary = "工位方案·预览明细动态字段导入")
    public ResponseDTO<Map<String, Map<String, List<String>>>> previewRowFields(@PathVariable @Positive Long id,
            @RequestParam String section, @RequestParam("file") MultipartFile file) {
        var doc = reader.lineDocument(id, section, true);
        return ResponseDTO.ok(workbook.previewRows(PageModule.workstationPlan, section, doc, doc.getVersion(), file));
    }
}
