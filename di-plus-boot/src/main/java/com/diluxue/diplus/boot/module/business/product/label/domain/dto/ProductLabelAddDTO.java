package com.diluxue.diplus.boot.module.business.product.label.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 新增打印单或编辑主单及明细差异，新增必填由聚合校验。
 *
 * @author Codex
 * @since 2026/12/29
 */
@Data
public class ProductLabelAddDTO {
    /** 新单必填，修改时不传则保留。 */
    private LocalDate date;
    /** 空串清空，不传保留。 */
    @Size(max = 255)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String remark;
    /** 按当前页面设计校验。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;
    /** 明细完整身份清单，未提交则整组保留。 */
    @Size(min = 1, max = 100)
    @Valid
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<@NotNull Line> lines;

    /** 旧行只能修改数量和扩展，新增行必须引用当前规格版本。 */
    @Data
    public static class Line implements DetailColumn {
        /** 已有明细主键。 */
        @SerializeAsString
        @Positive
        private Long id;
        /** 已审核条码的规格标识。 */
        @SerializeAsString
        @Positive
        private Long skuId;
        /** 规格版本。 */
        @Min(0)
        private Integer skuVersion;
        /** 打印张数，保留零值。 */
        @Min(0)
        @Max(99999)
        private Integer quantity;
        /** 按行主键提交扩展差异。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Map<String, List<String>> rowExtensions;
    }
}
