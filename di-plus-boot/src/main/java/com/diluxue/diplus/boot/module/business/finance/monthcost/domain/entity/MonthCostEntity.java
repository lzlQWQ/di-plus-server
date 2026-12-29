package com.diluxue.diplus.boot.module.business.finance.monthcost.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

/**
 * 仓库、账簿及自然月构成唯一财务期间。已结版本仅追加，反结不删除快照。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@Setter
@TableName(value = "finance_month_cost", autoResultMap = true)
public class MonthCostEntity extends BaseEntity {
    /** 稳定审计目标。 */
    @TableId
    public Long id;
    /** 首次建账所属部门，重结不变。 */
    public Long departmentId;
    /** 实际仓库，由仓库域复核查询和操作权限。 */
    public Long warehouseId;
    /** 库存类型。 */
    public String book;
    /** 结算月份第一天。 */
    public LocalDate periodStart;
    /** 盘点状态。 */
    public Status status;
    /** 当期盘点和历次封存，日志不记录成本。 */
    @TableField(typeHandler = JacksonTypeHandler.class)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public Valuation valuation;
    /** 使用乐观锁防止旧页面覆盖。 */
    @Version
    public Integer version;

    /** 可操作状态与页面中文名称。 */
    public enum Status {
        DRAFT("草稿"), APPROVED("已审核"), CLOSED("已月结"), LOCKED("已锁期");
        public final String label;
        Status(String label) { this.label = label; }
    }

    /** 当前工作版本与不可变的已结历史。 */
    public record Valuation(List<Line> current, List<Snapshot> history) {}
    /** 封存时的来源版本及逐批数量、金额。 */
    public record Snapshot(int stockVersion, List<Line> lines) {}
    /** 区分明确调价与上期结转。重算时保留明确调价，其他批次仅从已结上期继承。 */
    public record Line(String lotId, BigDecimal opening, BigDecimal inbound, BigDecimal outbound, BigDecimal closing,
                       BigDecimal openingAmount, BigDecimal price, BigDecimal amount, boolean adjusted,
                       BigDecimal inboundAmount) {}
}
