package com.diluxue.diplus.boot.module.business.annual.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.annual.domain.dto.AnnualAllocationUpdateDTO;
import com.diluxue.diplus.boot.module.business.annual.domain.dto.query.AnnualAllocationQueryDTO;
import com.diluxue.diplus.boot.module.business.annual.domain.vo.AnnualAllocationExcelVO;
import com.diluxue.diplus.boot.module.business.annual.domain.vo.AnnualAllocationVO;
import com.diluxue.diplus.boot.module.business.annual.service.AnnualAllocationReader;
import com.diluxue.diplus.boot.module.business.annual.service.AnnualAllocationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.io.IOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 企划分配和真实派工来源。参数由校验器检查，所有业务范围在服务层执行。
 * @author DiPlus
 * @since 2026/12/31
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "研发·企划分配")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/annual/allocation")
public class AnnualAllocationController {
    private final AnnualAllocationReader reader;
    private final AnnualAllocationService service;

    /** 分页查询。复核输入与来源权限后返回授权范围内结果。 */
    @GetMapping("/page")
    @SaCheckPermission(value = {"annual:allocation:query"}, type = "admin")
    @Operation(summary = "企划分配·分页查询")
    public ResponseDTO<PageResult<AnnualAllocationVO>> queryPage(@Valid @ModelAttribute AnnualAllocationQueryDTO input) {
        return ResponseDTO.ok(reader.queryPage(input));
    }

    /** 查看详情。复核输入与来源权限后返回授权范围内结果。 */
    @GetMapping("/{id}")
    @SaCheckPermission(value = {"annual:allocation:query"}, type = "admin")
    @Operation(summary = "企划分配·查看详情")
    public ResponseDTO<AnnualAllocationVO> queryDetail(@PathVariable @Positive Long id) {
        return ResponseDTO.ok(reader.queryDetail(id));
    }

    /** 查询授权来源。复核输入与来源权限后返回授权范围内结果。 */
    @GetMapping("/options")
    @SaCheckPermission(value = {"annual:allocation:query"}, type = "admin")
    @Operation(summary = "企划分配·查询授权来源")
    public ResponseDTO<List<SelectOptionVO>> queryOptions(@RequestParam @Size(max = 16) String source,
            @RequestParam(required = false) @Positive Long parentId,
            @RequestParam(required = false) @Size(max = 100) String keyword) {
        return ResponseDTO.ok(reader.queryOptions(source, parentId, keyword));
    }

    /** 新增草稿。复核输入与来源权限后返回授权范围内结果。 */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"annual:allocation:query", "annual:allocation:add"}, type = "admin")
    @Operation(summary = "企划分配·新增草稿")
    public ResponseDTO<String> create(@Valid @RequestBody AnnualAllocationUpdateDTO input) {
        return ResponseDTO.ok(service.create(input));
    }

    /** 保存草稿。复核输入与来源权限后返回授权范围内结果。 */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"annual:allocation:query", "annual:allocation:update"}, type = "admin")
    @Operation(summary = "企划分配·保存草稿")
    public ResponseDTO<String> update(@Valid @RequestBody AnnualAllocationUpdateDTO input) {
        return ResponseDTO.ok(service.update(input));
    }

    /** 审核企划分配。复核输入与来源权限后返回授权范围内结果。 */
    @PutMapping("/approval")
    @RepeatSubmit
    @SaCheckPermission(value = {"annual:allocation:query", "annual:allocation:approve"}, type = "admin")
    @Operation(summary = "企划分配·审核企划分配")
    public ResponseDTO<Void> updateApproval(@Valid @RequestBody AnnualAllocationUpdateDTO.Action input) {
        service.approve(input);
        return ResponseDTO.ok();
    }

    /** 撤销审核。复核输入与来源权限后返回授权范围内结果。 */
    @PutMapping("/revocation")
    @RepeatSubmit
    @SaCheckPermission(value = {"annual:allocation:query", "annual:allocation:unapprove"}, type = "admin")
    @Operation(summary = "企划分配·撤销审核")
    public ResponseDTO<Void> updateRevocation(@Valid @RequestBody AnnualAllocationUpdateDTO.Action input) {
        service.unapprove(input);
        return ResponseDTO.ok();
    }

    /** 作废草稿。复核输入与来源权限后返回授权范围内结果。 */
    @PutMapping("/cancellation")
    @RepeatSubmit
    @SaCheckPermission(value = {"annual:allocation:query", "annual:allocation:void"}, type = "admin")
    @Operation(summary = "企划分配·作废草稿")
    public ResponseDTO<Void> updateCancellation(@Valid @RequestBody AnnualAllocationUpdateDTO.Action input) {
        service.cancel(input);
        return ResponseDTO.ok();
    }


    /** 复核本批真实名额，逐款回读后再提交。 */
    @PostMapping("/items")
    @RepeatSubmit
    @SaCheckPermission(value = {"annual:allocation:query", "annual:allocation:generate", "product:item:add", "product:item:query"}, type = "admin")
    @Operation(summary = "企划分配·生成设计款")
    public ResponseDTO<Void> createItems(@Valid @RequestBody AnnualAllocationUpdateDTO.Generate input) {
        service.generate(input);
        return ResponseDTO.ok();
    }

    /** 同条件全量导出，受限字段由服务投影和统一 Excel 组件双重过滤。 */
    @GetMapping("/exports")
    @SaCheckPermission(value = {"annual:allocation:query", "annual:allocation:export"}, type = "admin")
    @Operation(summary = "企划分配·导出")
    public void export(@Valid @ModelAttribute AnnualAllocationQueryDTO input, HttpServletResponse response) throws IOException {
        var sheet = reader.exportRows(input);
        ExcelUtil.exportExcelWithDynamicColumns(response, "企划分配.xlsx", AnnualAllocationExcelVO.class, sheet.rows(), sheet.columns());
    }

    /** 仅导出指定单据的授权明细，动态列按当前有效布局处理。 */
    @GetMapping("/{id}/lines/exports")
    @SaCheckPermission(value = {"annual:allocation:query", "annual:allocation:export"}, type = "admin")
    @Operation(summary = "企划分配·导出明细")
    public void exportLines(@PathVariable @Positive Long id, HttpServletResponse response) throws IOException {
        var sheet = reader.exportLines(id);
        ExcelUtil.exportExcelWithDynamicColumns(response, "企划分配明细.xlsx", AnnualAllocationExcelVO.Line.class, sheet.rows(), sheet.columns());
    }
}
