package com.diluxue.diplus.boot.module.business.product.item.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 款号表单内新增共享选项。分类由服务端按业务字段解析。 */
@Data
public class ProductOptionAddDTO {
    /** 已有款号须验证行权限，创建草稿不带主键。 */
    @Positive
    @SerializeAsString
    private Long itemId;
    /** 内建款所属套装。 */
    @Positive
    @SerializeAsString
    private Long ownerSetId;
    /** 白名单业务字段。 */
    @NotBlank @Size(max = 32)
    private String field;
    /** 分类内唯一的键。 */
    @NotBlank @Size(max = 100)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String dataValue;
    /** 下拉显示名称。 */
    @NotBlank @Size(max = 100)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String dataLabel;
}
