package com.diluxue.diplus.boot.module.business.mps.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDateTime;

/**
 * 制单样衣账，编号和关联显示名在复核当前来源范围后输出。
 * @author Codex
 * @since 2026/12/31
 */
@Getter
@Setter
@JsonInclude(JsonInclude.Include.NON_NULL)
@FieldResource(value = "mpsSample", name = "制单样衣账", purpose = FieldResource.Purpose.OUTPUT)
public class MpsSampleVO implements PageDesignService.Row {
    /** 台账主键。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long id;
    /** 并发版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer version;
    /** 单号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 1)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String number;
    /** 借还类型。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "借还类型", editable = false, order = 2)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String kind;
    /** 状态。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 3)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String status;
    /** 业务日期。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 4)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDate date;
    /** 用途。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "用途", editable = true, order = 5)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String purpose;
    /** 送检类型。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "送检类型", editable = true, order = 6)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String inspection;
    /** 借还人员。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "借还人员", editable = true, order = 7)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long employeeId;
    /** 借还人员显示名，继承关联键授权。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "employeeId")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String employeeName;
    /** 仓库。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "仓库", editable = true, order = 8)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long warehouseId;
    /** 仓库显示名，继承关联键授权。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "warehouseId")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String warehouseName;
    /** 成品批次。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成品批次", editable = true, order = 9)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long lotId;
    /** 成品批次显示名，继承关联键授权。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "lotId")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String lotName;
    /** 生产制单。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产制单", editable = false, order = 10)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long mpsLineId;
    /** 生产制单显示名，继承关联键授权。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "mpsLineId")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String mpsLineName;
    /** 款号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款号", editable = false, order = 11)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long styleId;
    /** 款号显示名，继承关联键授权。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "styleId")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String styleName;
    /** 规格。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格", editable = false, order = 12)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long skuId;
    /** 规格显示名，继承关联键授权。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "skuId")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String skuName;
    /** 库位。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "库位", editable = false, order = 13)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long binId;
    /** 库位显示名，继承关联键授权。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "binId")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String binName;
    /** PO。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "PO", editable = false, order = 14)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String po;
    /** 颜色。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色", editable = false, order = 15)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String color;
    /** 尺码。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺码", editable = false, order = 16)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String size;
    /** 件数。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "件数", editable = true, order = 17)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private BigDecimal quantity;
    /** 已归还件数。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "已归还件数", editable = false, order = 18)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private BigDecimal returnedQuantity;
    /** 未归还件数。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "未归还件数", editable = false, order = 19)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private BigDecimal remainingQuantity;
    /** 原借出单。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原借出单", editable = false, order = 20)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long sourceId;
    /** 原借出单显示名，继承关联键授权。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "sourceId")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String sourceName;
    /** 联动库存单。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "联动库存单", editable = false, order = 21)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long stockId;
    /** 联动库存单显示名，继承关联键授权。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "stockId")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String stockName;
    /** 备注。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 22)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String remark;
    /** 创建时间。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 23)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDateTime createTime;
    /** 更新时间。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 24)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDateTime updateTime;
    /** 单据动态字段。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;

    /** 借出和归还各自按来源动作检查必填，新增授权不继承修改权。 */
    @FieldResource(value = "mpsSampleCreate", name = "制单样衣账·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Create {
        /** 业务日期。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 1)
        private Boolean date;
        /** 用途。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "用途", editable = true, order = 2)
        private Boolean purpose;
        /** 送检类型。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "送检类型", editable = true, order = 3)
        private Boolean inspection;
        /** 借还人员。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "借还人员", editable = true, order = 4)
        private Boolean employeeId;
        /** 仓库。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "仓库", editable = true, order = 5)
        private Boolean warehouseId;
        /** 成品批次。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成品批次", editable = true, order = 6)
        private Boolean lotId;
        /** 件数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "件数", editable = true, order = 7)
        private Boolean quantity;
        /** 原借出单。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原借出单", editable = true, order = 8)
        private Boolean sourceId;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 9)
        private Boolean remark;
    }

    /** 批次浏览只含经制单、库存及本页授权的成品信息，数量沿用台账可用量。 */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Lot(@SerializeAsString Long value, String label, String lotName,
                      @SerializeAsString Long mpsLineId, String mpsLineName,
                      @SerializeAsString Long styleId, String styleName, @SerializeAsString Long skuId, String skuName,
                      @SerializeAsString Long binId, String binName, String color, String size, String po,
                      @SerializeAsString BigDecimal available, @SerializeAsString Long warehouseId, String warehouseName) {}
}
