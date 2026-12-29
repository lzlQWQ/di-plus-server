package com.diluxue.diplus.boot.module.business.quality.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.diluxue.diplus.boot.module.business.quality.constant.PhysicalType;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 检验项目与工艺不良，关联名称按同源权限投影。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "qualityCriterion", name = "检验项目与工艺不良", purpose = FieldResource.Purpose.OUTPUT)
public class QualityCriterionVO implements UserService.AuditRow, PageDesignService.Row {
    /** 近期记录仅展示时间与已授权动作。 */
    public record History(LocalDateTime time, String action) {}

    /** 参数主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;
    /** 乐观锁。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;
    /** 按页面设计独立授权。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String, List<String>> extensions = Map.of();
    /** 类型。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "类型", editable = false, order = 1)
    private String kind;
    /** 所属上级。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "所属上级", editable = true, order = 2)
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long parentId;
    /** 所属上级名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "parentId")
    private String parentName;
    /** 其他上级，保留选取顺序。 */
    @SerializeElementsAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "其他上级", editable = true, order = 16)
    private List<Long> extraParentIds;
    /** 受控上级名称，与其他上级标识逐项对应。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "extraParentIds")
    private List<String> extraParentNames;
    /** 名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "名称", editable = true, order = 3)
    private String name;
    /** 英文名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "英文名称", editable = true, order = 4)
    private String nameEn;
    /** 顺序。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "顺序", editable = true, order = 5)
    private Integer sortOrder;
    /** 合格级别。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合格级别", editable = true, order = 6)
    private Boolean accepted;
    /** 默认物测类别，见 {@link PhysicalType}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "默认物测类别", editable = true, order = 13)
    private String physicalType;
    /** 物测下限，含端点。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物测下限", editable = true, order = 14)
    @SerializeAsString
    private BigDecimal physicalMin;
    /** 物测上限，含端点。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物测上限", editable = true, order = 15)
    @SerializeAsString
    private BigDecimal physicalMax;
    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 7)
    private String remark;
    /** 停用。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "停用", editable = true, order = 8)
    private Boolean disabledFlag;
    /** 创建人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 9)
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long createBy;
    /** 创建人名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;
    /** 创建时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 10)
    private LocalDateTime createTime;
    /** 更新人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 11)
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long updateBy;
    /** 更新人名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;
    /** 更新时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 12)
    private LocalDateTime updateTime;

    /** 各可填写字段单独授予新增权限。 */
    @FieldResource(value = "qualityCriterionCreate", name = "检验项目与工艺不良·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Create {
        /** 类型。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "类型", editable = true, order = 1)
        private Boolean kind;
        /** 所属上级。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "所属上级", editable = true, order = 2)
        private Boolean parentId;
        /** 其他上级新增权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "其他上级", editable = true, order = 11)
        private Boolean extraParentIds;
        /** 名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "名称", editable = true, order = 3)
        private Boolean name;
        /** 英文名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "英文名称", editable = true, order = 4)
        private Boolean nameEn;
        /** 顺序。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "顺序", editable = true, order = 5)
        private Boolean sortOrder;
        /** 合格级别。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合格级别", editable = true, order = 6)
        private Boolean accepted;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 7)
        private Boolean remark;
        /** 默认物测类别新增权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "默认物测类别", editable = true, order = 8)
        private Boolean physicalType;
        /** 物测下限新增权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物测下限", editable = true, order = 9)
        private Boolean physicalMin;
        /** 物测上限新增权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物测上限", editable = true, order = 10)
        private Boolean physicalMax;
    }
}
