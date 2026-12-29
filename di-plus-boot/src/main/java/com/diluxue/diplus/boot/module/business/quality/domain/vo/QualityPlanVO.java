package com.diluxue.diplus.boot.module.business.quality.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 检验方案、抽检档位及历史版本的授权投影。
 * @author Codex
 * @since 2026/12/28
 */
@Data
@FieldResource(value = "qualityPlan", name = "品质参数与抽检方案", purpose = FieldResource.Purpose.OUTPUT)
public class QualityPlanVO implements UserService.AuditRow, PageDesignService.Row {
    /** 近期记录仅展示时间与已授权动作。 */
    public record History(LocalDateTime time, String action) {}

    /** 方案版本主键。 */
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
    /** 方案名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "方案名称", editable = true, order = 1)
    private String name;
    /** 适用类型。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "适用类型", editable = true, order = 2)
    private String kind;
    /** 生效日。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生效日", editable = true, order = 3)
    private LocalDate effectiveDate;
    /** 适用客户。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "适用客户", editable = true, order = 4)
    @SerializeAsString
    private Long customerId;
    /** 适用客户名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "customerId")
    private String customerName;
    /** 适用品牌。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "适用品牌", editable = true, order = 19)
    @SerializeAsString
    private Long brandId;
    /** 适用品牌名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "brandId")
    private String brandName;
    /** 款号分类。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款号分类", editable = true, order = 20)
    @SerializeAsString
    private Long categoryId;
    /** 款号分类名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "categoryId")
    private String categoryName;
    /** 物料分类。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料分类", editable = true, order = 21)
    @SerializeAsString
    private Long materialCategoryId;
    /** 物料分类名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "materialCategoryId")
    private String materialCategoryName;
    /** 起始数量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "起始数量", editable = true, order = 22)
    @SerializeAsString
    private BigDecimal minQty;
    /** 截止数量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "截止数量", editable = true, order = 23)
    @SerializeAsString
    private BigDecimal maxQty;
    /** 建议检验方式。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "建议检验方式", editable = true, order = 24)
    private String inspectionMethod;
    /** 抽检率（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "抽检率（%）", editable = true, order = 25)
    @SerializeAsString
    private BigDecimal inspectionRate;
    /** 定额抽检数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "定额抽检数", editable = true, order = 26)
    @SerializeAsString
    private BigDecimal fixedQty;
    /** 疵点标准。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "疵点标准", editable = true, order = 27)
    private String flawStandard;
    /** 排序号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "排序号", editable = true, order = 28)
    private Integer sortOrder;
    /** 检验要求。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "检验要求", editable = true, order = 5)
    private String requirement;
    /** 色差容限。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "色差容限", editable = true, order = 6)
    @SerializeAsString
    private BigDecimal tolerance;
    /** 抽样水平。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "抽样水平", editable = true, order = 7)
    private String samplingLevel;
    /** 接收质量限。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "接收质量限", editable = true, order = 8)
    private String qualityLevel;
    /** 批量起点。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "批量起点", editable = true, order = 9)
    private Integer firstQty;
    /** 批量终点。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "批量终点", editable = true, order = 10)
    private Integer lastQty;
    /** 应抽数量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "应抽数量", editable = true, order = 11)
    private Integer sampleQty;
    /** 接收上限。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "接收上限", editable = true, order = 12)
    private Integer acceptLimit;
    /** 拒收下限。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "拒收下限", editable = true, order = 13)
    private Integer rejectLimit;
    /** 发布状态。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "发布状态", editable = false, order = 14)
    private Boolean published;
    /** 创建人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 15)
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long createBy;
    /** 创建人名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;
    /** 创建时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 16)
    private LocalDateTime createTime;
    /** 更新人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 17)
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long updateBy;
    /** 更新人名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;
    /** 更新时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 18)
    private LocalDateTime updateTime;

    /** 新增权限独立于修改草稿，发布另行授权。 */
    @FieldResource(value = "qualityPlanCreate", name = "品质参数与抽检方案·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Create {
        /** 方案名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "方案名称", editable = true, order = 1)
        private Boolean name;
        /** 适用类型。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "适用类型", editable = true, order = 2)
        private Boolean kind;
        /** 生效日。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生效日", editable = true, order = 3)
        private Boolean effectiveDate;
        /** 适用客户。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "适用客户", editable = true, order = 4)
        private Boolean customerId;
        /** 适用品牌。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "适用品牌", editable = true, order = 19)
        private Boolean brandId;
        /** 款号分类。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款号分类", editable = true, order = 20)
        private Boolean categoryId;
        /** 物料分类。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料分类", editable = true, order = 21)
        private Boolean materialCategoryId;
        /** 起始数量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "起始数量", editable = true, order = 22)
        private Boolean minQty;
        /** 截止数量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "截止数量", editable = true, order = 23)
        private Boolean maxQty;
        /** 建议检验方式。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "建议检验方式", editable = true, order = 24)
        private Boolean inspectionMethod;
        /** 抽检率（%）。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "抽检率（%）", editable = true, order = 25)
        private Boolean inspectionRate;
        /** 定额抽检数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "定额抽检数", editable = true, order = 26)
        private Boolean fixedQty;
        /** 疵点标准。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "疵点标准", editable = true, order = 27)
        private Boolean flawStandard;
        /** 排序号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "排序号", editable = true, order = 28)
        private Boolean sortOrder;
        /** 检验要求。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "检验要求", editable = true, order = 5)
        private Boolean requirement;
        /** 色差容限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "色差容限", editable = true, order = 6)
        private Boolean tolerance;
        /** 抽样水平。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "抽样水平", editable = true, order = 7)
        private Boolean samplingLevel;
        /** 接收质量限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "接收质量限", editable = true, order = 8)
        private Boolean qualityLevel;
        /** 批量起点。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "批量起点", editable = true, order = 9)
        private Boolean firstQty;
        /** 批量终点。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "批量终点", editable = true, order = 10)
        private Boolean lastQty;
        /** 应抽数量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "应抽数量", editable = true, order = 11)
        private Boolean sampleQty;
        /** 接收上限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "接收上限", editable = true, order = 12)
        private Boolean acceptLimit;
        /** 拒收下限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "拒收下限", editable = true, order = 13)
        private Boolean rejectLimit;
    }
}
