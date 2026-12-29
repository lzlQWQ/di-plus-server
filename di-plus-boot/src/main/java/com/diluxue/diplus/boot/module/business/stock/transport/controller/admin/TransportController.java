package com.diluxue.diplus.boot.module.business.stock.transport.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.stock.transport.domain.dto.TransportUpdateDTO;
import com.diluxue.diplus.boot.module.business.stock.transport.domain.vo.TransportVO;
import com.diluxue.diplus.boot.module.business.stock.transport.service.TransportService;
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
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 预约与装运。操作权限与字段、来源和仓库授权同时生效。
 * @author DiPlus
 * @since 2026/12/29
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/stock/transport")
@Tag(name = "预约与装运")
@OperateLog(recordResponseData = false)
public class TransportController {
    private final TransportService service;
    private final PageWorkbook workbook;

    /** 授权主单 -> 读取最近变更时间及动作。 */
    @GetMapping("/{id}/history")
    @SaCheckPermission(value = {"stock:transport:query", "support:dataChangeLog:query"}, type = "admin")
    @Operation(summary = "查询预约与装运变更记录")
    public ResponseDTO<List<StockVO.History>> queryHistory(@PathVariable Long id) {
        return ResponseDTO.ok(service.history(id));
    }

    /** 读取原单行 -> 导出当前可见动态列。 */
    @GetMapping("/{id}/row-fields/export")
    @SaCheckPermission(value = {"stock:transport:query", "stock:transport:export"}, type = "admin")
    @Operation(summary = "导出装运货品动态列")
    public void exportRowFields(@PathVariable Long id, @RequestParam String section, HttpServletResponse response) throws IOException {
        var doc = service.workbook(id, false);
        workbook.exportRows(PageModule.stockTransport, section, doc, doc.getVersion(), response);
    }

    /** 核对原单版本及来源 -> 校验授权工作簿 -> 返回待保存的行补丁。 */
    @PostMapping(value = "/{id}/row-fields/import", consumes = "multipart/form-data")
    @RepeatSubmit
    @SaCheckPermission(value = {"stock:transport:query", "stock:transport:import", "stock:transport:update"}, type = "admin")
    @Operation(summary = "预览导入装运货品动态列")
    public ResponseDTO<Map<String,Map<String,List<String>>>> previewRowFields(
            @PathVariable Long id, @RequestParam String section, @RequestParam("file") MultipartFile file) {
        var doc = service.workbook(id, true);
        return ResponseDTO.ok(workbook.previewRows(PageModule.stockTransport, section, doc, doc.getVersion(), file));
    }

    /** 核对权限 -> 分页查询预约与装运 -> 返回授权结果。 */
    @GetMapping("/page")
    @SaCheckPermission(value = {"stock:transport:query"}, type = "admin")
    @Operation(summary = "分页查询预约与装运")
    public ResponseDTO<TransportVO.Listing> queryPage(@Valid TransportUpdateDTO.Query input) {
        // 交由业务层验证记录及来源。
        return ResponseDTO.ok(service.page(input));
    }

    /** 核对权限 -> 查询装运单详情 -> 返回授权结果。 */
    @GetMapping("/{id}")
    @SaCheckPermission(value = {"stock:transport:query"}, type = "admin")
    @Operation(summary = "查询装运单详情")
    public ResponseDTO<TransportVO.Record> queryDetail(@PathVariable Long id) {
        // 交由业务层验证记录及来源。
        return ResponseDTO.ok(service.detail(id, false));
    }

    /** 核对权限 -> 查询可选货品来源 -> 返回授权结果。 */
    @GetMapping("/sources")
    @SaCheckPermission(value = {"stock:transport:query"}, type = "admin")
    @Operation(summary = "查询可选货品来源")
    public ResponseDTO<List<TransportVO.Source>> querySources(@Valid @ModelAttribute TransportUpdateDTO.Lookup input) {
        // 交由业务层验证记录及来源。
        return ResponseDTO.ok(service.sources(input));
    }

    /** 核对权限 -> 读取已审预约票 -> 返回授权结果。 */
    @GetMapping("/{id}/ticket")
    @SaCheckPermission(value = {"stock:transport:query", "stock:transport:ticket"}, type = "admin")
    @Operation(summary = "读取已审预约票")
    public ResponseDTO<TransportVO.Record> queryTicket(@PathVariable Long id) {
        // 交由业务层验证记录及来源。
        return ResponseDTO.ok(service.detail(id, true));
    }

    /** 核对权限 -> 新建预约与装运单 -> 返回授权结果。 */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"stock:transport:query", "stock:transport:add"}, type = "admin")
    @Operation(summary = "新建预约与装运单")
    public ResponseDTO<String> create(@Valid @RequestBody TransportUpdateDTO input) {
        // 交由业务层验证记录及来源。
        return ResponseDTO.ok(service.save(input, true));
    }

    /** 核对权限 -> 修改预约与装运单 -> 返回授权结果。 */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"stock:transport:query", "stock:transport:update"}, type = "admin")
    @Operation(summary = "修改预约与装运单")
    public ResponseDTO<String> update(@Valid @RequestBody TransportUpdateDTO input) {
        // 交由业务层验证记录及来源。
        return ResponseDTO.ok(service.save(input, false));
    }

    /** 核对权限 -> 提交预约与装运单 -> 返回授权结果。 */
    @PutMapping("/submit")
    @RepeatSubmit
    @SaCheckPermission(value = {"stock:transport:query", "stock:transport:submit"}, type = "admin")
    @Operation(summary = "提交预约与装运单")
    public ResponseDTO<String> executeSubmit(@Valid @RequestBody TransportUpdateDTO.Action input) {
        // 交由业务层验证记录及来源。
        return ResponseDTO.ok(service.transition(input, "submit"));
    }

    /** 核对权限 -> 撤回预约与装运单 -> 返回授权结果。 */
    @PutMapping("/withdraw")
    @RepeatSubmit
    @SaCheckPermission(value = {"stock:transport:query", "stock:transport:withdraw"}, type = "admin")
    @Operation(summary = "撤回预约与装运单")
    public ResponseDTO<String> executeWithdraw(@Valid @RequestBody TransportUpdateDTO.Action input) {
        // 交由业务层验证记录及来源。
        return ResponseDTO.ok(service.transition(input, "withdraw"));
    }

    /** 核对权限 -> 审核预约与装运单 -> 返回授权结果。 */
    @PutMapping("/approve")
    @RepeatSubmit
    @SaCheckPermission(value = {"stock:transport:query", "stock:transport:approve"}, type = "admin")
    @Operation(summary = "审核预约与装运单")
    public ResponseDTO<String> executeApprove(@Valid @RequestBody TransportUpdateDTO.Action input) {
        // 交由业务层验证记录及来源。
        return ResponseDTO.ok(service.transition(input, "approve"));
    }

    /** 核对权限 -> 撤审预约与装运单 -> 返回授权结果。 */
    @PutMapping("/unapprove")
    @RepeatSubmit
    @SaCheckPermission(value = {"stock:transport:query", "stock:transport:unapprove"}, type = "admin")
    @Operation(summary = "撤审预约与装运单")
    public ResponseDTO<String> executeUnapprove(@Valid @RequestBody TransportUpdateDTO.Action input) {
        // 交由业务层验证记录及来源。
        return ResponseDTO.ok(service.transition(input, "unapprove"));
    }

    /** 核对权限 -> 派工预约与装运单 -> 返回授权结果。 */
    @PutMapping("/dispatch")
    @RepeatSubmit
    @SaCheckPermission(value = {"stock:transport:query", "stock:transport:dispatch"}, type = "admin")
    @Operation(summary = "派工预约与装运单")
    public ResponseDTO<String> executeDispatch(@Valid @RequestBody TransportUpdateDTO.Action input) {
        // 交由业务层验证记录及来源。
        return ResponseDTO.ok(service.transition(input, "dispatch"));
    }

    /** 核对权限 -> 撤销派工预约与装运单 -> 返回授权结果。 */
    @PutMapping("/recall")
    @RepeatSubmit
    @SaCheckPermission(value = {"stock:transport:query", "stock:transport:recall"}, type = "admin")
    @Operation(summary = "撤销派工预约与装运单")
    public ResponseDTO<String> executeRecall(@Valid @RequestBody TransportUpdateDTO.Action input) {
        // 交由业务层验证记录及来源。
        return ResponseDTO.ok(service.transition(input, "recall"));
    }

    /** 核对权限 -> 完结预约与装运单 -> 返回授权结果。 */
    @PutMapping("/finish")
    @RepeatSubmit
    @SaCheckPermission(value = {"stock:transport:query", "stock:transport:finish"}, type = "admin")
    @Operation(summary = "完结预约与装运单")
    public ResponseDTO<String> executeFinish(@Valid @RequestBody TransportUpdateDTO.Action input) {
        // 交由业务层验证记录及来源。
        return ResponseDTO.ok(service.transition(input, "finish"));
    }

    /** 核对权限 -> 撤销完结预约与装运单 -> 返回授权结果。 */
    @PutMapping("/reopen")
    @RepeatSubmit
    @SaCheckPermission(value = {"stock:transport:query", "stock:transport:reopen"}, type = "admin")
    @Operation(summary = "撤销完结预约与装运单")
    public ResponseDTO<String> executeReopen(@Valid @RequestBody TransportUpdateDTO.Action input) {
        // 交由业务层验证记录及来源。
        return ResponseDTO.ok(service.transition(input, "reopen"));
    }

    /** 核对权限 -> 从预约与装运单转成品入库 -> 返回授权结果。 */
    @PutMapping("/convert")
    @RepeatSubmit
    @SaCheckPermission(value = {"stock:transport:query", "stock:transport:convert"}, type = "admin")
    @Operation(summary = "从预约与装运单转成品入库")
    public ResponseDTO<String> executeConvert(@Valid @RequestBody TransportUpdateDTO.Action input) {
        // 交由业务层验证记录及来源。
        return ResponseDTO.ok(service.transition(input, "convert"));
    }

    /** 核对权限 -> 撤销转入库预约与装运单 -> 返回授权结果。 */
    @PutMapping("/cancelConversion")
    @RepeatSubmit
    @SaCheckPermission(value = {"stock:transport:query", "stock:transport:cancelConversion"}, type = "admin")
    @Operation(summary = "撤销转入库预约与装运单")
    public ResponseDTO<String> executeCancelconversion(@Valid @RequestBody TransportUpdateDTO.Action input) {
        // 交由业务层验证记录及来源。
        return ResponseDTO.ok(service.transition(input, "cancelConversion"));
    }

    /** 核对权限 -> 作废预约与装运单 -> 返回授权结果。 */
    @PutMapping("/void")
    @RepeatSubmit
    @SaCheckPermission(value = {"stock:transport:query", "stock:transport:void"}, type = "admin")
    @Operation(summary = "作废预约与装运单")
    public ResponseDTO<String> executeVoid(@Valid @RequestBody TransportUpdateDTO.Action input) {
        // 交由业务层验证记录及来源。
        return ResponseDTO.ok(service.transition(input, "void"));
    }
}
