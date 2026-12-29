package com.diluxue.diplus.boot.module.business.quality.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * 草稿补丁保留未提交字段的原值，显式清空与普通写入接受同样的逐字段鉴权。
 * @author Codex
 * @since 2026/12/28
 */
public class QualityPlanDTO {
    /** AQL 件数只接收整数及整数文本，避免小数在校验前被截断。 */
    public static final class Pieces extends JsonDeserializer<Integer> {
        /** 业务上限与正负性由各列约束分别校验。 */
        @Override
        public Integer deserialize(JsonParser parser, DeserializationContext context) throws IOException {
            if (parser.hasToken(JsonToken.VALUE_NUMBER_INT)) return parser.getIntValue();
            if (parser.hasToken(JsonToken.VALUE_STRING) && parser.getText().matches("[0-9]{1,8}")) {
                return Integer.valueOf(parser.getText());
            }
            return context.reportInputMismatch(Integer.class, "抽检档位数量必须是整数");
        }
    }

    /** 修改时提交方案主键。 */
    @Getter @Setter @Positive
    @SerializeAsString
    private Long id;
    /** 修改时提交原版本。 */
    @Getter @Setter @PositiveOrZero
    private Integer version;
    /** 动态字段由页面设计统一校验。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter @Setter @Size(max = 200)
    private Map<String, List<String>> extensions;
    /** 内部绑定标记，不接受请求覆盖。 */
    @JsonIgnore
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private final Set<String> supplied = new HashSet<>();

    /** 仅提供不可变的已提交属性名。 */
    public Set<String> supplied() {
        return Set.copyOf(supplied);
    }

    /** 方案名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter @Size(max = 80)
    private String name;

    /** 记录方案名称已提交。 */
    public void setName(String value) {
        supplied.add("name");
        name = value;
    }

    /** 适用类型。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter @Pattern(regexp = "FABRIC|ACCESSORY|FINISHED|AQL")
    private String kind;

    /** 记录适用类型已提交。 */
    public void setKind(String value) {
        supplied.add("kind");
        kind = value;
    }

    /** 生效日。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter
    private LocalDate effectiveDate;

    /** 记录生效日已提交。 */
    public void setEffectiveDate(LocalDate value) {
        supplied.add("effectiveDate");
        effectiveDate = value;
    }

    /** 适用客户。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter @Positive
    @SerializeAsString
    private Long customerId;

    /** 记录适用客户已提交。 */
    public void setCustomerId(Long value) {
        supplied.add("customerId");
        customerId = value;
    }

    /** 适用品牌。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter @Positive
    @SerializeAsString
    private Long brandId;

    /** 记录适用品牌已提交。 */
    public void setBrandId(Long value) {
        supplied.add("brandId");
        brandId = value;
    }

    /** 款号分类。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter @Positive
    @SerializeAsString
    private Long categoryId;

    /** 记录款号分类已提交。 */
    public void setCategoryId(Long value) {
        supplied.add("categoryId");
        categoryId = value;
    }

    /** 物料分类。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter @Positive
    @SerializeAsString
    private Long materialCategoryId;

    /** 记录物料分类已提交。 */
    public void setMaterialCategoryId(Long value) {
        supplied.add("materialCategoryId");
        materialCategoryId = value;
    }

    /** 起始数量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter @PositiveOrZero @Digits(integer = 10, fraction = 6)
    @SerializeAsString
    private BigDecimal minQty;

    /** 记录起始数量已提交。 */
    public void setMinQty(BigDecimal value) {
        supplied.add("minQty");
        minQty = value;
    }

    /** 截止数量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter @Positive @Digits(integer = 10, fraction = 6)
    @SerializeAsString
    private BigDecimal maxQty;

    /** 记录截止数量已提交。 */
    public void setMaxQty(BigDecimal value) {
        supplied.add("maxQty");
        maxQty = value;
    }

    /** 建议检验方式。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter @Pattern(regexp = "FULL|RATE|FIXED|AQL")
    private String inspectionMethod;

    /** 记录建议检验方式已提交。 */
    public void setInspectionMethod(String value) {
        supplied.add("inspectionMethod");
        inspectionMethod = value;
    }

    /** 抽检率（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter @Positive @DecimalMax("100") @Digits(integer = 3, fraction = 4)
    @SerializeAsString
    private BigDecimal inspectionRate;

    /** 记录抽检率（%）已提交。 */
    public void setInspectionRate(BigDecimal value) {
        supplied.add("inspectionRate");
        inspectionRate = value;
    }

    /** 定额抽检数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter @Positive @Digits(integer = 10, fraction = 6)
    @SerializeAsString
    private BigDecimal fixedQty;

    /** 记录定额抽检数已提交。 */
    public void setFixedQty(BigDecimal value) {
        supplied.add("fixedQty");
        fixedQty = value;
    }

    /** 疵点标准。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter @Size(max = 100)
    private String flawStandard;

    /** 记录疵点标准已提交。 */
    public void setFlawStandard(String value) {
        supplied.add("flawStandard");
        flawStandard = value;
    }

    /** 排序号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter @Positive @Max(99999999)
    private Integer sortOrder;

    /** 记录排序号已提交。 */
    public void setSortOrder(Integer value) {
        supplied.add("sortOrder");
        sortOrder = value;
    }

    /** 检验要求。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter @Size(max = 500)
    private String requirement;

    /** 记录检验要求已提交。 */
    public void setRequirement(String value) {
        supplied.add("requirement");
        requirement = value;
    }

    /** 色差容限。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter @PositiveOrZero @Digits(integer = 8, fraction = 6)
    private BigDecimal tolerance;

    /** 记录色差容限已提交。 */
    public void setTolerance(BigDecimal value) {
        supplied.add("tolerance");
        tolerance = value;
    }

    /** 抽样水平。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter @Pattern(regexp = "I|II|III")
    private String samplingLevel;

    /** 记录抽样水平已提交。 */
    public void setSamplingLevel(String value) {
        supplied.add("samplingLevel");
        samplingLevel = value;
    }

    /** 接收质量限。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter @Pattern(regexp = "1[.]0|1[.]5|2[.]5|4[.]0|6[.]5|10")
    private String qualityLevel;

    /** 记录接收质量限已提交。 */
    public void setQualityLevel(String value) {
        supplied.add("qualityLevel");
        qualityLevel = value;
    }

    /** 批量起点。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter @Min(2) @Max(99999999)
    @JsonDeserialize(using = Pieces.class)
    private Integer firstQty;

    /** 记录批量起点已提交。 */
    public void setFirstQty(Integer value) {
        supplied.add("firstQty");
        firstQty = value;
    }

    /** 批量终点。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter @Min(2) @Max(99999999)
    @JsonDeserialize(using = Pieces.class)
    private Integer lastQty;

    /** 记录批量终点已提交。 */
    public void setLastQty(Integer value) {
        supplied.add("lastQty");
        lastQty = value;
    }

    /** 应抽数量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter @Positive @Max(99999999)
    @JsonDeserialize(using = Pieces.class)
    private Integer sampleQty;

    /** 记录应抽数量已提交。 */
    public void setSampleQty(Integer value) {
        supplied.add("sampleQty");
        sampleQty = value;
    }

    /** 接收上限。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter @PositiveOrZero @Max(99999998)
    @JsonDeserialize(using = Pieces.class)
    private Integer acceptLimit;

    /** 记录接收上限已提交。 */
    public void setAcceptLimit(Integer value) {
        supplied.add("acceptLimit");
        acceptLimit = value;
    }

    /** 拒收下限。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter @Positive @Max(99999999)
    @JsonDeserialize(using = Pieces.class)
    private Integer rejectLimit;

    /** 记录拒收下限已提交。 */
    public void setRejectLimit(Integer value) {
        supplied.add("rejectLimit");
        rejectLimit = value;
    }

    /** 单独发布动作不能夹带可编辑字段。 */
    public record Publish(@NotNull @Positive @SerializeAsString Long id, @NotNull @PositiveOrZero Integer version) {}

    /** 按选定已发布版本批量复制，目标客户、生效日期由操作人指定。 */
    public record Copies(@AuditField(policy = AuditFieldPolicy.IGNORE) @NotEmpty @Size(max = 50)
                         List<@Valid @NotNull Publish> rows,
                         @AuditField(policy = AuditFieldPolicy.IGNORE) @Positive @NotNull @SerializeAsString Long customerId,
                         @AuditField(policy = AuditFieldPolicy.IGNORE) @NotNull LocalDate effectiveDate) {}

    /** 匹配日为单据送检日。 */
    public record Match(@AuditField(policy = AuditFieldPolicy.IGNORE)
                        @NotBlank @Pattern(regexp = "FABRIC|ACCESSORY|FINISHED") String kind,
                        @AuditField(policy = AuditFieldPolicy.IGNORE) @Positive @SerializeAsString Long customerId,
                        @AuditField(policy = AuditFieldPolicy.IGNORE) @Positive @SerializeAsString Long brandId,
                        @AuditField(policy = AuditFieldPolicy.IGNORE) @Positive @SerializeAsString Long categoryId,
                        @AuditField(policy = AuditFieldPolicy.IGNORE)
                        @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inspectionDate,
                        @AuditField(policy = AuditFieldPolicy.IGNORE) @Positive @SerializeAsString Long materialId,
                        @AuditField(policy = AuditFieldPolicy.IGNORE) @Positive @SerializeAsString Long materialCategoryId,
                        @AuditField(policy = AuditFieldPolicy.IGNORE) @Positive @Digits(integer = 26, fraction = 10)
                        @SerializeAsString BigDecimal quantity) {}

    /** 读取基础字码档位以供对照。 */
    public record Baseline(@AuditField(policy = AuditFieldPolicy.IGNORE)
                           @NotBlank @Pattern(regexp = "I|II|III") String samplingLevel,
                           @AuditField(policy = AuditFieldPolicy.IGNORE)
                           @NotBlank @Pattern(regexp = "1[.]0|1[.]5|2[.]5|4[.]0|6[.]5|10") String qualityLevel) {}
}
