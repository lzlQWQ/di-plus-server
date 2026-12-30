package com.diluxue.diplus.boot.module.business.stock.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.StockReportController.Query;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.FinishedLotUpdateDTO;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.FinishedLotVO;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockReportVO;
import com.diluxue.diplus.boot.module.business.stock.service.FinishedLotService;
import com.diluxue.diplus.boot.module.business.stock.service.StockReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/** 业务操作沿用成品台账、调整单与独立的过账权限。
 * @author DiPlus
 * @since 2026/12/29
 */
@RestController
@RequestMapping("/admin/stock/finished")
@RequiredArgsConstructor
@Tag(name = "成品库存台账")
@OperateLog(recordResponseData = false)
public class FinishedLotController {
    private final StockReportService reports;
    private final FinishedLotService service;

    /**
     * 看板或下钻窗口独有的表头条件。原台账 Query 在汇总前生效，这两个可选参数仅用于当前层级。
     * @param viewFilters 当前层级的可见列筛选，不记录筛选值
     * @param viewSort 当前层级单列排序，同值保留台账顺序
     */
    public record SkcQuery(@AuditField(policy = AuditFieldPolicy.IGNORE) @Valid @Size(max = 64)
                           List<PageParam.@NotNull HeaderFilter> viewFilters, @Valid PageParam.HeaderSort viewSort) {}

    /** 复核台账筛选 -> 按款色汇总 -> 根据看板表头查排后分页返回。 */
    @GetMapping("/skc")
    @SaCheckPermission(value = {"stock:finished:query", "stock:finished:skc"}, type = "admin")
    @Operation(summary = "查询成品 SKC 看板")
    public ResponseDTO<StockReportVO.Page> queryPage(@Valid Query query, @Valid SkcQuery view) {
        // 复用台账来源和规格范围，不能把合计值条件下推到单个批次。
        return ResponseDTO.ok(reports.skc(query, false, view));
    }

    /** 重新聚合 -> 定位有权分组 -> 根据明细表头查排后分页返回批次。 */
    @GetMapping("/skc/lots")
    @SaCheckPermission(value = {"stock:finished:query", "stock:finished:skc"}, type = "admin")
    @Operation(summary = "查询成品 SKC 批次明细")
    public ResponseDTO<StockReportVO.Page> queryLots(@Valid Query query, @Valid SkcQuery view) {
        // 不接受客户端自组批次清单，组内筛选不影响分组键。
        return ResponseDTO.ok(reports.skc(query, true, view));
    }

    /** 检查批次 -> 裁剪来源占用和变更历史。 */
    @GetMapping("/trace")
    @SaCheckPermission(value = {"stock:finished:query", "stock:finished:trace"}, type = "admin")
    @Operation(summary = "查看成品占用来源和合并改批历史")
    public ResponseDTO<List<FinishedLotVO>> queryTrace(@RequestParam @Positive Long lotId) {
        // 仅返回授权的明细。
        return ResponseDTO.ok(service.trace(lotId));
    }

    /** 复核选择集 -> 读取批号及版本。 */
    @GetMapping("/snapshots")
    @SaCheckPermission(value = "stock:finished:query", type = "admin")
    @Operation(summary = "核对成品批次操作版本")
    public ResponseDTO<List<FinishedLotVO.Preview>> querySnapshots(@RequestParam @NotEmpty @Size(max = 100) List<@Positive @NotNull Long> ids) {
        // 版本用于确认窗口，不参与审批。
        return ResponseDTO.ok(service.snapshots(ids));
    }

    /** 校验新批号 -> 全批加锁并追加变更。 */
    @PutMapping("/batches")
    @RepeatSubmit
    @SaCheckPermission(value = {"stock:finished:query", "stock:finished:rebatch"}, type = "admin")
    @Operation(summary = "批量修改成品批号")
    public ResponseDTO<String> updateBatches(@Valid @RequestBody FinishedLotUpdateDTO body) {
        // 只返回首条变更主键。
        return ResponseDTO.ok(service.rebatch(body));
    }

    /** 归属和可用量核对 -> 生成合并调整草稿。 */
    @PostMapping("/merges")
    @RepeatSubmit
    @SaCheckPermission(value = {"stock:finished:query", "stock:finished:merge", "stock:adjust:query", "stock:adjust:add"}, type = "admin")
    @Operation(summary = "生成成品合并调整草稿")
    public ResponseDTO<String> createMerge(@Valid @RequestBody FinishedLotUpdateDTO body) {
        // 后续审批和过账由库存调整单独立授权。
        return ResponseDTO.ok(service.merge(body));
    }
}
