package com.diluxue.diplus.boot.module.business.stock.packing.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.Getter;
import lombok.Setter;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 成品箱贴，按来源锁与计划版本串行变更。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@Setter
@TableName("stock_packing_box")
public class PackingBoxEntity extends BaseEntity implements DetailColumn {
    /** 主键。 */
    @TableId
    public Long id;
    /** 装箱计划。 */
    public Long planId;
    /** 箱贴条码。 */
    public String boxCode;
    /** 封箱状态。 */
    public String boxStatus;
    /** 实称毛重公斤。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public BigDecimal weight;
    /** 已开箱次数。 */
    public Integer openCount;
    /** 乐观锁版本。 */
    @Version
    public Integer version;
    /** 每箱独立存储的企业扩展列。 */
    @TableField(exist = false)
    public Map<String, List<String>> rowExtensions;
}
