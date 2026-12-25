package com.diluxue.diplus.boot.module.business.material.control.domain.bo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.business.material.control.constant.MaterialOverageControlEnums;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 物料超数控制 Excel 导入内部准备对象（仅用于校验器向事务保存服务传递已转换数据，不对外绑定）。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
public class MaterialOverageControlPreparedBO {

    /** 原始导入物理行号（用于并发冲突或异常提示定位）。 */
    private int rowNumber;

    /**
     * 控制主体编码：1 供应商、2 物料。
     *
     * @see MaterialOverageControlEnums.BillType
     */
    private Integer billType;

    /** 供应商 ID（0 表示不按供应商）。 */
    @SerializeAsString
    private Long providerId;

    /**
     * 物料维度编码：1 按物料、2 按物料分类。
     *
     * @see MaterialOverageControlEnums.MateType
     */
    private Integer mateType;

    /** 物料 ID（0 表示全物料兜底或按分类）。 */
    @SerializeAsString
    private Long materialId;

    /** 物料分类 ID（0 表示按物料或全物料兜底）。 */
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

    /** 最小数量（不包含，可空）。 */
    private BigDecimal minQty;

    /** 最大数量（包含，可空）。 */
    private BigDecimal maxQty;

    /**
     * 控制方式编码：1 物料数量、2 比例、3 订单数量。
     *
     * @see MaterialOverageControlEnums.ControlType
     */
    private Integer controlType;

    /** 超数率（%，仅比例/订单数量模式非空）。 */
    private BigDecimal overRate;

    /** 超数值（仅物料数量模式非空）。 */
    private BigDecimal overQty;

    /** 超数上限（可空表示不封顶，非空必须严格大于 0）。 */
    private BigDecimal overLimit;

    /** 备注。 */
    private String remark;
}
