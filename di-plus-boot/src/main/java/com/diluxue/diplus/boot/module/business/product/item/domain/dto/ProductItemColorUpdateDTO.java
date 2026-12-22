package com.diluxue.diplus.boot.module.business.product.item.domain.dto;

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
public class ProductItemColorUpdateDTO {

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
