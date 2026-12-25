package com.diluxue.diplus.boot.module.business.material.control.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.business.material.control.constant.MaterialOverageControlEnums;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 物料超数控制持久化实体，映射 {@code material_overage_control} 表。
 *
 * <p>承载供应商/物料双主体、按物料/按物料分类双维度下的阶梯数量区间 {@code (minQty, maxQty]}
 * 超数规则及单级审核状态，审计字段由 {@link BaseEntity} 统一承载。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("material_overage_control")
public class MaterialOverageControlEntity extends BaseEntity {

    /** 规则主键 ID（雪花主键）。 */
    @TableId
    @SerializeAsString
    private Long id;

    /**
     * 控制主体编码：1 供应商、2 物料。
     *
     * @see MaterialOverageControlEnums.BillType
     */
    private Integer billType;

    /** 供应商档案主键 ID（0 表示不按供应商）。 */
    @SerializeAsString
    private Long providerId;

    /**
     * 物料维度编码：1 按物料、2 按物料分类。
     *
     * @see MaterialOverageControlEnums.MateType
     */
    private Integer mateType;

    /** 面辅料档案主键 ID（0 表示全物料兜底或按分类维度）。 */
    @SerializeAsString
    private Long materialId;

    /** 物料分类主键 ID（0 表示按物料维度或全物料兜底）。 */
    @SerializeAsString
    private Long categoryId;

    /**
     * 单据类别编码（1–12）。
     *
     * @see MaterialOverageControlEnums.DataType
     */
    private Integer dataType;

    /**
     * 超数类型编码：1 按明细数量、2 按分类合计、3 按明细汇总。
     *
     * @see MaterialOverageControlEnums.SuperNumberType
     */
    private Integer superNumberType;

    /** 展示排序序号（非负整数）。 */
    private Integer sortOrder;

    /** 最小数量（不包含，空表示无下界）。 */
    private BigDecimal minQty;

    /** 最大数量（包含，空表示无上界）。 */
    private BigDecimal maxQty;

    /**
     * 控制方式编码：1 物料数量、2 比例、3 订单数量。
     *
     * @see MaterialOverageControlEnums.ControlType
     */
    private Integer controlType;

    /** 超数率（%，控制方式为比例/订单数量时填写）。 */
    private BigDecimal overRate;

    /** 超数值（控制方式为物料数量时填写）。 */
    private BigDecimal overQty;

    /** 超数上限（可空表示不封顶，非空必须严格大于 0）。 */
    private BigDecimal overLimit;

    /** 备注。 */
    private String remark;

    /**
     * 单级审核状态编码：0 待审核、1 已审核。
     *
     * @see MaterialOverageControlEnums.CheckState
     */
    private Integer checkState;

    /** 审核人用户主键 ID。 */
    @SerializeAsString
    private Long checkBy;

    /** 审核时间。 */
    private LocalDateTime checkTime;

    /** 乐观锁版本号。 */
    @Version
    private Integer version;

    /** 逻辑删除标志：0 有效、1 已删除。 */
    @TableLogic
    private Integer deleted;
}
