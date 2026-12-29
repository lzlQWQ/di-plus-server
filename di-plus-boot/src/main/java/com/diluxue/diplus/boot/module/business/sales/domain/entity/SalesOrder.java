package com.diluxue.diplus.boot.module.business.sales.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;

/** 销售订单。仅持久化业务原值，提交后单独保存扩展。 */
@Getter
@Setter
@TableName("sales_order")
public class SalesOrder extends BaseEntity implements PageDesignService.Row {
    /** 主键。 */
    @TableId
    public Long id;
    /** 单号。 */
    public String number;
    /** 状态。 */
    public String status;
    /** 财审标记。仅专用财审和撤销财审动作可修改。 */
    public Boolean financeApproved;
    /** 建档部门。 */
    public Long departmentId;
    /** 开单日期。 */
    @TableField("biz_date")
    public LocalDate date;
    /** 客户。 */
    public Long customerId;
    /** 店铺。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String shop;
    /** 交货日期。 */
    public LocalDate dueDate;
    /** 备注。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String remark;
    /** 合计数量。 */
    public BigDecimal totalQuantity;
    /** 合计金额。 */
    public BigDecimal totalAmount;
    /** 乐观锁版本。 */
    @Version
    public Integer version;
    /** 逻辑删除标志。 */
    @TableLogic
    public Boolean deleted;
    /** 不写入关系表的自定义字段。 */
    @TableField(exist = false)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public Map<String, List<String>> extensions;
    /** 工作簿仅读取本单已授权的原始行键及动态列，不参与订单表写入或审计快照。 */
    @TableField(exist = false)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public List<SalesLine> lines;
    /** 销售成本动态列工作簿仅使用已核验的费用明细。 */
    @TableField(exist = false)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public List<SalesCost> costs;
}
