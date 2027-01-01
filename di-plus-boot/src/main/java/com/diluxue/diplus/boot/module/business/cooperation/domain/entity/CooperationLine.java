package com.diluxue.diplus.boot.module.business.cooperation.domain.entity;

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
 * 外协单据明细，只在业务服务内处理，输出前须裁剪业务字段与关联资料。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Getter
@Setter
@TableName("cooperation_line")
public class CooperationLine extends BaseEntity implements DetailColumn {
    /** 明细主键。 */
    @TableId
    public Long id;
    /** 所属外协单据。 */
    public Long documentId;
    /** 单内行序。 */
    @TableField(value = "biz_seq")
    public Integer seq;
    /** OUTPUT 表示产出或本次出入库，BOM 表示加工耗用。 */
    public String lineType;
    /** 仅样单转入的产出行记载原配码主键，不能用颜色尺码代替。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public Long sampleLineId;
    /** 转单时原样单配码行版本。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public Integer sampleLineVersion;
    /** 直接来源行。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long sourceLineId;
    /** 生产订单行。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long productionLineId;
    /** 物料加工产出引用生产订单冻结用料，手工开单和原料行不填写。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long sourceBomId;
    /** 单头制单内唯一匹配的生产行，由服务端推导。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long mpsLineId;
    /** 成品款号。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long styleId;
    /** 货品规格。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long skuId;
    /** 订单PO。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String po;
    /** 成品颜色。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String color;
    /** 成品尺码。 */
    @TableField(value = "biz_size", updateStrategy = FieldStrategy.ALWAYS)
    public String size;
    /** 面辅料。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long materialId;
    /** 物料规格。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String spec;
    /** 领料库存批次。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long stockId;
    /** 入库时选择的直属库位，未分配或历史记录可空。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long binId;
    /** 核销时与实耗分开登记，按原领料库存单位计量。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public BigDecimal lossQuantity;
    /** 本行数量，核销单表示实耗。 */
    public BigDecimal quantity;
    /** 入库实收匹数，按正整数登记，与件数分别保存。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long rollCount;
    /** 本行单价。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public BigDecimal price;
    /** 本行金额。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public BigDecimal amount;
    /** 按原料单位计算占用 -> 实耗加损耗，其余单据无损耗直接取原数量。 */
    public BigDecimal occupiedQuantity() {
        return lossQuantity == null ? quantity : quantity.add(lossQuantity);
    }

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
