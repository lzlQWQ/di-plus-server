package com.diluxue.diplus.boot.module.business.sales.packaging.domain.entity;

import com.diluxue.diplus.boot.module.business.sales.packaging.constant.PackMethodEnum;
import com.diluxue.diplus.boot.module.business.sales.packaging.constant.BoxTypeEnum;
import com.diluxue.diplus.boot.module.business.sales.packaging.constant.BoxUnitEnum;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import java.math.BigDecimal;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

/**
 * 客户包装方案持久化记录。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@Setter
@TableName(value = "sales_packaging", autoResultMap = true)
public class PackagingEntity extends BaseEntity {
    /** 方案标识。 */
    @TableId
    private Long id;
    /** 新建或复制时统一发号。 */
    private String code;
    /** 方案独占材料快照，动态列按行键另外维护。 */
    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<Part> parts;

    /** 包装物每箱用量与计价依据，所属主记录管理版本。 */
    @Getter
    @Setter
    public static class Part {
        /** 方案内稳定行键。 */
        private Long id;
        /** 物料原档主键。 */
        private Long materialId;
        /** 保存时编码，禁止随来源改名覆盖。 */
        private String materialCode;
        /** 保存时物料名。 */
        private String materialName;
        /** 保存时采购单位。 */
        private Long unitId;
        /** 每箱物料用量。 */
        private BigDecimal usageQty;
        /** 当次引用的物料成本价。 */
        private BigDecimal unitPrice;
        /** 业务备注。 */
        private String lineRemark;
    }

    /** 方案名称。 */
    private String name;
    /** 客户。 */
    private Long customerId;
    /** 箱材供应商。 */
    private Long supplierId;
    /** 包装方式，见 {@link PackMethodEnum}。 */
    private Integer packMethod;
    /** 起始件数。 */
    private BigDecimal qtyStart;
    /** 截止件数。 */
    private BigDecimal qtyEnd;
    /** 短装率百分比。 */
    private BigDecimal lowLimit;
    /** 溢装率百分比。 */
    private BigDecimal upLimit;
    /** 每箱件数。 */
    private Integer capacity;
    /** 包材类型，见 {@link BoxTypeEnum}。 */
    private Integer boxType;
    /** 箱规单位，见 {@link BoxUnitEnum}。 */
    private String unit;
    /** 箱长。 */
    private BigDecimal length;
    /** 箱宽。 */
    private BigDecimal width;
    /** 箱高。 */
    private BigDecimal height;
    /** 基准单价。 */
    private BigDecimal basePrice;
    /** 箱价公式。 */
    private String formula;
    /** 包装说明。 */
    private String remark;
    /** 新方案停用，启用由专门权限控制。 */
    private Boolean disabledFlag;
    /** 方案和动态字段共用版本。 */
    @Version
    private Integer version;
    /** 逻辑删除。 */
    @TableLogic
    private Boolean deleted;
}
