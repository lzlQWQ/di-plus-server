package com.diluxue.diplus.boot.module.business.sales.packaging.domain.vo;

import com.diluxue.diplus.boot.module.business.sales.packaging.constant.PackMethodEnum;
import com.diluxue.diplus.boot.module.business.sales.packaging.constant.BoxTypeEnum;
import com.diluxue.diplus.boot.module.business.sales.packaging.constant.BoxUnitEnum;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import lombok.Data;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDateTime;

/**
 * 客户包装方案列表、详情与订单试算结果。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@FieldResource(value = "salesPackaging", name = "客户包装与短溢", purpose = FieldResource.Purpose.OUTPUT)
public class PackagingVO implements PageDesignService.Row, UserService.AuditRow {
    /** 方案定位键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;
    /** 并发版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;
    /** 由页面设计逐键控制。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;
    /** 自动编码只读。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "方案编码", order = 300)
    private String code;
    /** 包装物组权限。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "包装物", editable = true, order = 310)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<Line> lines;
    /** 每箱包装物成本，未满足全部来源和金额权限时不返回。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "每箱包装物合计", order = 370)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal materialTotal;

    /** 单箱包装物，行级权限与来源在返回前另行核验。 */
    @Data
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldResource(value = "salesPackaging", name = "客户包装与短溢", purpose = FieldResource.Purpose.OUTPUT)
    public static class Line implements DetailColumn {
        /** 原行身份。 */
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        private Long id;
        /** 引用的面料或辅料。 */
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "包装物料", editable = true, order = 320)
        private Long materialId;
        /** 引用时编码。 */
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "materialId")
        private String materialCode;
        /** 引用时名称。 */
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "materialId")
        private String materialName;
        /** 采购单位沿用来源权限。 */
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "materialId")
        private Long unitId;
        /** 每箱用量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "每箱用量", editable = true, order = 330)
        private BigDecimal usageQty;
        /** 成本快照。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "包装物成本单价", order = 340)
        private BigDecimal unitPrice;
        /** 每箱该物料金额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "包装物金额", order = 350)
        private BigDecimal lineAmount;
        /** 包装物说明。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "包装物说明", editable = true, order = 360)
        private String lineRemark;
        /** 受独占行键和扩展权限控制的动态值。 */
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        private Map<String, List<String>> rowExtensions;
    }

    /** 方案名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "方案名称", editable = true, order = 10)
    private String name;
    /** 客户。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户", editable = true, order = 20)
    private Long customerId;
    /** 客户授权名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "customerId")
    private String customerName;
    /** 箱材供应商。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "箱材供应商", editable = true, order = 30)
    private Long supplierId;
    /** 箱材供应商授权名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "supplierId")
    private String supplierName;
    /** 包装方式，见 {@link PackMethodEnum}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "包装方式", editable = true, order = 40)
    private Integer packMethod;
    /** 起始件数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "起始件数", editable = true, order = 50)
    private BigDecimal qtyStart;
    /** 截止件数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "截止件数", editable = true, order = 60)
    private BigDecimal qtyEnd;
    /** 短装率百分比。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "短装率百分比", editable = true, order = 70)
    private BigDecimal lowLimit;
    /** 溢装率百分比。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "溢装率百分比", editable = true, order = 80)
    private BigDecimal upLimit;
    /** 每箱件数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "每箱件数", editable = true, order = 90)
    private Integer capacity;
    /** 包材类型，见 {@link BoxTypeEnum}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "包材类型", editable = true, order = 100)
    private Integer boxType;
    /** 箱规单位，见 {@link BoxUnitEnum}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "箱规单位", editable = true, order = 110)
    private String unit;
    /** 箱长。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "箱长", editable = true, order = 120)
    private BigDecimal length;
    /** 箱宽。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "箱宽", editable = true, order = 130)
    private BigDecimal width;
    /** 箱高。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "箱高", editable = true, order = 140)
    private BigDecimal height;
    /** 基准单价。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "基准单价", editable = true, order = 150)
    private BigDecimal basePrice;
    /** 箱价公式。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "箱价公式", editable = true, order = 160)
    private String formula;
    /** 包装说明。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "包装说明", editable = true, order = 170)
    private String remark;
    /** 每箱单价。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "每箱单价", editable = false, order = 180)
    private BigDecimal boxPrice;
    /** 订单件数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "订单件数", editable = false, order = 190)
    private BigDecimal orderQty;
    /** 最低件数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "最低件数", editable = false, order = 200)
    private BigDecimal minimumQty;
    /** 最高件数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "最高件数", editable = false, order = 210)
    private BigDecimal maximumQty;
    /** 装箱差量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "装箱差量", editable = false, order = 220)
    private BigDecimal difference;
    /** 用箱数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "用箱数", editable = false, order = 230)
    private BigDecimal boxCount;
    /** 箱材金额。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "箱材金额", editable = false, order = 240)
    private BigDecimal totalPrice;
    /** 停用。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "停用", editable = true, order = 250)
    private Boolean disabledFlag;
    /** 创建人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 260)
    private Long createBy;
    /** 创建人授权名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;
    /** 创建时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 270)
    private LocalDateTime createTime;
    /** 更新人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 280)
    private Long updateBy;
    /** 更新人授权名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;
    /** 更新时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 290)
    private LocalDateTime updateTime;

    /** 新增填写权限与后续修改权限分开登记。 */
    @Data
    @FieldResource(value = "salesPackagingCreate", name = "客户包装与短溢·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Create {
        /** 建档时填写包装物。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "包装物", editable = true, order = 310)
        private List<Line> lines;
        /** 建档时选择包装物原档。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "包装物料", editable = true, order = 320)
        @SerializeAsString
        private Long materialId;
        /** 建档时的逐箱用量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "每箱用量", editable = true, order = 330)
        private BigDecimal usageQty;
        /** 建档时的包装物说明。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "包装物说明", editable = true, order = 360)
        private String lineRemark;
        /** 方案名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "方案名称", editable = true, order = 10)
        private String name;
        /** 客户。 */
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户", editable = true, order = 20)
        private Long customerId;
        /** 箱材供应商。 */
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "箱材供应商", editable = true, order = 30)
        private Long supplierId;
        /** 包装方式，见 {@link PackMethodEnum}。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "包装方式", editable = true, order = 40)
        private Integer packMethod;
        /** 起始件数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "起始件数", editable = true, order = 50)
        private BigDecimal qtyStart;
        /** 截止件数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "截止件数", editable = true, order = 60)
        private BigDecimal qtyEnd;
        /** 短装率百分比。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "短装率百分比", editable = true, order = 70)
        private BigDecimal lowLimit;
        /** 溢装率百分比。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "溢装率百分比", editable = true, order = 80)
        private BigDecimal upLimit;
        /** 每箱件数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "每箱件数", editable = true, order = 90)
        private Integer capacity;
        /** 包材类型，见 {@link BoxTypeEnum}。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "包材类型", editable = true, order = 100)
        private Integer boxType;
        /** 箱规单位，见 {@link BoxUnitEnum}。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "箱规单位", editable = true, order = 110)
        private String unit;
        /** 箱长。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "箱长", editable = true, order = 120)
        private BigDecimal length;
        /** 箱宽。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "箱宽", editable = true, order = 130)
        private BigDecimal width;
        /** 箱高。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "箱高", editable = true, order = 140)
        private BigDecimal height;
        /** 基准单价。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "基准单价", editable = true, order = 150)
        private BigDecimal basePrice;
        /** 箱价公式。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "箱价公式", editable = true, order = 160)
        private String formula;
        /** 包装说明。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "包装说明", editable = true, order = 170)
        private String remark;
    }
}
