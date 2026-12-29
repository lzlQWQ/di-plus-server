package com.diluxue.diplus.boot.module.business.finance.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import java.util.List;
import java.util.Map;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 财务往来·单据科目明细，不直接对外序列化。
 * @author DiPlus
 * @since 2026/12/28
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("finance_line")
public class FinanceLine extends BaseEntity implements DetailColumn {
    /** 主键。 */
    @TableId
    public Long id;
    /** 所属财务单据。 */
    public Long documentId;
    /** 单据内显示顺序。 */
    public Integer seq;
    /** 原始业务来源类别。 */
    public String sourceType;
    /** 库存或外协行、应付结算或财务单主键。 */
    public Long sourceId;
    /** 客户端读取的版本，只用于本次操作并发检查。 */
    @TableField(exist = false)
    public Integer sourceVersion;
    /** 凭证科目。 */
    public Long subjectId;
    /** 原币金额。 */
    public BigDecimal amount;
    /** 原因。 */
    public String reason;
    /** 调价前金额。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public BigDecimal originalAmount;
    /** 明细确认时间。 */
    public LocalDateTime confirmTime;
    /** 乐观锁版本。 */
    @Version
    public Integer version;
    /** 逻辑删除标志。 */
    @TableLogic
    public Boolean deleted;
    /** 动态值由页面设计模块按当前权限读取。 */
    @TableField(exist = false)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public Map<String, List<String>> rowExtensions;
}
