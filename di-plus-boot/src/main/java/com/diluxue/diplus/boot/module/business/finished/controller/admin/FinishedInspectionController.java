package com.diluxue.diplus.boot.module.business.finished.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.ResponseUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.finished.domain.dto.FinishedInspectionDTO;
import com.diluxue.diplus.boot.module.business.finished.domain.dto.FinishedInspectionQueryDTO;
import com.diluxue.diplus.boot.module.business.finished.domain.vo.FinishedInspectionVO;
import com.diluxue.diplus.boot.module.business.finished.service.FinishedInspectionService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * 成品检验单。页面和开放平台使用相同的业务及权限校验。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@RestController
@RequestMapping("/admin/quality/finished")
@SaCheckLogin(type = "admin")
@Tag(name = "成品检验单")
@OperateLog(recordResponseData = false)
@RequiredArgsConstructor
public class FinishedInspectionController {
    private final FinishedInspectionService service;
    private final ResponseUtil responses;
    private final PageWorkbook workbook;

    /** 分页并按当前授权读取单据。 */
    @GetMapping("/page")
    @SaCheckPermission(value = "quality:finished:query", type = "admin")
    @Operation(summary = "查询成品检验单列表")
    public ResponseDTO<PageResult<FinishedInspectionVO>> queryPage(@ModelAttribute @Valid FinishedInspectionQueryDTO query) {
        return ResponseDTO.ok(service.page(query));
    }

    /** 查看送检时的原始技术标准，保留已作废记录。 */
    @GetMapping("/{id}")
    @SaCheckPermission(value = "quality:finished:query", type = "admin")
    @Operation(summary = "查询成品检验单详情")
    public ResponseDTO<FinishedInspectionVO> queryDetail(@PathVariable @Positive Long id) {
        return ResponseDTO.ok(new FinishedInspectionVO(service.detail(id)));
    }

    /** 单据变更仅返回操作和时间。 */
    @GetMapping("/{id}/history")
    @SaCheckPermission(value = {"quality:finished:query", "quality:finished:history"}, type = "admin")
    @Operation(summary = "查看成品检验单变更记录")
    public ResponseDTO<List<FinishedInspectionVO.History>> queryHistory(@PathVariable @Positive Long id) {
        return ResponseDTO.ok(service.history(id));
    }

    /** 打印前重新核对权限和业务范围，只返回纸面内容。 */
    @GetMapping("/{id}/paper")
    @SaCheckPermission(value = {"quality:finished:query", "quality:finished:print"}, type = "admin")
    @Operation(summary = "打印成品检验单")
    public ResponseDTO<List<ExcelUtil.DynamicColumn>> queryPaper(@PathVariable @Positive Long id) {
        return ResponseDTO.ok(service.paper(id));
    }

    /** 初检从制单或样品订单配码带入，复检由原单定位并按送检日匹配客户方案。 */
    @GetMapping("/preview")
    @SaCheckPermission(value = "quality:finished:query", type = "admin")
    @Operation(summary = "预览成品检验项目和客户方案")
    public ResponseDTO<FinishedInspectionVO> queryPreview(@Valid @ModelAttribute FinishedInspectionQueryDTO.Preview input) {
        return ResponseDTO.ok(new FinishedInspectionVO(service.preview(input.mpsId(), input.mpsLineId(), input.sampleId(), input.sampleLineId(),
                input.parentId(), input.date())));
    }

    /**
     * 新建成品检验单，在业务事务中核验来源、单据范围及版本。
     * @param input 检验草稿
     * @return 当前检验单主键
     */
    @PostMapping
    @SaCheckPermission(value = {"quality:finished:query", "quality:finished:add"}, type = "admin")
    @Operation(summary = "新建成品检验单")
    @RepeatSubmit
    public ResponseDTO<String> createRecord(@Valid @RequestBody FinishedInspectionDTO input) {
        // 只允许本入口对应的动作。
        return ResponseDTO.ok(service.save(input, "add"));
    }

    /**
     * 修改成品检验草稿，在业务事务中核验来源、单据范围及版本。
     * @param input 检验草稿
     * @return 当前检验单主键
     */
    @PutMapping
    @SaCheckPermission(value = {"quality:finished:query", "quality:finished:update"}, type = "admin")
    @Operation(summary = "修改成品检验草稿")
    @RepeatSubmit
    public ResponseDTO<String> updateRecord(@Valid @RequestBody FinishedInspectionDTO input) {
        // 只允许本入口对应的动作。
        return ResponseDTO.ok(service.save(input, "update"));
    }

    /**
     * 复检不合格成品，在业务事务中核验来源、单据范围及版本。
     * @param input 检验草稿
     * @return 当前检验单主键
     */
    @PostMapping("/rechecks")
    @SaCheckPermission(value = {"quality:finished:query", "quality:finished:recheck"}, type = "admin")
    @Operation(summary = "复检不合格成品")
    @RepeatSubmit
    public ResponseDTO<String> createRecheck(@Valid @RequestBody FinishedInspectionDTO input) {
        // 只允许本入口对应的动作。
        return ResponseDTO.ok(service.save(input, "recheck"));
    }

    /**
     * 审核成品检验单，在业务事务中核验来源、单据范围及版本。
     * @param input 检验单及版本
     * @return 当前检验单主键
     */
    @PutMapping("/approvals")
    @SaCheckPermission(value = {"quality:finished:query", "quality:finished:approve"}, type = "admin")
    @Operation(summary = "审核成品检验单")
    @RepeatSubmit
    public ResponseDTO<String> updateApproveRecord(@Valid @RequestBody FinishedInspectionDTO.Transition input) {
        // 只允许本入口对应的动作。
        return ResponseDTO.ok(service.transition(input, "approve"));
    }

    /**
     * 反审成品检验单，在业务事务中核验来源、单据范围及版本。
     * @param input 检验单及版本
     * @return 当前检验单主键
     */
    @PutMapping("/revocations")
    @SaCheckPermission(value = {"quality:finished:query", "quality:finished:unapprove"}, type = "admin")
    @Operation(summary = "反审成品检验单")
    @RepeatSubmit
    public ResponseDTO<String> updateRevokeRecord(@Valid @RequestBody FinishedInspectionDTO.Transition input) {
        // 只允许本入口对应的动作。
        return ResponseDTO.ok(service.transition(input, "unapprove"));
    }

    /**
     * 作废成品检验单，在业务事务中核验来源、单据范围及版本。
     * @param input 检验单及版本
     * @return 当前检验单主键
     */
    @PutMapping("/voids")
    @SaCheckPermission(value = {"quality:finished:query", "quality:finished:void"}, type = "admin")
    @Operation(summary = "作废成品检验单")
    @RepeatSubmit
    public ResponseDTO<String> updateVoidRecord(@Valid @RequestBody FinishedInspectionDTO.Transition input) {
        // 只允许本入口对应的动作。
        return ResponseDTO.ok(service.transition(input, "void"));
    }

    /**
     * 按完整筛选条件取授权列和行，空集返回业务提示，开流前由公共组件复核会话。
     *
     * @param query 与列表一致的筛选条件，导出不按当前页截断
     * @param response 下载流或业务提示
     * @throws IOException 下载响应写入失败
     */
    @GetMapping("/exports")
    @SaCheckPermission(value = {"quality:finished:query", "quality:finished:export"}, type = "admin")
    @Operation(summary = "导出成品检验单、检验明细")
    public void exportExcel(@ModelAttribute @Validated(PageParam.Filter.class) FinishedInspectionQueryDTO query,
                            HttpServletResponse response) throws IOException {
        // 检验单服务在查询时复核关联范围，在构建工作表时再次筛选字段。
        var sheet = service.workbook(query);
        // 空集保留结构化响应，前端可以展示原因。
        if (sheet.rows().isEmpty()) {
            // 不将空工作簿作为成功响应。
            responses.write(response, ResponseDTO.userErrorParam("当前筛选条件下没有可导出的成品检验单"));
            return;
        }
        // 单头、检验明细字段均来自按权限裁剪的动态列，无未过滤的固定模型。
        ExcelUtil.exportExcelWithDynamicColumns(response, Boolean.TRUE.equals(query.getGroupByMps()) ? "制单初检汇总.xlsx" : "成品检验单.xlsx", null, sheet.rows(), sheet.columns());
    }

    /**
     * 按当前用户的检验单及来源权限读取检验项目行，输出稳定行键、版本和授权动态列。
     *
     * @param id 已保存检验单主键
     * @param section 已登记的检验项目明细组 lines
     * @param response 明细工作簿下载响应
     * @throws IOException 写入工作簿失败
     */
    @GetMapping("/{id}/row-fields/export")
    @SaCheckPermission(value = {"quality:finished:query", "quality:finished:export"}, type = "admin")
    @Operation(summary = "导出成品检验单检验项目动态列")
    public void exportRowFields(@PathVariable Long id, @RequestParam String section, HttpServletResponse response)
            throws IOException {
        // 业务服务复核检验单、生产单、款号和检验项目组权限，不使用前端提交的行号。
        var document = service.rowWorkbook(id, false);
        // 动态字段类型、可见性及版本按公司已发布布局生成。
        workbook.exportRows(PageModule.finishedInspection, section, document, document.getVersion(), response);
    }

    /**
     * 仅为有修改权的草稿预览检验项目补丁，保存时由原检验单流程再次核验版本、字段权限与行归属。
     *
     * @param id 对应工作簿的检验单主键
     * @param section 已登记的检验项目明细组 lines
     * @param file 原单导出的 xlsx 文件
     * @return 以稳定明细主键定位的可编辑列补丁，任一异常整批拒绝，不提交检验单
     */
    @PostMapping(value = "/{id}/row-fields/import", consumes = "multipart/form-data")
    @SaCheckPermission(value = {"quality:finished:query", "quality:finished:import", "quality:finished:update"}, type = "admin")
    @Operation(summary = "预览成品检验单检验项目动态列，随原单保存生效")
    @RepeatSubmit
    public ResponseDTO<Map<String, Map<String, List<String>>>> previewRowFields(
            @PathVariable Long id, @RequestParam String section, @RequestParam("file") MultipartFile file) {
        // 不允许以只读关联范围或已审核状态接收文件补丁。
        var document = service.rowWorkbook(id, true);
        // 原行、布局和记录版本、工作表列以及人员字典选项均由通用工作簿校验。
        return ResponseDTO.ok(workbook.previewRows(PageModule.finishedInspection, section, document, document.getVersion(), file));
    }
}
