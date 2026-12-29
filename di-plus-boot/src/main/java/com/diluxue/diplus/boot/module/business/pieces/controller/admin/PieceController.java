package com.diluxue.diplus.boot.module.business.pieces.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.pieces.constant.PieceAction;
import com.diluxue.diplus.boot.module.business.pieces.constant.PieceKind;
import com.diluxue.diplus.boot.module.business.pieces.domain.dto.*;
import com.diluxue.diplus.boot.module.business.pieces.domain.vo.PieceVO;
import com.diluxue.diplus.boot.module.business.pieces.domain.vo.PieceExcelVO;
import com.diluxue.diplus.boot.module.business.pieces.service.PieceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 裁片与半成品专账，单张工票为收发与追溯的最小单位。
 * @author DiPlus
 * @since 2026/12/29
 */
@RestController
@RequestMapping("/admin/pieces/stock")
@RequiredArgsConstructor
@SaCheckLogin(type = "admin")
@Tag(name = "裁片与半成品专账")
@OperateLog(recordResponseData = false)
public class PieceController {
    private final PieceService service;

    /** 查询专账单据，按当前账号和应用权限提交服务端复核。 */
    @GetMapping("/page")
    @SaCheckPermission(value = {"pieces:stock:query"}, type = "admin")
    @Operation(summary = "查询专账单据")
    public ResponseDTO<PageResult<PieceVO>> queryPage(@Valid @ModelAttribute PieceQueryDTO input) {
        // 仅返回授权结果。
        return ResponseDTO.ok(service.page(input));
    }

    /** 查看专账单据，按当前账号和应用权限提交服务端复核。 */
    @GetMapping("/{id}")
    @SaCheckPermission(value = {"pieces:stock:query"}, type = "admin")
    @Operation(summary = "查看专账单据")
    public ResponseDTO<PieceVO> queryDetail(@PathVariable Long id) {
        // 仅返回授权结果。
        return ResponseDTO.ok(service.detail(id));
    }

    /** 查询可操作仓库，按当前账号和应用权限提交服务端复核。 */
    @GetMapping("/warehouses")
    @SaCheckPermission(value = {"pieces:stock:query"}, type = "admin")
    @Operation(summary = "查询可操作仓库")
    public ResponseDTO<List<PieceVO>> queryWarehouses(@RequestParam boolean semi) {
        // 仅返回授权结果。
        return ResponseDTO.ok(service.warehouses(semi));
    }

    /** 查询工票库存与流水，按当前账号和应用权限提交服务端复核。 */
    @GetMapping("/stock")
    @SaCheckPermission(value = {"pieces:stock:query", "pieces:stock:stock"}, type = "admin")
    @Operation(summary = "查询工票库存与流水")
    public ResponseDTO<List<PieceVO>> queryStock(@RequestParam Long ticketId) {
        // 仅返回授权结果。
        return ResponseDTO.ok(service.stock(ticketId));
    }

    /** 查询半成品齐套，按当前账号和应用权限提交服务端复核。 */
    @GetMapping("/kits")
    @SaCheckPermission(value = {"pieces:stock:query", "pieces:stock:kits"}, type = "admin")
    @Operation(summary = "查询半成品齐套")
    public ResponseDTO<List<PieceVO>> queryKits(@RequestParam Long ticketId) {
        // 仅返回授权结果。
        return ResponseDTO.ok(service.kits(ticketId));
    }

    /** 半成品入库，按当前账号和应用权限提交服务端复核。 */
    @PostMapping("/semiIn")
    @RepeatSubmit
    @SaCheckPermission(value = {"pieces:stock:query", "pieces:stock:semiIn"}, type = "admin")
    @Operation(summary = "半成品入库")
    public ResponseDTO<Long> createSemiIn(@Valid @RequestBody PieceAddDTO input) {
        // 仅返回授权结果。
        return ResponseDTO.ok(service.create(PieceKind.semiIn, input));
    }

    /** 半成品出库，按当前账号和应用权限提交服务端复核。 */
    @PostMapping("/semiOut")
    @RepeatSubmit
    @SaCheckPermission(value = {"pieces:stock:query", "pieces:stock:semiOut"}, type = "admin")
    @Operation(summary = "半成品出库")
    public ResponseDTO<Long> createSemiOut(@Valid @RequestBody PieceAddDTO input) {
        // 仅返回授权结果。
        return ResponseDTO.ok(service.create(PieceKind.semiOut, input));
    }

    /** 半成品调拨，按当前账号和应用权限提交服务端复核。 */
    @PostMapping("/semiTransfer")
    @RepeatSubmit
    @SaCheckPermission(value = {"pieces:stock:query", "pieces:stock:semiTransfer"}, type = "admin")
    @Operation(summary = "半成品调拨")
    public ResponseDTO<Long> createSemiTransfer(@Valid @RequestBody PieceAddDTO input) {
        // 仅返回授权结果。
        return ResponseDTO.ok(service.create(PieceKind.semiTransfer, input));
    }

    /** 半成品盘点，按当前账号和应用权限提交服务端复核。 */
    @PostMapping("/semiCount")
    @RepeatSubmit
    @SaCheckPermission(value = {"pieces:stock:query", "pieces:stock:semiCount"}, type = "admin")
    @Operation(summary = "半成品盘点")
    public ResponseDTO<Long> createSemiCount(@Valid @RequestBody PieceAddDTO input) {
        // 仅返回授权结果。
        return ResponseDTO.ok(service.create(PieceKind.semiCount, input));
    }

    /** 半成品调整，按当前账号和应用权限提交服务端复核。 */
    @PostMapping("/semiAdjust")
    @RepeatSubmit
    @SaCheckPermission(value = {"pieces:stock:query", "pieces:stock:semiAdjust"}, type = "admin")
    @Operation(summary = "半成品调整")
    public ResponseDTO<Long> createSemiAdjust(@Valid @RequestBody PieceAddDTO input) {
        // 仅返回授权结果。
        return ResponseDTO.ok(service.create(PieceKind.semiAdjust, input));
    }

    /** 裁片入库，按当前账号和应用权限提交服务端复核。 */
    @PostMapping("/cutIn")
    @RepeatSubmit
    @SaCheckPermission(value = {"pieces:stock:query", "pieces:stock:cutIn"}, type = "admin")
    @Operation(summary = "裁片入库")
    public ResponseDTO<Long> createCutIn(@Valid @RequestBody PieceAddDTO input) {
        // 仅返回授权结果。
        return ResponseDTO.ok(service.create(PieceKind.cutIn, input));
    }

    /** 裁片出库，按当前账号和应用权限提交服务端复核。 */
    @PostMapping("/cutOut")
    @RepeatSubmit
    @SaCheckPermission(value = {"pieces:stock:query", "pieces:stock:cutOut"}, type = "admin")
    @Operation(summary = "裁片出库")
    public ResponseDTO<Long> createCutOut(@Valid @RequestBody PieceAddDTO input) {
        // 仅返回授权结果。
        return ResponseDTO.ok(service.create(PieceKind.cutOut, input));
    }

    /** 裁片红单退仓，按当前账号和应用权限提交服务端复核。 */
    @PostMapping("/cutReturn")
    @RepeatSubmit
    @SaCheckPermission(value = {"pieces:stock:query", "pieces:stock:cutReturn"}, type = "admin")
    @Operation(summary = "裁片红单退仓")
    public ResponseDTO<Long> createCutReturn(@Valid @RequestBody PieceAddDTO input) {
        // 仅返回授权结果。
        return ResponseDTO.ok(service.create(PieceKind.cutReturn, input));
    }

    /** 裁片调拨，按当前账号和应用权限提交服务端复核。 */
    @PostMapping("/cutTransfer")
    @RepeatSubmit
    @SaCheckPermission(value = {"pieces:stock:query", "pieces:stock:cutTransfer"}, type = "admin")
    @Operation(summary = "裁片调拨")
    public ResponseDTO<Long> createCutTransfer(@Valid @RequestBody PieceAddDTO input) {
        // 仅返回授权结果。
        return ResponseDTO.ok(service.create(PieceKind.cutTransfer, input));
    }

    /** 委外领裁片，按当前账号和应用权限提交服务端复核。 */
    @PostMapping("/cutIssue")
    @RepeatSubmit
    @SaCheckPermission(value = {"pieces:stock:query", "pieces:stock:cutIssue"}, type = "admin")
    @Operation(summary = "委外领裁片")
    public ResponseDTO<Long> createCutIssue(@Valid @RequestBody PieceAddDTO input) {
        // 仅返回授权结果。
        return ResponseDTO.ok(service.create(PieceKind.cutIssue, input));
    }

    /** 审核，按当前账号和应用权限提交服务端复核。 */
    @PutMapping("/approve")
    @RepeatSubmit
    @SaCheckPermission(value = {"pieces:stock:query", "pieces:stock:approve"}, type = "admin")
    @Operation(summary = "审核")
    public ResponseDTO<Long> updateApprove(@Valid @RequestBody PieceAddDTO.Action input) {
        // 仅返回授权结果。
        return ResponseDTO.ok(service.transition(PieceAction.approve, input));
    }

    /** 撤审，按当前账号和应用权限提交服务端复核。 */
    @PutMapping("/unapprove")
    @RepeatSubmit
    @SaCheckPermission(value = {"pieces:stock:query", "pieces:stock:unapprove"}, type = "admin")
    @Operation(summary = "撤审")
    public ResponseDTO<Long> updateUnapprove(@Valid @RequestBody PieceAddDTO.Action input) {
        // 仅返回授权结果。
        return ResponseDTO.ok(service.transition(PieceAction.unapprove, input));
    }

    /** 过账，按当前账号和应用权限提交服务端复核。 */
    @PutMapping("/post")
    @RepeatSubmit
    @SaCheckPermission(value = {"pieces:stock:query", "pieces:stock:post"}, type = "admin")
    @Operation(summary = "过账")
    public ResponseDTO<Long> updatePost(@Valid @RequestBody PieceAddDTO.Action input) {
        // 仅返回授权结果。
        return ResponseDTO.ok(service.transition(PieceAction.post, input));
    }

    /** 冲销，按当前账号和应用权限提交服务端复核。 */
    @PutMapping("/reverse")
    @RepeatSubmit
    @SaCheckPermission(value = {"pieces:stock:query", "pieces:stock:reverse"}, type = "admin")
    @Operation(summary = "冲销")
    public ResponseDTO<Long> updateReverse(@Valid @RequestBody PieceAddDTO.Action input) {
        // 仅返回授权结果。
        return ResponseDTO.ok(service.transition(PieceAction.reverse, input));
    }

    /** 作废，按当前账号和应用权限提交服务端复核。 */
    @PutMapping("/void")
    @RepeatSubmit
    @SaCheckPermission(value = {"pieces:stock:query", "pieces:stock:void"}, type = "admin")
    @Operation(summary = "作废")
    public ResponseDTO<Long> updateVoid(@Valid @RequestBody PieceAddDTO.Action input) {
        // 仅返回授权结果。
        return ResponseDTO.ok(service.transition(PieceAction.cancel, input));
    }

    /** 修改草稿，按当前账号和应用权限提交服务端复核。 */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"pieces:stock:query", "pieces:stock:update"}, type = "admin")
    @Operation(summary = "修改草稿")
    public ResponseDTO<Long> update(@Valid @RequestBody PieceUpdateDTO input) {
        // 仅返回授权结果。
        return ResponseDTO.ok(service.update(input));
    }

    /**
     * 按箱批量创建半成品入库草稿。
     * 执行流程：校验整批参数 -> 同一事务复核来源并逐张办理 -> 返回与输入顺序一致的主键。
     * @param input 同仓工票与箱码
     * @return 专账单据主键，任一单据失败则整批回滚
     */
    @PostMapping("/semiIn/batches")
    @RepeatSubmit
    @SaCheckPermission(value = {"pieces:stock:query", "pieces:stock:semiIn"}, type = "admin")
    @Operation(summary = "按箱批量创建半成品入库草稿")
    public ResponseDTO<List<String>> createSemiInBatch(@Valid @RequestBody PieceAddDTO.Receipts input) {
        // 操作类型由路由确定，不接受请求体覆盖。
        return ResponseDTO.ok(service.createReceipts(PieceKind.semiIn, input.getRows()));
    }

    /**
     * 按箱批量创建裁片入库草稿。
     * 执行流程：校验整批参数 -> 同一事务复核来源并逐张办理 -> 返回与输入顺序一致的主键。
     * @param input 同仓工票与箱码
     * @return 专账单据主键，任一单据失败则整批回滚
     */
    @PostMapping("/cutIn/batches")
    @RepeatSubmit
    @SaCheckPermission(value = {"pieces:stock:query", "pieces:stock:cutIn"}, type = "admin")
    @Operation(summary = "按箱批量创建裁片入库草稿")
    public ResponseDTO<List<String>> createCutInBatch(@Valid @RequestBody PieceAddDTO.Receipts input) {
        // 操作类型由路由确定，不接受请求体覆盖。
        return ResponseDTO.ok(service.createReceipts(PieceKind.cutIn, input.getRows()));
    }

    /**
     * 批量审核专账单据。
     * 执行流程：校验整批参数 -> 同一事务复核来源并逐张办理 -> 返回与输入顺序一致的主键。
     * @param input 单据与预期版本
     * @return 专账单据主键，任一单据失败则整批回滚
     */
    @PutMapping("/approve/batches")
    @RepeatSubmit
    @SaCheckPermission(value = {"pieces:stock:query", "pieces:stock:approve"}, type = "admin")
    @Operation(summary = "批量审核专账单据")
    public ResponseDTO<List<String>> updateApproveBatch(@Valid @RequestBody PieceAddDTO.Actions input) {
        // 操作类型由路由确定，不接受请求体覆盖。
        return ResponseDTO.ok(service.transitionBatch(PieceAction.approve, input.getRows()));
    }

    /**
     * 批量撤审专账单据。
     * 执行流程：校验整批参数 -> 同一事务复核来源并逐张办理 -> 返回与输入顺序一致的主键。
     * @param input 单据与预期版本
     * @return 专账单据主键，任一单据失败则整批回滚
     */
    @PutMapping("/unapprove/batches")
    @RepeatSubmit
    @SaCheckPermission(value = {"pieces:stock:query", "pieces:stock:unapprove"}, type = "admin")
    @Operation(summary = "批量撤审专账单据")
    public ResponseDTO<List<String>> updateUnapproveBatch(@Valid @RequestBody PieceAddDTO.Actions input) {
        // 操作类型由路由确定，不接受请求体覆盖。
        return ResponseDTO.ok(service.transitionBatch(PieceAction.unapprove, input.getRows()));
    }

    /**
     * 批量过账专账单据。
     * 执行流程：校验整批参数 -> 同一事务复核来源并逐张办理 -> 返回与输入顺序一致的主键。
     * @param input 单据与预期版本
     * @return 专账单据主键，任一单据失败则整批回滚
     */
    @PutMapping("/post/batches")
    @RepeatSubmit
    @SaCheckPermission(value = {"pieces:stock:query", "pieces:stock:post"}, type = "admin")
    @Operation(summary = "批量过账专账单据")
    public ResponseDTO<List<String>> updatePostBatch(@Valid @RequestBody PieceAddDTO.Actions input) {
        // 操作类型由路由确定，不接受请求体覆盖。
        return ResponseDTO.ok(service.transitionBatch(PieceAction.post, input.getRows()));
    }

    /**
     * 批量冲销专账单据。
     * 执行流程：校验整批参数 -> 同一事务复核来源并逐张办理 -> 返回与输入顺序一致的主键。
     * @param input 单据与预期版本
     * @return 专账单据主键，任一单据失败则整批回滚
     */
    @PutMapping("/reverse/batches")
    @RepeatSubmit
    @SaCheckPermission(value = {"pieces:stock:query", "pieces:stock:reverse"}, type = "admin")
    @Operation(summary = "批量冲销专账单据")
    public ResponseDTO<List<String>> updateReverseBatch(@Valid @RequestBody PieceAddDTO.Actions input) {
        // 操作类型由路由确定，不接受请求体覆盖。
        return ResponseDTO.ok(service.transitionBatch(PieceAction.reverse, input.getRows()));
    }

    /**
     * 批量作废专账单据。
     * 执行流程：校验整批参数 -> 同一事务复核来源并逐张办理 -> 返回与输入顺序一致的主键。
     * @param input 单据与预期版本
     * @return 专账单据主键，任一单据失败则整批回滚
     */
    @PutMapping("/void/batches")
    @RepeatSubmit
    @SaCheckPermission(value = {"pieces:stock:query", "pieces:stock:void"}, type = "admin")
    @Operation(summary = "批量作废专账单据")
    public ResponseDTO<List<String>> updateVoidBatch(@Valid @RequestBody PieceAddDTO.Actions input) {
        // 操作类型由路由确定，不接受请求体覆盖。
        return ResponseDTO.ok(service.transitionBatch(PieceAction.cancel, input.getRows()));
    }

    /** 按列表全部筛选条件导出已授权记录。 */
    @GetMapping("/exports")
    @SaCheckPermission(value = {"pieces:stock:query", "pieces:stock:export"}, type = "admin")
    @Operation(summary = "导出裁片与半成品专账")
    public void export(@Validated(PageParam.Filter.class) @ModelAttribute PieceQueryDTO input,
                       HttpServletResponse response) throws IOException {
        // 服务层校验筛选、来源范围和空结果。
        var data = service.exportRows(input);
        // 固定列和动态列独立授权。
        ExcelUtil.exportExcelWithDynamicColumns(response, "裁片与半成品专账.xlsx", PieceExcelVO.class,
                data.rows(), data.columns());
    }
}
