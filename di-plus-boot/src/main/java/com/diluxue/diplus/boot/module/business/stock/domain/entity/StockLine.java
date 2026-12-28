package com.diluxue.diplus.boot.module.business.stock.domain.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;

/**
 * 库存单据明细，只在业务服务内处理，输出前须裁剪业务字段与关联资料。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Getter
@Setter
@TableName("stock_line")
public class StockLine extends BaseEntity implements DetailColumn {
    /** 明细主键。 */
    @TableId
    public Long id;
    /** 所属库存单据。 */
    public Long documentId;
    /** 单内行序。 */
    @TableField(value = "biz_seq")
    public Integer sequence;
    /** 自制成品关联的生产报工，不能作为其他类型单据的库存批次使用。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long progressId;
    /** 自制报工或出库批次带入的制单配码行，历史批次不推算。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long mpsLineId;
    /** 销售出库承接的配货行或客户退货对应的原销售行。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long sourceLineId;
    /** 来源库存批次。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long lotId;
    /** 面辅料。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long materialId;
    /** 成品款号。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long styleId;
    /** 销售订单明细。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long salesLineId;
    /** 货品规格。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long skuId;
    /** 所属库位。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long binId;
    /** 调入库位。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long targetBinId;
    /** 订单PO。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String po;
    /** 颜色。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String color;
    /** 成品尺码。 */
    @TableField(value = "biz_size", updateStrategy = FieldStrategy.ALWAYS)
    public String size;
    /** 物料规格。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String spec;
    /** 入库或调入的新批号。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String batch;
    /** 卷匹条码。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String barcode;
    /** 计量单位。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String unit;
    /** 本行数量。 */
    public BigDecimal quantity;
    /** 本行单价。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public BigDecimal price;
    /** 本行金额。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public BigDecimal amount;
    /** 盘点时的账面数量。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public BigDecimal bookQuantity;
    /** 盘盈盘亏差异。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public BigDecimal difference;
    /** 库存上限。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public BigDecimal upperQuantity;
    /** 盘点时的批次流水版本，仅作并发冲突校验。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long eventMark;
    /** 明细备注。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String lineRemark;
    /** 乐观锁版本，更新时须与当前记录一致。 */
    @Version
    public Integer version;
    /** 逻辑删除标志，历史行仍保留。 */
    @TableLogic
    public Boolean deleted;
    /** 经页面设计服务校验的扩展值，不写入业务表及日志。 */
    @TableField(exist = false)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public Map<String, List<String>> rowExtensions;
}
