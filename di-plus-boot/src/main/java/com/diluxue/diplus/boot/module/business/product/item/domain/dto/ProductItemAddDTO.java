package com.diluxue.diplus.boot.module.business.product.item.domain.dto;

import java.util.Map;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.validator.enumeration.CheckEnum;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.product.item.constant.ProductProductionTypeEnum;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import lombok.Data;

/**
 * 款号主档新增及明细。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Data
@FieldResource(value = "productItem", purpose = FieldResource.Purpose.CREATE)
public class ProductItemAddDTO {
    /** 扩展容器由页面服务按动态定义逐键裁剪与校验，禁止记录原值。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String,List<String>> extensions;


    /** 建档时所选的入口。仅有设计款范围时默认设计款，具有正式款范围时默认正式款。同码恢复保持原阶段。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Boolean initialDesignFlag;

    /** 款号。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 64)
    private String code;

    /** 款名。保留新增字段授权，由服务在公司自动命名策略执行后检查必填。 */
    @FieldProperty(requiredOnCreate = true)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 160)
    private String name;

    /** 英文名。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 200)
    private String nameEn;

    /** 繁体中文名。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 200)
    private String nameTw;

    /** 越南语名。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 200)
    private String nameVi;

    /** 日文名。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 200)
    private String nameJa;

    /** 套装标记。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean setFlag;

    /** 品牌分规格标记。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean splitBrandFlag;

    /** 款号分类 ID。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Positive
    @SerializeAsString
    private Long categoryId;

    /** 款式风格 ID。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Positive
    @SerializeAsString
    private Long styleId;

    /** 设计款号。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 64)
    private String designNo;

    /** 设计师。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 100)
    private String designer;

    /** 设计说明。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 1000)
    private String designDescription;

    /** 计量单位字典项 ID。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Positive
    @SerializeAsString
    private Long unitId;

    /** 产品年份。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @PositiveOrZero
    @Max(value = 65535)
    private Integer productYear;

    /** 季节字典项 ID。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Positive
    @SerializeAsString
    private Long seasonId;

    /** 系列字典项 ID。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Positive
    @SerializeAsString
    private Long seriesId;

    /** 波段字典项 ID。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Positive
    @SerializeAsString
    private Long waveId;

    /** 适用性别字典项 ID。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Positive
    @SerializeAsString
    private Long genderId;

    /** 主题。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 100)
    private String theme;

    /** 样衣阶段字典项 ID。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Positive
    @SerializeAsString
    private Long sampleStageId;

    /** 选用的尺码组 ID。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Positive
    @SerializeAsString
    private Long sizeGroupId;

    /** 生产类型，见 {@link ProductProductionTypeEnum}。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @CheckEnum(value = ProductProductionTypeEnum.class, message = "类型不合法")
    private Integer productionType;

    /** 工艺师员工 ID。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Positive
    @SerializeAsString
    private Long technologistId;

    /** 排版师员工 ID。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Positive
    @SerializeAsString
    private Long markerMakerId;

    /** 打版师员工 ID。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Positive
    @SerializeAsString
    private Long patternMakerId;

    /** 绘图师员工 ID。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Positive
    @SerializeAsString
    private Long draftsmanId;

    /** 生产工时（分钟/计量单位）。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @PositiveOrZero
    @Digits(integer = 14, fraction = 4)
    private BigDecimal productionMinutes;

    /** 面料系列字典项 ID。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Positive
    @SerializeAsString
    private Long fabricSeriesId;

    /** 成分说明 1。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 500)
    private String composition1;

    /** 成分说明 2。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 500)
    private String composition2;

    /** 成分说明 3。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 500)
    private String composition3;

    /** 洗涤说明。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 500)
    private String washing;

    /** 执行标准。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 200)
    private String executionStandard;

    /** 安全类别。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 100)
    private String safetyCategory;

    /** 款号说明。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 2000)
    private String description;

    /** 参考链接。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 1000)
    private String referenceUrl;

    /** 备注。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 1000)
    private String remark;

    /** 吊牌价（元）。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @PositiveOrZero
    @Digits(integer = 14, fraction = 4)
    private BigDecimal tagPrice;

    /** 出货价（元）。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @PositiveOrZero
    @Digits(integer = 14, fraction = 4)
    private BigDecimal outPrice;

    /** 成本价（元）。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @PositiveOrZero
    @Digits(integer = 14, fraction = 4)
    private BigDecimal costPrice;

    /** 指定加工单价（元）。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @PositiveOrZero
    @Digits(integer = 14, fraction = 4)
    private BigDecimal processingPrice;

    /** 开发核价（元，手填）。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @PositiveOrZero
    @Digits(integer = 14, fraction = 4)
    private BigDecimal developmentPrice;

    /** 大货核价（元，手填）。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @PositiveOrZero
    @Digits(integer = 14, fraction = 4)
    private BigDecimal bulkPrice;

    /** 款号体积。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @PositiveOrZero @Digits(integer = 14, fraction = 4)
    private BigDecimal volume;

    /** 款号面辅料明细，省略保留，空列表清空。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Valid
    @jakarta.validation.constraints.Size(max = 200)
    private List<@NotNull ProductMaterialDTO> materials;

    /** 指定加工厂明细，省略保留，空列表清空。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Valid
    @jakarta.validation.constraints.Size(max = 200)
    private List<@NotNull ProductItemFactoryUpdateDTO> factories;

    /** 款号客户明细，省略保留，空列表清空。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Valid
    @Size(max = 200)
    private List<@NotNull ProductItemCustomerUpdateDTO> customers;

    /** 款号品牌明细。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Valid
    private List<@NotNull ProductItemBrandUpdateDTO> brands;

    /** 款色明细。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Valid
    private List<@NotNull ProductItemColorUpdateDTO> colors;

    /** 款码明细。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Valid
    private List<@NotNull ProductItemSizeUpdateDTO> sizes;

    /** 款号图片明细。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Valid
    private List<@NotNull ProductItemImageUpdateDTO> images;

    /** 套装组成明细。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Valid
    private List<@NotNull ProductSetPartUpdateDTO> parts;
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Valid
    @jakarta.validation.constraints.Size(max = 500)
    private List<ProductTechDTO.@NotNull Measurement> measurements;

    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Valid
    @jakarta.validation.constraints.Size(max = 500)
    private List<ProductTechDTO.@NotNull Craft> crafts;

    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Valid
    @jakarta.validation.constraints.Size(max = 500)
    private List<ProductTechDTO.@NotNull Operation> operations;

    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Valid
    @jakarta.validation.constraints.Size(max = 20)
    private List<@NotNull String> attachments;
}
