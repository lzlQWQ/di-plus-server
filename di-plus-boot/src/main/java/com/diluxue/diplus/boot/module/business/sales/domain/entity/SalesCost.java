package com.diluxue.diplus.boot.module.business.sales.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;

/** 销售订单成本快照。物料行附实际物料主键，普通费用不引用物料。 */
@Getter
@Setter
@TableName("sales_order_cost")
public class SalesCost extends BaseEntity implements DetailColumn {
    /** 明细主键。 */
    @TableId
    public Long id;
    /** 销售单头主键，禁止跨单使用。 */
    public Long orderId;
    /** 行序。 */
    public Integer seq;
    /** 原料或辅料档案。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long costMaterialId;
    /** 费用名称或用料部位。 */
    public String costItem;
    /** 本单总用量或费用数量。 */
    public BigDecimal costQuantity;
    /** 本单成本单价。 */
    public BigDecimal costPrice;
    /** 舍入后的成本小计。 */
    public BigDecimal costAmount;
    /** 备注。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String costRemark;
    /** 乐观锁。 */
    @Version
    public Integer version;
    /** 软删除。 */
    @TableLogic
    public Boolean deleted;
    /** 同原单保存的行扩展。 */
    @TableField(exist = false)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public Map<String, List<String>> rowExtensions;
}
