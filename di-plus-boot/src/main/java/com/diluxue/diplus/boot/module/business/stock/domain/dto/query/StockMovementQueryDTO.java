package com.diluxue.diplus.boot.module.business.stock.domain.dto.query;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import lombok.Getter;
import lombok.Setter;

/**
 * 单据日期按自然日闭区间，分组前按可见明细筛选，表头条件作用于分组结果。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@Setter
@PageParam.Headers({"number", "date", "status", "warehouseName", "targetWarehouseName", "customerName",
        "factoryName", "materialName", "styleName", "skuName", "po", "color",
        "size", "spec", "mpsLineName", "batch", "lotName", "binName",
        "targetBinName", "sourceLineName", "salesLineName", "progressName", "unit", "quantity",
        "bookQuantity", "difference", "price", "amount", "pendingIn", "pendingOut",
        "lineRemark", "financeApproved", "rollCount", "pendingPack", "unassigned"})
public class StockMovementQueryDTO extends PageParam {
    /** 业务来源按枚举和服务白名单共同约束。 */
    @NotNull
    @Schema(description = "收发单据类型", example = "otherin")
    private StockKind kind;
    /** 不同聚合维度不得串用表头。 */
    @NotNull
    @Pattern(regexp = "detail|item|document")
    @Schema(description = "明细、按商品或按单据汇总", example = "detail")
    private String mode;
    /** 当前单据状态。 */
    @Pattern(regexp = "DRAFT|SUBMITTED|APPROVED|POSTED|CLOSED|VOID")
    private String status;
    /** 起始业务日期。 */
    private LocalDate dateStart;
    /** 截止业务日期。 */
    private LocalDate dateEnd;
    /** 只匹配当前已授权的来源标签。 */
    @Size(max = 100)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String keyword;
}
