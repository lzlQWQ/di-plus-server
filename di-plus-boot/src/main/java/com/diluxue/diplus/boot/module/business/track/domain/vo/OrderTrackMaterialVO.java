package com.diluxue.diplus.boot.module.business.track.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import lombok.Data;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;

/**
 * 生产订单进度·齐料明细。数量均按可见来源计算，缺权不能按零处理。
 * @author DiPlus
 * @since 2026/12/28
 */
@Data
@FieldResource(value = "orderTrackMaterial", purpose = FieldResource.Purpose.OUTPUT, name = "生产订单进度·齐料明细")
public class OrderTrackMaterialVO {
    /** 订单用料与配码行组合标识。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private String id;

    /** 配码明细行主键，只供用料与同一订单配码行关联。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long productionLineId;

    /** 物料编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料编码", editable = false, order = 1)
    private String itemCode;

    /** 物料名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料名称", editable = false, order = 2)
    private String itemName;

    /** 规格。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格", editable = false, order = 3)
    private String spec;

    /** 颜色。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色", editable = false, order = 4)
    private String color;

    /** 计量单位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计量单位", editable = false, order = 5)
    private String unitName;

    /** 计划用量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计划用量", editable = false, order = 6)
    private String plannedQty;

    /** 已满足量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "已满足量", editable = false, order = 7)
    private String suppliedQty;

    /** 缺料数量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "缺料数量", editable = false, order = 8)
    private String shortageQty;

    /** 已齐料。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "已齐料", editable = false, order = 9)
    private Boolean ready;

    /** 按订单用料快照中的使用部位核对齐料。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "使用部位", editable = false, order = 10)
    private String usageName;

    /** 订单快照中每件用量，保留原计量单位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单件用量", editable = false, order = 11)
    private String singleQty;

    /** 当前落实用料按单耗可支持的完整件数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "可支持件数", editable = false, order = 12)
    private String availableSets;
}
