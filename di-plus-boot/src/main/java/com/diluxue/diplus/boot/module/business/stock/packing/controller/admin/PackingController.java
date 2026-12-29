package com.diluxue.diplus.boot.module.business.stock.packing.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.stock.packing.domain.dto.PackingAddDTO;
import com.diluxue.diplus.boot.module.business.stock.packing.domain.dto.PackingQueryDTO;
import com.diluxue.diplus.boot.module.business.stock.packing.domain.dto.PackingUpdateDTO;
import com.diluxue.diplus.boot.module.business.stock.packing.domain.vo.PackingVO;
import com.diluxue.diplus.boot.module.business.stock.packing.service.PackingService;
import io.swagger.v3.oas.annotations.Operation;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockVO;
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
 * 成品装箱与稽查。操作在网页和开放接口使用相同路径及授权。
 * @author DiPlus
 * @since 2026/12/29
 */
@RestController
@RequestMapping("/admin/stock/packing")
@RequiredArgsConstructor
@Tag(name = "成品装箱与稽查")
@OperateLog(recordResponseData = false)
public class PackingController {
    private final PackingService service;
    private final PageWorkbook workbook;

    /** 复核来源和箱贴权限 -> 以当前计划版本及稳定箱贴键导出已授权明细列。 */
    @GetMapping("/{id}/row-fields/export")
    @SaCheckPermission(value = {"stock:packing:query", "stock:packing:export"}, type = "admin")
    @Operation(summary = "导出箱贴明细动态列")
    public void exportRowFields(@PathVariable Long id, @RequestParam String section,
                                HttpServletResponse response) throws IOException {
        // 复用公司工作簿，避免直接输出单件码和来源信息。
        var plan = service.workbook(id, false);
        workbook.exportRows(PageModule.stockPacking, section, plan, plan.version, response);
    }

    /** 复核计划状态及允许写入的箱贴 -> 预览草稿补丁，保存时再次验权。 */
    @PostMapping(value = "/{id}/row-fields/import", consumes = "multipart/form-data")
    @SaCheckPermission(value = {"stock:packing:query", "stock:packing:update", "stock:packing:import"}, type = "admin")
    @Operation(summary = "预览箱贴明细动态列导入")
    @RepeatSubmit
    public ResponseDTO<Map<String, Map<String, List<String>>>> previewRowFields(
            @PathVariable Long id, @RequestParam String section, @RequestParam("file") MultipartFile file) {
        // 统一按授权列、原件版本及服务端行键检查，不执行入库。
        var plan = service.workbook(id, true);
        return ResponseDTO.ok(workbook.previewRows(PageModule.stockPacking, section, plan, plan.version, file));
    }

    /** 分页查询装箱计划。校验查询条件 -> 由装箱服务复核来源并返回授权结果。 */
    @GetMapping("/page")
    @SaCheckPermission(value = {"stock:packing:query"}, type = "admin")
    @Operation(summary = "分页查询装箱计划")
    public ResponseDTO<PageResult<PackingVO>> queryPage(@Valid @ModelAttribute PackingQueryDTO query) {
        // 分页查询装箱计划与上游校验共用服务边界，异常由统一处理器返回。
        return ResponseDTO.ok(service.queryPage(query));
    }

    /** 查看装箱与单件码。校验查询条件 -> 由装箱服务复核来源并返回授权结果。 */
    @GetMapping("/{id}")
    @SaCheckPermission(value = {"stock:packing:query"}, type = "admin")
    @Operation(summary = "查看装箱与单件码")
    public ResponseDTO<PackingVO> queryDetail(@PathVariable Long id) {
        // 查看装箱与单件码与上游校验共用服务边界，异常由统一处理器返回。
        return ResponseDTO.ok(service.detail(id));
    }

    /** 装箱稽查记录。校验查询条件 -> 由装箱服务复核来源并返回授权结果。 */
    @GetMapping("/{id}/history")
    @SaCheckPermission(value = {"stock:packing:query", "support:dataChangeLog:query"}, type = "admin")
    @Operation(summary = "装箱稽查记录")
    public ResponseDTO<List<StockVO.History>> queryHistory(@PathVariable Long id) {
        // 装箱稽查记录与上游校验共用服务边界，异常由统一处理器返回。
        return ResponseDTO.ok(service.history(id));
    }

    /** 打印箱单及条码。校验查询条件 -> 由装箱服务复核来源并返回授权结果。 */
    @GetMapping("/{id}/labels")
    @SaCheckPermission(value = {"stock:packing:query", "stock:packing:print"}, type = "admin")
    @Operation(summary = "打印箱单及条码")
    public ResponseDTO<PackingVO> queryLabels(@PathVariable Long id) {
        // 打印箱单及条码与上游校验共用服务边界，异常由统一处理器返回。
        return ResponseDTO.ok(service.labels(id));
    }

    /** 生成装箱计划及单件码。校验版本与操作输入 -> 由装箱服务复核来源并返回授权结果。 */
    @PostMapping
    @SaCheckPermission(value = {"stock:packing:query", "stock:packing:add"}, type = "admin")
    @Operation(summary = "生成装箱计划及单件码")
    @RepeatSubmit
    public ResponseDTO<String> create(@Valid @RequestBody PackingAddDTO input) {
        // 生成装箱计划及单件码与上游校验共用服务边界，异常由统一处理器返回。
        return ResponseDTO.ok(service.create(input));
    }

    /** 修改唛头及扩展。校验版本与操作输入 -> 由装箱服务复核来源并返回授权结果。 */
    @PutMapping
    @SaCheckPermission(value = {"stock:packing:query", "stock:packing:update"}, type = "admin")
    @Operation(summary = "修改唛头及扩展")
    @RepeatSubmit
    public ResponseDTO<String> update(@Valid @RequestBody PackingUpdateDTO input) {
        // 修改唛头及扩展与上游校验共用服务边界，异常由统一处理器返回。
        return ResponseDTO.ok(service.update(input));
    }

    /** 扫描全部内箱后联合过账，逐单核验来源和库存操作。 */
    @PutMapping("/actions/combine")
    @SaCheckPermission(value = {"stock:packing:query", "stock:packing:combine", "stock:packing:post"}, type = "admin")
    @Operation(summary = "跨计划合箱过账")
    @RepeatSubmit
    public ResponseDTO<String> executeCombine(@Valid @RequestBody PackingUpdateDTO.Bundle input) {
        return ResponseDTO.ok(service.bundle(PackingService.Operation.combine, input));
    }

    /** 按外箱码与完整计划集合联合冲销。 */
    @PutMapping("/actions/uncombine")
    @SaCheckPermission(value = {"stock:packing:query", "stock:packing:uncombine", "stock:packing:reverse"}, type = "admin")
    @Operation(summary = "解除合箱并冲销")
    @RepeatSubmit
    public ResponseDTO<String> executeUncombine(@Valid @RequestBody PackingUpdateDTO.Bundle input) {
        return ResponseDTO.ok(service.bundle(PackingService.Operation.uncombine, input));
    }

    /** 挂起装箱。校验版本与操作输入 -> 由装箱服务复核来源并返回授权结果。 */
    @PutMapping("/actions/suspend")
    @SaCheckPermission(value = {"stock:packing:query", "stock:packing:suspend"}, type = "admin")
    @Operation(summary = "挂起装箱")
    @RepeatSubmit
    public ResponseDTO<String> executeSuspend(@Valid @RequestBody PackingUpdateDTO.Action input) {
        // 挂起装箱与上游校验共用服务边界，异常由统一处理器返回。
        return ResponseDTO.ok(service.action(PackingService.Operation.suspend, input));
    }

    /** 恢复装箱。校验版本与操作输入 -> 由装箱服务复核来源并返回授权结果。 */
    @PutMapping("/actions/resume")
    @SaCheckPermission(value = {"stock:packing:query", "stock:packing:resume"}, type = "admin")
    @Operation(summary = "恢复装箱")
    @RepeatSubmit
    public ResponseDTO<String> executeResume(@Valid @RequestBody PackingUpdateDTO.Action input) {
        // 恢复装箱与上游校验共用服务边界，异常由统一处理器返回。
        return ResponseDTO.ok(service.action(PackingService.Operation.resume, input));
    }

    /** 停用单件码。校验版本与操作输入 -> 由装箱服务复核来源并返回授权结果。 */
    @PutMapping("/actions/stop")
    @SaCheckPermission(value = {"stock:packing:query", "stock:packing:stop"}, type = "admin")
    @Operation(summary = "停用单件码")
    @RepeatSubmit
    public ResponseDTO<String> executeStop(@Valid @RequestBody PackingUpdateDTO.Action input) {
        // 停用单件码与上游校验共用服务边界，异常由统一处理器返回。
        return ResponseDTO.ok(service.action(PackingService.Operation.stop, input));
    }

    /** 启用单件码。校验版本与操作输入 -> 由装箱服务复核来源并返回授权结果。 */
    @PutMapping("/actions/start")
    @SaCheckPermission(value = {"stock:packing:query", "stock:packing:start"}, type = "admin")
    @Operation(summary = "启用单件码")
    @RepeatSubmit
    public ResponseDTO<String> executeStart(@Valid @RequestBody PackingUpdateDTO.Action input) {
        // 启用单件码与上游校验共用服务边界，异常由统一处理器返回。
        return ResponseDTO.ok(service.action(PackingService.Operation.start, input));
    }

    /** 扫码装箱。校验版本与操作输入 -> 由装箱服务复核来源并返回授权结果。 */
    @PutMapping("/actions/scan")
    @SaCheckPermission(value = {"stock:packing:query", "stock:packing:scan"}, type = "admin")
    @Operation(summary = "扫码装箱")
    @RepeatSubmit
    public ResponseDTO<String> executeScan(@Valid @RequestBody PackingUpdateDTO.Action input) {
        // 扫码装箱与上游校验共用服务边界，异常由统一处理器返回。
        return ResponseDTO.ok(service.action(PackingService.Operation.scan, input));
    }

    /** 拆件。校验版本与操作输入 -> 由装箱服务复核来源并返回授权结果。 */
    @PutMapping("/actions/unpack")
    @SaCheckPermission(value = {"stock:packing:query", "stock:packing:unpack"}, type = "admin")
    @Operation(summary = "拆件")
    @RepeatSubmit
    public ResponseDTO<String> executeUnpack(@Valid @RequestBody PackingUpdateDTO.Action input) {
        // 拆件与上游校验共用服务边界，异常由统一处理器返回。
        return ResponseDTO.ok(service.action(PackingService.Operation.unpack, input));
    }

    /** 拆箱重组。校验版本与操作输入 -> 由装箱服务复核来源并返回授权结果。 */
    @PutMapping("/actions/regroup")
    @SaCheckPermission(value = {"stock:packing:query", "stock:packing:regroup"}, type = "admin")
    @Operation(summary = "拆箱重组")
    @RepeatSubmit
    public ResponseDTO<String> executeRegroup(@Valid @RequestBody PackingUpdateDTO.Action input) {
        // 拆箱重组与上游校验共用服务边界，异常由统一处理器返回。
        return ResponseDTO.ok(service.action(PackingService.Operation.regroup, input));
    }

    /** 称重封箱。校验版本与操作输入 -> 由装箱服务复核来源并返回授权结果。 */
    @PutMapping("/actions/seal")
    @SaCheckPermission(value = {"stock:packing:query", "stock:packing:seal"}, type = "admin")
    @Operation(summary = "称重封箱")
    @RepeatSubmit
    public ResponseDTO<String> executeSeal(@Valid @RequestBody PackingUpdateDTO.Action input) {
        // 称重封箱与上游校验共用服务边界，异常由统一处理器返回。
        return ResponseDTO.ok(service.action(PackingService.Operation.seal, input));
    }

    /** 开箱。校验版本与操作输入 -> 由装箱服务复核来源并返回授权结果。 */
    @PutMapping("/actions/open")
    @SaCheckPermission(value = {"stock:packing:query", "stock:packing:open"}, type = "admin")
    @Operation(summary = "开箱")
    @RepeatSubmit
    public ResponseDTO<String> executeOpen(@Valid @RequestBody PackingUpdateDTO.Action input) {
        // 开箱与上游校验共用服务边界，异常由统一处理器返回。
        return ResponseDTO.ok(service.action(PackingService.Operation.open, input));
    }

    /** 稽查复核。校验版本与操作输入 -> 由装箱服务复核来源并返回授权结果。 */
    @PutMapping("/actions/inspect")
    @SaCheckPermission(value = {"stock:packing:query", "stock:packing:inspect"}, type = "admin")
    @Operation(summary = "稽查复核")
    @RepeatSubmit
    public ResponseDTO<String> executeInspect(@Valid @RequestBody PackingUpdateDTO.Action input) {
        // 稽查复核与上游校验共用服务边界，异常由统一处理器返回。
        return ResponseDTO.ok(service.action(PackingService.Operation.inspect, input));
    }

    /** 扫码入库或发货过账。校验版本与操作输入 -> 由装箱服务复核来源并返回授权结果。 */
    @PutMapping("/actions/post")
    @SaCheckPermission(value = {"stock:packing:query", "stock:packing:post"}, type = "admin")
    @Operation(summary = "扫码入库或发货过账")
    @RepeatSubmit
    public ResponseDTO<String> executePost(@Valid @RequestBody PackingUpdateDTO.Action input) {
        // 扫码入库或发货过账与上游校验共用服务边界，异常由统一处理器返回。
        return ResponseDTO.ok(service.action(PackingService.Operation.post, input));
    }

    /** 冲销过账。校验版本与操作输入 -> 由装箱服务复核来源并返回授权结果。 */
    @PutMapping("/actions/reverse")
    @SaCheckPermission(value = {"stock:packing:query", "stock:packing:reverse"}, type = "admin")
    @Operation(summary = "冲销过账")
    @RepeatSubmit
    public ResponseDTO<String> executeReverse(@Valid @RequestBody PackingUpdateDTO.Action input) {
        // 冲销过账与上游校验共用服务边界，异常由统一处理器返回。
        return ResponseDTO.ok(service.action(PackingService.Operation.reverse, input));
    }

    /** 撤销计划。校验版本与操作输入 -> 由装箱服务复核来源并返回授权结果。 */
    @PutMapping("/actions/cancel")
    @SaCheckPermission(value = {"stock:packing:query", "stock:packing:cancel"}, type = "admin")
    @Operation(summary = "撤销计划")
    @RepeatSubmit
    public ResponseDTO<String> executeCancel(@Valid @RequestBody PackingUpdateDTO.Action input) {
        // 撤销计划与上游校验共用服务边界，异常由统一处理器返回。
        return ResponseDTO.ok(service.action(PackingService.Operation.cancel, input));
    }
}
