package com.diluxue.diplus.boot.module.business.product.item.domain.dto;

import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import java.util.HashSet;
import java.util.Set;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 款色整组保存时的行数据。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Data
public class ProductItemColorUpdateDTO implements DetailColumn {
    /** 明细动态列，空数组表示显式清空，未提交的键保留原值。 */
    @com.diluxue.diplus.base.common.permission.FieldProperty(kind = com.diluxue.diplus.base.common.permission.FieldProperty.Kind.PLAIN)
    @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_EMPTY)
    @lombok.EqualsAndHashCode.Exclude
    @lombok.ToString.Exclude
    private java.util.Map<String,java.util.List<String>> rowExtensions;


    /** 主键 ID。 */
    @Positive
    @SerializeAsString
    private Long id;

    /** 来源颜色 ID。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Positive
    @SerializeAsString
    private Long colorId;

    /** 本款色号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotBlank
    @Size(max = 64)
    private String code;

    /** 本款色名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotBlank
    @Size(max = 160)
    private String name;

    /** 记录可选列的存在性，区分省略与显式清空，不接收客户端提供的字段标记。 */
    @JsonIgnore
    private final Set<String> submittedExtras = new HashSet<>();

    /** 印绣花色号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 50)
    private String embroideryColorCode;

    /** 记录印绣花色号提交，包括显式清空。 */
    public void setEmbroideryColorCode(String value) {
        submittedExtras.add("embroideryColorCode");
        this.embroideryColorCode = value;
    }

    /** 印绣花色名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 50)
    private String embroideryColorName;

    /** 记录印绣花色名提交，包括显式清空。 */
    public void setEmbroideryColorName(String value) {
        submittedExtras.add("embroideryColorName");
        this.embroideryColorName = value;
    }

    /** 英文名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 200)
    private String nameEn;

    /** 繁体中文名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 200)
    private String nameTw;

    /** 越南语名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 200)
    private String nameVi;

    /** 日文名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 200)
    private String nameJa;

    /** 客户色号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 64)
    private String customerColorCode;

    /** 客户色名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 160)
    private String customerColorName;

    /** 内胆色号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 64)
    private String liningColorCode;

    /** 内胆色名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 160)
    private String liningColorName;

    /** 色图文件 ID。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Positive
    @SerializeAsString
    private Long imageFileId;

    /** 成衣图文件 ID。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Positive
    @SerializeAsString
    private Long garmentFileId;

    /** 排序号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @PositiveOrZero
    private Integer sortOrder;

    /** 停用状态。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean disabledFlag;

    /** 乐观锁版本号。 */
    @PositiveOrZero
    private Integer version;
}
