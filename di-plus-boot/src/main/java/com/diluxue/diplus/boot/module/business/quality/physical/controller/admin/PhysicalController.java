package com.diluxue.diplus.boot.module.business.quality.physical.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.quality.physical.domain.dto.PhysicalAddDTO;
import com.diluxue.diplus.boot.module.business.quality.physical.domain.dto.PhysicalAddDTO.Action;
import com.diluxue.diplus.boot.module.business.quality.physical.domain.dto.PhysicalAddDTO.Edit;
import com.diluxue.diplus.boot.module.business.quality.physical.domain.dto.PhysicalQueryDTO;
import com.diluxue.diplus.boot.module.business.quality.physical.domain.vo.PhysicalExcelVO;
import com.diluxue.diplus.boot.module.business.quality.physical.domain.vo.PhysicalVO;
import com.diluxue.diplus.boot.module.business.quality.physical.service.PhysicalService;
import com.diluxue.diplus.boot.module.business.quality.physical.service.PhysicalService.OperationType;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import java.util.Map;
import org.springframework.web.multipart.MultipartFile;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/** 面辅料和成品独立理化单。待转及报告共用来源和版本，每项操作独立授权。 */
@RestController
@RequestMapping("/admin/quality/physical")
@RequiredArgsConstructor
@SaCheckLogin(type = "admin")
@Tag(name = "理化待转与物测单")
@OperateLog(recordResponseData = false)
public class PhysicalController {
    private final PhysicalService service;
    private final PageWorkbook workbook;

    /** 复核原单及检测组可见性 -> 以稳定行键生成明细动态模板。 */
    @GetMapping("/{id}/row-fields/export")
    @SaCheckPermission(value = {"quality:physical:query", "quality:physical:export"}, type = "admin")
    @Operation(summary = "导出理化项目动态列")
    public void exportRowFields(@PathVariable Long id, @RequestParam String section, HttpServletResponse response)
            throws IOException {
        // 只接受已授权报告和固定检测分组。
        var doc = service.rowWorkbook(id, section, false);
        workbook.exportRows(PageModule.qualityPhysical, section, doc, doc.getVersion(), response);
    }

    /** 核验草稿与权限 -> 预览原行动态补丁，随整单保存生效。 */
    @PostMapping(value = "/{id}/row-fields/import", consumes = "multipart/form-data")
    @SaCheckPermission(value = {"quality:physical:query", "quality:physical:import", "quality:physical:update"}, type = "admin")
    @Operation(summary = "预览理化项目动态列导入")
    @RepeatSubmit
    public ResponseDTO<Map<String, Map<String, List<String>>>> previewRowFields(
            @PathVariable Long id, @RequestParam String section, @RequestParam("file") MultipartFile file) {
        // 复用模板版本、人员、字典及可写字段校验，不直接落库。
        var doc = service.rowWorkbook(id, section, true);
        return ResponseDTO.ok(workbook.previewRows(PageModule.qualityPhysical, section, doc, doc.getVersion(), file));
    }

    /** 提交筛选 -> 按单据和来源双重授权分页。 */
    @GetMapping("/page")
    @SaCheckPermission(value = "quality:physical:query", type = "admin")
    @Operation(summary = "查询理化待转及物测单")
    public ResponseDTO<PageResult<PhysicalVO>> queryPage(@Valid @ModelAttribute PhysicalQueryDTO query) {
        // 含主表动态字段。
        return ResponseDTO.ok(service.page(query));
    }

    /** 选择业务类型 -> 按来源号查询已审核的候选。 */
    @GetMapping("/sources")
    @SaCheckPermission(value = {"quality:physical:query", "quality:physical:add"}, type = "admin")
    @Operation(summary = "查询可送检来源")
    public ResponseDTO<List<PhysicalVO.Candidate>> querySources(@Validated(PageParam.Filter.class) @ModelAttribute PhysicalQueryDTO query) {
        // 候选与送检共用复核入口。
        return ResponseDTO.ok(service.sources(query));
    }

    /** 按原单主键 -> 返回有权项目、图片和动态列。 */
    @GetMapping("/{id}")
    @SaCheckPermission(value = "quality:physical:query", type = "admin")
    @Operation(summary = "查看物测单明细")
    public ResponseDTO<PhysicalVO> queryDetail(@PathVariable Long id) {
        // 与打印保持一致的投影。
        return ResponseDTO.ok(service.detail(id));
    }

    /** 复核原单 -> 输出仅含动作和时间的变更摘要。 */
    @GetMapping("/{id}/history")
    @SaCheckPermission(value = {"quality:physical:query", "quality:physical:history"}, type = "admin")
    @Operation(summary = "查看理化单变更记录")
    public ResponseDTO<List<PhysicalVO.History>> queryHistory(@PathVariable Long id) {
        // 无权查询全局日志也只返回本单摘要。
        return ResponseDTO.ok(service.history(id));
    }

    /** 复核打印权 -> 返回授权后的打印内容。 */
    @GetMapping("/{id}/print")
    @SaCheckPermission(value = {"quality:physical:query", "quality:physical:print"}, type = "admin")
    @Operation(summary = "打印理化报告")
    public ResponseDTO<PhysicalVO> queryPrint(@PathVariable Long id) {
        // 只输出单据当前可见内容。
        return ResponseDTO.ok(service.detail(id));
    }

    /**
     * 多色合并打印。复核查询及打印权 -> 按同一生产订单核对所有报告 -> 整批返回可见数据。
     * @param input 选中的报告主键和对应版本
     * @return 按所选顺序排列的独立报告，跨单、撤权或版本变化时整批拒绝
     */
    @GetMapping("/order-color-prints")
    @SaCheckPermission(value = {"quality:physical:query", "quality:physical:print"}, type = "admin")
    @Operation(summary = "合并打印同一生产订单的多色理化报告")
    public ResponseDTO<List<PhysicalVO>> queryOrderColorPrints(@Valid @ModelAttribute PhysicalQueryDTO.OrderColorPrint input) {
        // 由服务端从真实色行核对归属，不接收客户端声明的订单编号。
        return ResponseDTO.ok(service.orderColorPrints(input));
    }

    /** 取完整筛选 -> 生成授权工作簿。 */
    @GetMapping("/export")
    @SaCheckPermission(value = {"quality:physical:query", "quality:physical:export"}, type = "admin")
    @Operation(summary = "导出物测结果")
    public void exportExcel(@Validated(PageParam.Filter.class) @ModelAttribute PhysicalQueryDTO query,
                            HttpServletResponse response) throws IOException {
        // 服务已拒绝空结果。
        var data = service.exportRows(query);
        // 统一按当前字段目录生成可读列。
        ExcelUtil.exportExcelWithDynamicColumns(response, "理化物测.xlsx", PhysicalExcelVO.class, data.rows(), data.columns());
    }

    /** 选定来源 -> 创建待转任务。 */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"quality:physical:query", "quality:physical:add"}, type = "admin")
    @Operation(summary = "新增理化送检")
    public ResponseDTO<String> create(@Valid @RequestBody PhysicalAddDTO input) {
        // 只能通过已核对的来源建单。
        return ResponseDTO.ok(service.create(input));
    }

    /** 复核行身份 -> 编辑草稿。 */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"quality:physical:query", "quality:physical:update"}, type = "admin")
    @Operation(summary = "编辑物测报告")
    public ResponseDTO<String> update(@Valid @RequestBody Edit input) {
        // 明细和主表同版保存。
        return ResponseDTO.ok(service.update(input));
    }

    /** 接收版本 -> 复核来源并转物测 -> 返回单据键。 */
    @PutMapping("/generate")
    @RepeatSubmit
    @SaCheckPermission(value = {"quality:physical:query", "quality:physical:generate"}, type = "admin")
    @Operation(summary = "理化单转物测")
    public ResponseDTO<String> updateGenerate(@Valid @RequestBody Action input) {
        // 动作由路径固定，禁止客户端替换。
        return ResponseDTO.ok(service.transition(input, OperationType.GENERATE));
    }

    /** 接收版本 -> 复核来源并关闭待转 -> 返回单据键。 */
    @PutMapping("/close")
    @RepeatSubmit
    @SaCheckPermission(value = {"quality:physical:query", "quality:physical:close"}, type = "admin")
    @Operation(summary = "理化单关闭待转")
    public ResponseDTO<String> updateClose(@Valid @RequestBody Action input) {
        // 动作由路径固定，禁止客户端替换。
        return ResponseDTO.ok(service.transition(input, OperationType.CLOSE));
    }

    /** 接收版本 -> 复核来源并反关闭 -> 返回单据键。 */
    @PutMapping("/reopen")
    @RepeatSubmit
    @SaCheckPermission(value = {"quality:physical:query", "quality:physical:reopen"}, type = "admin")
    @Operation(summary = "理化单反关闭")
    public ResponseDTO<String> updateReopen(@Valid @RequestBody Action input) {
        // 动作由路径固定，禁止客户端替换。
        return ResponseDTO.ok(service.transition(input, OperationType.REOPEN));
    }

    /** 接收版本 -> 复核来源并退回待转 -> 返回单据键。 */
    @PutMapping("/reject")
    @RepeatSubmit
    @SaCheckPermission(value = {"quality:physical:query", "quality:physical:reject"}, type = "admin")
    @Operation(summary = "理化单退回待转")
    public ResponseDTO<String> updateReject(@Valid @RequestBody Action input) {
        // 动作由路径固定，禁止客户端替换。
        return ResponseDTO.ok(service.transition(input, OperationType.REJECT));
    }

    /** 接收版本 -> 复核来源并撤销退回 -> 返回单据键。 */
    @PutMapping("/restore")
    @RepeatSubmit
    @SaCheckPermission(value = {"quality:physical:query", "quality:physical:restore"}, type = "admin")
    @Operation(summary = "理化单撤销退回")
    public ResponseDTO<String> updateRestore(@Valid @RequestBody Action input) {
        // 动作由路径固定，禁止客户端替换。
        return ResponseDTO.ok(service.transition(input, OperationType.RESTORE));
    }

    /** 接收版本 -> 复核来源并提交 -> 返回单据键。 */
    @PutMapping("/submit")
    @RepeatSubmit
    @SaCheckPermission(value = {"quality:physical:query", "quality:physical:submit"}, type = "admin")
    @Operation(summary = "理化单提交")
    public ResponseDTO<String> updateSubmit(@Valid @RequestBody Action input) {
        // 动作由路径固定，禁止客户端替换。
        return ResponseDTO.ok(service.transition(input, OperationType.SUBMIT));
    }

    /** 接收版本 -> 复核来源并撤交 -> 返回单据键。 */
    @PutMapping("/withdraw")
    @RepeatSubmit
    @SaCheckPermission(value = {"quality:physical:query", "quality:physical:withdraw"}, type = "admin")
    @Operation(summary = "理化单撤交")
    public ResponseDTO<String> updateWithdraw(@Valid @RequestBody Action input) {
        // 动作由路径固定，禁止客户端替换。
        return ResponseDTO.ok(service.transition(input, OperationType.WITHDRAW));
    }

    /** 接收版本 -> 复核来源并审核 -> 返回单据键。 */
    @PutMapping("/approve")
    @RepeatSubmit
    @SaCheckPermission(value = {"quality:physical:query", "quality:physical:approve"}, type = "admin")
    @Operation(summary = "理化单审核")
    public ResponseDTO<String> updateApprove(@Valid @RequestBody Action input) {
        // 动作由路径固定，禁止客户端替换。
        return ResponseDTO.ok(service.transition(input, OperationType.APPROVE));
    }

    /** 接收版本 -> 复核来源并反审 -> 返回单据键。 */
    @PutMapping("/unapprove")
    @RepeatSubmit
    @SaCheckPermission(value = {"quality:physical:query", "quality:physical:unapprove"}, type = "admin")
    @Operation(summary = "理化单反审")
    public ResponseDTO<String> updateUnapprove(@Valid @RequestBody Action input) {
        // 动作由路径固定，禁止客户端替换。
        return ResponseDTO.ok(service.transition(input, OperationType.UNAPPROVE));
    }

    /** 接收版本 -> 复核来源并预缩盘点 -> 返回单据键。 */
    @PutMapping("/count")
    @RepeatSubmit
    @SaCheckPermission(value = {"quality:physical:query", "quality:physical:count"}, type = "admin")
    @Operation(summary = "理化单预缩盘点")
    public ResponseDTO<String> updateCount(@Valid @RequestBody Action input) {
        // 动作由路径固定，禁止客户端替换。
        return ResponseDTO.ok(service.transition(input, OperationType.COUNT));
    }

    /** 接收版本 -> 复核来源并解除盘点 -> 返回单据键。 */
    @PutMapping("/cancelCount")
    @RepeatSubmit
    @SaCheckPermission(value = {"quality:physical:query", "quality:physical:cancelCount"}, type = "admin")
    @Operation(summary = "理化单解除盘点")
    public ResponseDTO<String> updateCancelCount(@Valid @RequestBody Action input) {
        // 动作由路径固定，禁止客户端替换。
        return ResponseDTO.ok(service.transition(input, OperationType.CANCELCOUNT));
    }

    /** 接收版本 -> 复核来源并作废 -> 返回单据键。 */
    @PutMapping("/void")
    @RepeatSubmit
    @SaCheckPermission(value = {"quality:physical:query", "quality:physical:void"}, type = "admin")
    @Operation(summary = "理化单作废")
    public ResponseDTO<String> updateVoid(@Valid @RequestBody Action input) {
        // 动作由路径固定，禁止客户端替换。
        return ResponseDTO.ok(service.transition(input, OperationType.VOID));
    }
}
