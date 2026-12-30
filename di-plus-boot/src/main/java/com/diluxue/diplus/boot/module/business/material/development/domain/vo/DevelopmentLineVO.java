package com.diluxue.diplus.boot.module.business.material.development.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.material.development.domain.entity.DevelopmentDecision;
import com.diluxue.diplus.boot.module.business.material.item.domain.bo.MaterialItemParts;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 待开发列表及开发单有权明细，正式档案另查来源权限。
 * @author Codex
 * @since 2026/12/30
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@FieldResource(value = "materialDevelopment", purpose = FieldResource.Purpose.OUTPUT)
public class DevelopmentLineVO implements DetailColumn {
    /** 待开发列表使用临时主键，开发详情使用开发明细主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;
    /** 当前记录并发版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;
    /** 已转单的临时档案标识。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "temporaryCode")
    private Long temporaryId;
    /** 临时档案原始版本。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "temporaryCode")
    private Integer temporaryVersion;
    /** 待开发编号，正式建档后仍可追溯。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "临时面料编号", order = 19)
    private String temporaryCode;
    /** 仅供临时面料资料页面判断是否已转单或缺少独立维护权。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "temporaryCode")
    private Boolean temporaryEditable;
    /** 临时面料品名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "materialItem", value = "name")
    private String name;
    /** 所选面料分类。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "materialItem", value = "categoryId")
    private Long categoryId;
    /** 采购单位。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "materialItem", value = "purchaseUnitId")
    private Long purchaseUnitId;
    /** 工艺单位。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "materialItem", value = "processUnitId")
    private Long processUnitId;
    /** 试制规格。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "materialItem", value = "specifications")
    private String spec;
    /** 材质成分。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "materialItem", value = "composition")
    private String composition;
    /** 克重，单位 g/㎡。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "materialItem", value = "gramWeight")
    private BigDecimal gramWeight;
    /** 幅宽，单位 cm。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "materialItem", value = "fabricWidth")
    private BigDecimal fabricWidth;
    /** 开发面料的有序颜色组合。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "materialItem", value = "colors")
    private List<MaterialItemParts.Color> colors;
    /** 用于价格审批的成本价。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "materialItem", value = "costPrice")
    private BigDecimal costPrice;
    /** 质量审批状态，见 {@link DevelopmentDecision}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "质量审批", editable = true, order = 20)
    private String qualityState;
    /** 是否存在可办理的质量动作，具体通过和驳回另核各自操作权。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "qualityState")
    private Boolean qualityAvailable;
    /** 质量驳回意见。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "qualityState")
    private String qualityReason;
    /** 质量审批人，批量核验员工可见性后展示。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "qualityState")
    private String qualityByName;
    /** 质量通过时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "qualityState")
    private LocalDateTime qualityTime;
    /** 颜色审批状态，见 {@link DevelopmentDecision}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色审批", editable = true, order = 21)
    private String colorState;
    /** 颜色驳回意见。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "colorState")
    private String colorReason;
    /** 颜色审批人，批量核验员工可见性后展示。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "colorState")
    private String colorByName;
    /** 颜色通过时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "colorState")
    private LocalDateTime colorTime;
    /** 价格审批状态，见 {@link DevelopmentDecision}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "价格审批", editable = true, order = 22)
    private String priceState;
    /** 价格驳回意见。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "priceState")
    private String priceReason;
    /** 价格审批人，批量核验员工可见性后展示。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "priceState")
    private String priceByName;
    /** 价格通过时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "priceState")
    private LocalDateTime priceTime;
    /** 是否已正式建档。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "正式建档状态", order = 23)
    private Boolean archived;
    /** 已授权的建档提示，不返回触发禁用的隐藏字段或原因。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "archived")
    private Boolean archiveAvailable;
    /** 建档结果，来源范围复核通过后才提供。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "materialId")
    private Long materialId;
    /** 正式面料现行编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "materialId")
    private String materialCode;
    /** 正式面料现行名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "materialId")
    private String materialName;
    /** 按原行标识读取的授权动态字段。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String, List<String>> rowExtensions;
}
