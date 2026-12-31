package com.diluxue.diplus.boot.module.business.stock.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockUpdateDTO;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockVO;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;
import java.time.LocalDate;

/**
 * 库存单据入口。与只读报表分开匹配，服务层按单据类型复核操作、范围及字段权限。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@RestController
@RequestMapping("/admin/stock/{kind:toolin|toolout|tooltransfer|toolcount|consumein|consumeout|consumetransfer|consumecount|transfer|count|adjust|otherin|otherout|sale|frame|roll|safety|selfin|factoryreject|allocate|salereturn}")
@RequiredArgsConstructor
@SaCheckLogin(type = "admin")
@Tag(name = "库存管理")
@OperateLog(recordResponseData = false)
public class StockController {
    private final StockService service;

    /** 校验分页参数 -> 限定可见库存单据 -> 输出列表。 */
    @GetMapping("/page")
    @Operation(summary = "查询库存业务单据列表")
    public ResponseDTO<StockVO.Listing> queryPage(@PathVariable StockKind kind, @Valid Query query) {
        // 仅按当前单据类型、仓库及人员范围分页。
        return ResponseDTO.ok(service.page(kind, query));
    }

    /** 校验单据范围 -> 需要打印时叠加卷匹导出权限 -> 输出授权详情。 */
    @GetMapping("/{id}")
    @Operation(summary = "查询库存业务单据详情")
    public ResponseDTO<StockVO> queryDetail(@PathVariable StockKind kind, @PathVariable Long id,
            @RequestParam(defaultValue = "false") boolean print) {
        // 打印模式不能复用普通查询权读取未过账卷标。
        return ResponseDTO.ok(new StockVO(print ? service.labels(kind, id) : service.detail(kind, id)));
    }

    /** documentId 仅用于当前草稿。barcode 查成品，materialCode 查入库码或框码，transferSide 按原调拨单号定位原批或新批。 */
    public record Lookup(@Size(max = 255) String keyword, @Positive Long parent,
                         @Positive Long warehouseId, @Positive Long documentId,
                         @Size(min = 1, max = 50) List<@NotNull @Positive Long> sourceDocumentIds,
                         @Size(max = 160) String barcode, @Positive Long skuId,
                         @AuditField(policy = AuditFieldPolicy.IGNORE) @Size(max = 160) String materialCode,
                         @Size(max = 3) String transferSide) {
        /** 原扫码调用不使用调拨单号，单独保留物料码的参数位置。 */
        public Lookup(String keyword, Long parent, Long warehouseId, Long documentId,
                      List<Long> sourceDocumentIds, String barcode, Long skuId, String materialCode) {
            this(keyword, parent, warehouseId, documentId, sourceDocumentIds, barcode, skuId, materialCode, null);
        }
        /** 保持成品条码和原销售规格查询 -> 禁止误入物料调拨。 */
        public Lookup(String keyword, Long parent, Long warehouseId, Long documentId,
                      List<Long> sourceDocumentIds, String barcode, Long skuId) {
            this(keyword, parent, warehouseId, documentId, sourceDocumentIds, barcode, skuId, null);
        }
        /** 兼容未指定销售规格的导入及内部查询。 */
        public Lookup(String keyword, Long parent, Long warehouseId, Long documentId,
                      List<Long> sourceDocumentIds, String barcode) {
            this(keyword, parent, warehouseId, documentId, sourceDocumentIds, barcode, null);
        }
    }

    /** 接收父档案或仓库 -> 复核来源权限 -> 返回关联候选。 */
    @GetMapping("/options/{field}")
    @Operation(summary = "查询库存单据的关联选项")
    public ResponseDTO<List<Map<String, Object>>> queryOptions(@PathVariable StockKind kind, @PathVariable String field,
            @Valid @ModelAttribute Lookup lookup) {
        // 父键仅用于缩小候选集，不能扩大可见范围。
        return ResponseDTO.ok(service.options(kind, field, lookup));
    }

    /** 核验单据及状态查看权 -> 获取变更摘要。 */
    @GetMapping("/{id}/history")
    @Operation(summary = "查询库存单据变更记录")
    public ResponseDTO<List<StockVO.History>> queryHistory(@PathVariable StockKind kind, @PathVariable Long id) {
        // 不接受客户端指定日志业务类型。
        return ResponseDTO.ok(service.history(kind, id));
    }

    /** 校验新增内容 -> 保存库存草稿 -> 返回新主键。 */
    @PostMapping
    @RepeatSubmit
    @Operation(summary = "新建库存业务单据")
    public ResponseDTO<String> createRecord(@PathVariable StockKind kind, @Valid @RequestBody StockUpdateDTO input) {
        // 标记新增，使用独立的新建字段权限。
        return ResponseDTO.ok(service.save(kind, input, true));
    }

    /** 验证版本 -> 锁定草稿 -> 保存单头、明细和扩展。 */
    @PutMapping
    @RepeatSubmit
    @Operation(summary = "修改库存业务单据")
    public ResponseDTO<String> updateRecord(@PathVariable StockKind kind, @Valid @RequestBody StockUpdateDTO input) {
        // 标记修改，保留未提交的授权外字段。
        return ResponseDTO.ok(service.save(kind, input, false));
    }

    /** 识别动作 -> 核验独立权限与原状态 -> 执行事务并返回主键。 */
    @PostMapping("/transitions/{transition}")
    @RepeatSubmit
    @Operation(summary = "流转库存业务单据")
    public ResponseDTO<String> executeTransition(@PathVariable StockKind kind, @PathVariable String transition,
            @Valid @RequestBody StockUpdateDTO.Transition input) {
        // 客户端仅提交动作名和目标版本，由服务端确定新状态。
        return ResponseDTO.ok(service.transition(kind, transition, input));
    }

    /** 按单号、状态、仓库、业务日期、动态字段和已授权的列表显示列筛选。 */
    public record Query(@Min(1) @Max(1000000) int pageNum, @Min(1) @Max(500) int pageSize,
            @Size(max = 100) String keyword, @Size(max = 20) String status, @Positive Long warehouseId,
            LocalDate dateStart, LocalDate dateEnd, String extensionFilter,
            @AuditField(policy = AuditFieldPolicy.IGNORE) @Valid @Size(max = 64)
            List<PageParam.@NotNull HeaderFilter> headerFilters, @Valid PageParam.HeaderSort headerSort) {
        /** 旧调用和款号使用记录未提供表头条件，保持原顺序。 */
        public Query(int pageNum, int pageSize, String keyword, String status, Long warehouseId,
                     LocalDate dateStart, LocalDate dateEnd, String extensionFilter) {
            this(pageNum, pageSize, keyword, status, warehouseId, dateStart, dateEnd, extensionFilter, null, null);
        }
    }
}
