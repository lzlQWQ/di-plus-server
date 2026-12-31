package com.diluxue.diplus.boot.module.business.mps.domain.dto;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsOrder;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.Map;
import java.util.function.Predicate;
import lombok.Getter;
import lombok.Setter;

/**
 * 制单主列表与导出共用的筛选条件，表头按页面展示名称和来源权限查询。
 *
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@Setter
@PageParam.Headers(resource = "mpsOrder", value = {"number", "status", "cutAllowedFlag", "productionNo:productionId",
        "date", "dueDate", "totalQuantity", "remark", "createTime", "updateTime"})
public class MpsQueryDTO extends ExtensionQuery {
    /** 按制单号搜索。 */
    @Size(max = 100)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String keyword;
    /** 已授权的生产订单。 */
    @Positive
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long productionId;
    /** 单据状态代码。 */
    @Size(max = 16)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String status;
    /** 开单日期起。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDate startDate;
    /** 开单日期止。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDate endDate;

    /** 保留既有无分页参数的导出和列表请求。 */
    public MpsQueryDTO() {
        setPageNum(1L);
        setPageSize(20L);
    }

    @Override
    @Min(1)
    @Max(1000000)
    public Long getPageNum() {
        return super.getPageNum();
    }

    @Override
    @Min(1)
    public Long getPageSize() {
        return super.getPageSize();
    }

    /**
     * 在来源和款号可见的制单范围内，按页面值查询并保留相同值的稳定次序。
     * @param query 已经限定入口和来源范围的制单查询
     * @param authorized 复核制单字段、来源字段和派生值所需的权限
     */
    public void applyHeaders(LambdaQueryWrapper<MpsOrder> query, Predicate<String> authorized) {
        // 仅关联已经过来源范围校验的生产单，展示编号与状态按页面文本匹配。
        PageUtil.applyHeaders(this, query, Map.of(
                "number", MpsOrder::getNumber, "date", MpsOrder::getDate, "dueDate", MpsOrder::getDueDate,
                "totalQuantity", MpsOrder::getTotalQuantity, "remark", MpsOrder::getRemark,
                "createTime", MpsOrder::getCreateTime, "updateTime", MpsOrder::getUpdateTime), Map.of(
                "cutAllowedFlag", "(CASE cut_allowed_flag WHEN 1 THEN '是' WHEN 0 THEN '否' END)",
                "status", "(CASE status WHEN 'DRAFT' THEN '草稿' WHEN 'APPROVED' THEN '已审核'"
                        + " WHEN 'CLOSED' THEN '已结案' WHEN 'VOID' THEN '已作废' END)",
                "productionNo", "(SELECT p.order_no FROM trade_order p WHERE p.id = mps_order.production_id"
                        + " AND p.deleted = 0 AND p.kind = 'PRODUCTION_ORDER')"));
        // 表头白名单已由 PageUtil 校验，执行前继续复核生产单和数量来源的附加授权。
        if (getHeaderFilters() != null && getHeaderFilters().stream().anyMatch(f -> !authorized.test(f.getField()))
                || getHeaderSort() != null && !authorized.test(getHeaderSort().getField())) {
            throw new BusinessException("表头字段不可用，请重置筛选条件");
        }
        query.orderByDesc(MpsOrder::getCreateTime, MpsOrder::getId);
    }
}
