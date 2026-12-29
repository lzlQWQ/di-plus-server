package com.diluxue.diplus.boot.module.business.order.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import lombok.Data;

/** 仅按生产订单范围输出用料计划。 */
@Data
@FieldResource(value = "materialPlanLine", purpose = FieldResource.Purpose.OUTPUT, name = "订单物料计划明细")
public class MaterialPlanLineVO {
    /** 本配码行的已审送货赠量，随送货和采购来源权限实时重算。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "已审送货赠量", editable = false, order = 223)
    @SerializeAsString
    private BigDecimal deliveryGiftQty;

    /** 冻结用料与配码行的审核状态。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "用料行已审核", editable = false, order = 219)
    private Boolean approved;

    /** 备料确认独立于审核。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "已确认备料", editable = false, order = 220)
    private Boolean confirmed;

    /** 来自本单冻结 BOM。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料来源", editable = false, order = 221)
    private String mateSource;

    /** 备料不等于已确认。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "是否备料", editable = false, order = 222)
    private Boolean spareFlag;

    /** 待采购余料已由采购审核结案。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "采购余料已结案", editable = false, order = 218)
    private Boolean purchaseClosed;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    private Long sourceOrderId;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer sourceOrderVersion;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    private Long sourceBomId;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private List<String> sourceLineIds;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产单号", editable = false, order = 5)
    private String sourceOrderNo;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款号", editable = false, order = 6)
    private String styleCode;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "PO", editable = false, order = 7)
    private String po;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款色", editable = false, order = 8)
    private String orderColor;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款色号", editable = false, order = 9)
    private String orderColorCode;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款码", editable = false, order = 10)
    private String orderSize;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "订单数", editable = false, order = 11)
    private BigDecimal orderQty;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料", editable = false, order = 12)
    @SerializeAsString
    private Long itemId;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料编码", editable = false, order = 13)
    private String itemCode;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料名称", editable = false, order = 14)
    private String itemName;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "面辅类型", editable = false, order = 15)
    private Boolean accessoryFlag;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格", editable = false, order = 16)
    private String spec;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料色号", editable = false, order = 17)
    private String colorCode;

    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料颜色", editable = false, order = 30)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String color;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "用量单位", editable = false, order = 18)
    private String unitName;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单耗", editable = false, order = 19)
    private BigDecimal singleQty;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "损耗率", editable = false, order = 20)
    private BigDecimal lossRate;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "部位", editable = false, order = 21)
    private String usageName;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "毛需求", editable = false, order = 22)
    private BigDecimal plannedQty;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "待转申购", editable = false, order = 23)
    private BigDecimal pendingQty;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "采购占用", editable = false, order = 24)
    private BigDecimal purchasedQty;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "剩余需求", editable = false, order = 25)
    private BigDecimal remainingQty;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "库存及在途抵扣", editable = false, order = 26)
    private BigDecimal offsetQty;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "净领料", editable = false, order = 27)
    private BigDecimal issuedQty;
}
