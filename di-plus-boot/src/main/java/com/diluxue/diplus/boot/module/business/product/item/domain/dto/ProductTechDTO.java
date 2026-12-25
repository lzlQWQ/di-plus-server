package com.diluxue.diplus.boot.module.business.product.item.domain.dto;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;

import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import lombok.Data;

/** 款号独有的工艺与尺寸资料。 */
public final class ProductTechDTO {
    public interface TechLine extends DetailColumn {
        Long getId();
        void setId(Long id);
    }
    private ProductTechDTO() {}

    @Data
    public static class Measurement implements TechLine {
        /** 明细动态列，空数组表示显式清空，未提交的键保留原值。 */
        @com.diluxue.diplus.base.common.permission.FieldProperty(kind = com.diluxue.diplus.base.common.permission.FieldProperty.Kind.PLAIN)
        @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
        @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_EMPTY)
        @lombok.EqualsAndHashCode.Exclude
        @lombok.ToString.Exclude
        private java.util.Map<String,java.util.List<String>> rowExtensions;

        @SerializeAsString
        private Long id;

        @NotBlank @Size(max=100) private String position;
        @Size(max=80) private String sizeCode;
        @NotNull @Positive @Digits(integer=8, fraction=4) private BigDecimal length;
        @PositiveOrZero @Digits(integer=8, fraction=4) private BigDecimal tolerance;
        @Size(max=500) private String remark;
    }

    @Data
    public static class Craft implements TechLine {
        /** 明细动态列，空数组表示显式清空，未提交的键保留原值。 */
        @com.diluxue.diplus.base.common.permission.FieldProperty(kind = com.diluxue.diplus.base.common.permission.FieldProperty.Kind.PLAIN)
        @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
        @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_EMPTY)
        @lombok.EqualsAndHashCode.Exclude
        @lombok.ToString.Exclude
        private java.util.Map<String,java.util.List<String>> rowExtensions;

        @SerializeAsString
        private Long id;

        @NotBlank @Size(max=100) private String position;
        @NotBlank @Size(max=2000) private String instruction;
    }

    @Data
    public static class Operation implements TechLine {
        /** 明细动态列，空数组表示显式清空，未提交的键保留原值。 */
        @com.diluxue.diplus.base.common.permission.FieldProperty(kind = com.diluxue.diplus.base.common.permission.FieldProperty.Kind.PLAIN)
        @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
        @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_EMPTY)
        @lombok.EqualsAndHashCode.Exclude
        @lombok.ToString.Exclude
        private java.util.Map<String,java.util.List<String>> rowExtensions;

        @SerializeAsString
        private Long id;

        @NotBlank @Size(max=100) private String name;
        @Size(max=100) private String position;
        @Positive @Digits(integer=8, fraction=4) private BigDecimal quantity;
        @Size(max=500) private String remark;
    }
}
