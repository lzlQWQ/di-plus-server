package com.diluxue.diplus.boot.module.business.sample.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.boot.module.system.design.*;
import com.diluxue.diplus.base.module.support.audit.security.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 样衣管理 · 业务单据。仅业务服务使用，禁止作为未裁剪的响应对象。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sample_document")
public class SampleDocument extends BaseEntity implements PageDesignService.Row {
    /** 业务行稳定主键。 */
    @TableId
    public Long id;
    /** 单号。 */
    public String number;
    /** 业务类别。 */
    public String kind;
    /** 状态。 */
    public String status;
    /** 建档部门。 */
    public Long departmentId;
    /** 业务日期。 */
    @TableField(value = "biz_date")
    public LocalDate date;
    /** 款号。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long styleId;
    /** 由生产订单转入时一次性绑定，后续不允许改挂。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.NEVER)
    public Long productionOrderId;
    /** 客户。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long customerId;
    /** 报价款色快照。旧单没有指定时保留空值。 */
    @TableField(value = "quote_color", updateStrategy = FieldStrategy.ALWAYS)
    public String color;
    /** 报价款码快照。旧单没有指定时保留空值。 */
    @TableField(value = "quote_size", updateStrategy = FieldStrategy.ALWAYS)
    public String size;
    /** 加工费。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public BigDecimal laborCost;
    /** 其他费用。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public BigDecimal otherCost;
    /** 利润率（%）。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public BigDecimal profitRate;
    /** 到期日。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public LocalDate dueDate;
    /** 样品类型。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String sampleType;
    /** 样品订单。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long sourceId;
    /** 返修排期追溯原评审，作废仍保留来源。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long repairReviewId;
    /** 员工。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long employeeId;
    /** 评审结论。 */
    @TableField(value = "biz_result", updateStrategy = FieldStrategy.ALWAYS)
    public String result;
    /** 备注。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String remark;
    /** 金额。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public BigDecimal amount;
    /** 归还日期。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public LocalDate returnDate;
    /** 乐观锁版本。 */
    @Version
    public Integer version;
    /** 移除明细后保留原值。 */
    @TableLogic
    public Boolean deleted;
    /** 仅明细工作簿加载，原单查询和写入不映射此列。 */
    @TableField(exist = false)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<SampleLine> lines;
    /** 仅传递经页面设计模块校验的扩展值。 */
    @TableField(exist = false)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public Map<String, List<String>> extensions;
}
