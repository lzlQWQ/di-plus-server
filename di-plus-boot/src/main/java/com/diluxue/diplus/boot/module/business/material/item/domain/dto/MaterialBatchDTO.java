package com.diluxue.diplus.boot.module.business.material.item.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import lombok.Data;

/** 只接收明确勾选的目标与打开时的版本。 */
public final class MaterialBatchDTO {
    private MaterialBatchDTO() {}

    /** 只返回当前档案有效组合。 */
    @Data
    public static class Barcode {
        /** 物料主键。 */
        @SerializeAsString
        private Long materialId;
        /** 色号。 */
        private String colorCode;
        /** 规格。 */
        private String spec;
        /** 物料规格条码。 */
        private String barcode;
    }

    /** 仅接收拟变更值，旧值和审批状态均取自服务端。 */
    @Data
    @lombok.EqualsAndHashCode(callSuper = true)
    public static class Change extends Target {
        /** 新名称，留空不变。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @Size(max = 160)
        private String changeName;
        /** 新分类，留空不变。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @SerializeAsString @Positive
        private Long changeCategoryId;
        /** 申请理由。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @NotBlank @Size(max = 500)
        private String changeReason;
    }

    /** 合并必须带上双方打开时的版本。 */
    @Data
    @lombok.EqualsAndHashCode(callSuper = true)
    public static class Merge extends Target {
        /** 保留的同类物料。 */
        @SerializeAsString @NotNull @Positive
        private Long targetId;
        /** 目标版本。 */
        @NotNull @PositiveOrZero
        private Integer targetVersion;
        /** 选择三份及以上档案时，其余来源也必须逐一携带版本。 */
        @Size(max = 498) @Valid
        private List<@NotNull Target> additionalSources;
    }


    @Data
    public static class Target {
        @SerializeAsString @NotNull @Positive
        private Long id;
        @NotNull @PositiveOrZero
        private Integer version;
    }

    @Data
    public static class Move {
        @SerializeAsString @NotNull @Positive
        private Long categoryId;
        @NotEmpty @Size(max = 500) @Valid
        private List<@NotNull Target> rows;
    }

    @Data
    public static class Sync {
        @SerializeAsString @NotNull @Positive
        private Long materialId;
        @NotNull @PositiveOrZero
        private Integer sourceVersion;
        @NotEmpty @Size(max = 500) @Valid
        private List<@NotNull Target> rows;
    }
    /** 档案试算按版本读取比例与卷重，不能由请求提供物料参数。 */
    @Data
    public static class Trial {
        @SerializeAsString @NotNull @Positive
        private Long id;
        @NotNull @PositiveOrZero
        private Integer version;
        @SerializeAsString @NotNull @Positive
        private Long fromUnitId;
        @SerializeAsString @NotNull @Positive
        private Long toUnitId;
        @NotNull @PositiveOrZero @Digits(integer = 14, fraction = 8)
        private java.math.BigDecimal quantity;

        /** 留空按已存单位比率，仅接收辅助单位公式标识，不接收表达式或参数。 */
        @io.swagger.v3.oas.annotations.media.Schema(description = "可选辅助单位公式，默认使用档案比例")
        @Pattern(regexp = "NET_METRE|NET_YARD|YARD_FACTOR|YARD_PERCENT|METRE_FACTOR|GRAM_PER_YARD|INCH_ALLOWANCE|INCH_YARD_KG", message = "辅助单位公式不正确")
        private String rollMode;
    }
}
