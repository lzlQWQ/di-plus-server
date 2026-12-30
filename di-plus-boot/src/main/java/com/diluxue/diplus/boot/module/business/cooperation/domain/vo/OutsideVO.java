package com.diluxue.diplus.boot.module.business.cooperation.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.reportnote.service.ReportNotes;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.Map;
import lombok.Getter;

/**
 * 在外库存按领料行展示。实际库存单位和人员、动态值都取自已授权的来源，数量按精确文本传输。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Getter
@JsonInclude(JsonInclude.Include.NON_NULL)
@FieldResource(value = "cooperationOutside", name = "外协在外库存台账", purpose = FieldResource.Purpose.OUTPUT,
        plain = {"id", "documentId", "extensions"})
public class OutsideVO {
    /** 扩展备注继承领料行范围，动态列由统一服务按当前查看权裁剪。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public ReportNotes.Value note;

    /** 领料行主键，作为退料、核销和流水的共同定位键。 */
    public String id;
    /** 所属领料单主键，只有已验证的来源才能进入台账。 */
    public String documentId;
    /** 领料单号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "领料单号", editable = false, order = 1)
    public String number;
    /** 领料类型。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "领料类型", editable = false, order = 2)
    public String kind;
    /** 领料日期。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "领料日期", editable = false, order = 3)
    public String date;
    /** 加工单号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加工单号", editable = false, order = 4)
    public String sourceNumber;
    /** 已获准查看的原加工单引用，仅管理端按领料类型读取相应工单资料。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "sourceNumber")
    @Schema(hidden = true)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public String sourceId;
    /** 加工厂。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加工厂", editable = false, order = 5)
    public String factoryName;
    /** 加工厂档案引用，随加工厂授权裁剪。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "factoryName")
    @Schema(hidden = true)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public String factoryId;
    /** 原发料仓。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原发料仓", editable = false, order = 6)
    public String warehouseName;
    /** 原发料仓引用，随仓库名称授权裁剪。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "warehouseName")
    @Schema(hidden = true)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public String warehouseId;
    /** 物料编码与名称。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料编码与名称", editable = false, order = 7)
    public String materialName;
    /** 面辅料档案引用，需同时获准查看领料类型和物料。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "materialName")
    @Schema(hidden = true)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public String materialId;
    /** 领料规格。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "领料规格", editable = false, order = 8)
    public String spec;
    /** 原批号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原批号", editable = false, order = 9)
    public String batch;
    /** 采购入库批次引用，内部加工或盘点批次不提供。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "batch")
    @Schema(hidden = true)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public String inboundId;
    /** 库存单位。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "库存单位", editable = false, order = 10)
    public String unit;
    /** 过账净领料量。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "过账净领料量", editable = false, order = 11)
    public String quantity;
    /** 累计退料量。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "累计退料量", editable = false, order = 12)
    public String returned;
    /** 累计实耗量。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "累计实耗量", editable = false, order = 13)
    public String consumed;
    /** 累计损耗量。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "累计损耗量", editable = false, order = 14)
    public String lossQuantity;
    /** 在外余额。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "在外余额", editable = false, order = 15)
    public String balance;
    /** 待过账占用量。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "待过账占用量", editable = false, order = 16)
    public String reserved;
    /** 可退可核销量。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "可退可核销量", editable = false, order = 17)
    public String available;
    /** 仅在指定一种领料类型时按该来源的动态字段授权批量投影。 */
    public Map<String, List<String>> extensions;

    /** 服务端已按来源和仓库筛选后的领料行分页。 */
    public record Page(List<OutsideVO> list, long total) {}

    /** 已按原领料行复核访问权限的过账记录。 */
    public record Events(List<Event> list, long total) {}

    /** 在外变动历史与当前领料行维度异构。原单号、损耗量沿用列表授权。 */
    @Getter
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldResource(value = "cooperationOutside", purpose = FieldResource.Purpose.OUTPUT, plain = "id")
    public static class Event {
        /** 不可变流水主键。 */
        public String id;
        /** 实际过账时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实际过账时间", editable = false, order = 21)
        public String eventTime;
        /** 流水动作。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "流水动作", editable = false, order = 22)
        public String actionName;
        /** 关联业务单号。 */
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        public String number;
        /** 已经原单范围和单号权限校验的关联单据，仅用于管理端读取业务资料。 */
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "number")
        @Schema(hidden = true)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        public String documentId;
        /** 实际关联单据种类，动作或领料类型不可见时不提供。 */
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "kind")
        @Schema(hidden = true)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        public String documentKind;
        /** 在外变动数量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "在外变动数量", editable = false, order = 24)
        public String delta;
        /** 本次损耗量。 */
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        public String lossQuantity;
        /** 变动后在外余额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "变动后在外余额", editable = false, order = 26)
        public String runningBalance;
    }
}
