package com.diluxue.diplus.boot.module.business.material.pricing.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import lombok.Data;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.HashSet;
import java.util.Set;
import lombok.EqualsAndHashCode;

/** 报价行分项完整身份清单，业务列按显式提交的差异授权。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class MaterialPricingPartsDTO extends MaterialPricingActionDTO {
    /** 行标识随变更字段一起提交，缺失的旧行表示删除。 */
    @NotNull
    @Size(max = 100)
    @Valid
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<@NotNull Part> rows;

    /** 手工记录显式清空，避免将空值与未提交字段混淆。 */
    @Data
    public static class Part implements DetailColumn {
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @com.fasterxml.jackson.annotation.JsonIgnore
        private final Set<String> submitted = new HashSet<>();
        /** 分项主键。 */
        @SerializeAsString
        @Positive
        private Long id;
        /** 动态字段变更。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Map<String, List<String>> rowExtensions;
        /** 类别。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @Size(max = 12)
        private String kind;
        /** 纱线编码。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @Size(max = 100)
        private String code;
        /** 纱线名称或项目。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @Size(max = 180)
        private String name;
        /** 外发工序。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @SerializeAsString
        @Positive
        private Long processId;
        /** 加工厂。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @SerializeAsString
        @Positive
        private Long factoryId;
        /** 用纱量。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @Digits(integer = 12, fraction = 8)
        @PositiveOrZero
        private BigDecimal quantity;
        /** 分项单价。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @Digits(integer = 12, fraction = 8)
        @PositiveOrZero
        private BigDecimal price;
        /** 材料费。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @Digits(integer = 12, fraction = 8)
        @PositiveOrZero
        private BigDecimal materialCost;
        /** 损耗率（%）。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @Digits(integer = 12, fraction = 8)
        @PositiveOrZero
        private BigDecimal lossRate;
        /** 备注。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @Size(max = 300)
        private String remark;
        public void setKind(String value) { submitted.add("kind"); kind = value; }
        public void setCode(String value) { submitted.add("code"); code = value; }
        public void setName(String value) { submitted.add("name"); name = value; }
        public void setProcessId(Long value) { submitted.add("processId"); processId = value; }
        public void setFactoryId(Long value) { submitted.add("factoryId"); factoryId = value; }
        public void setQuantity(BigDecimal value) { submitted.add("quantity"); quantity = value; }
        public void setPrice(BigDecimal value) { submitted.add("price"); price = value; }
        public void setMaterialCost(BigDecimal value) { submitted.add("materialCost"); materialCost = value; }
        public void setLossRate(BigDecimal value) { submitted.add("lossRate"); lossRate = value; }
        public void setRemark(String value) { submitted.add("remark"); remark = value; }
    }
}
