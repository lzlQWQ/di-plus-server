package com.diluxue.diplus.boot.module.business.order.domain.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;

/** 生产订单物料清单，业务数据冻结在本单，不随来源档案变化。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("trade_order_bom")
public class ProductionBomEntity extends ProductionSnapshotEntity {
    /** 自动结案本行余量的采购单，用于撤审时核验归属。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.NEVER)
    private Long closedByPurchaseId;
    /** 款号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long itemId;

    /** 用料所属套装子款，留空由主件承接。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long childItemId;

    /** 款号编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String itemCode;

    /** 物料。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long materialId;

    /** 物料编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String materialCode;

    /** 物料名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String materialName;

    /** 是否辅料。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Boolean accessoryFlag;

    /** 物料版本。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer sourceVersion;

    /** 使用部位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String usageName;

    /** 冻结本行来源，自动抵扣可排除库存来源。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String mateSource;

    /** 备料标记与需求行是否已确认分开维护。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Boolean spareFlag;

    /** 物料规格。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String specName;

    /** 物料色号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String colorNumber;

    /** 款色。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String styleColor;

    /** 款码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String styleSize;

    /** PO。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String po;

    /** 用量单位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String unitName;

    /** 单耗。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal quantity;

    /** 损耗率（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal lossRate;

    /** 单价。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal price;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String remark;
}
