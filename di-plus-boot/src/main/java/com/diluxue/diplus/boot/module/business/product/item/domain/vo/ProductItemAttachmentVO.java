package com.diluxue.diplus.boot.module.business.product.item.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import lombok.Data;

/**
 * 款号技术附件的审核信息。沿用技术资料中的文件主键，不按数组下标识别附件。
 *
 * @author Codex
 * @since 2026/12/31
 */
@Data
@FieldResource(value = "productItemAttachment", name = "款号技术附件", purpose = FieldResource.Purpose.OUTPUT)
public class ProductItemAttachmentVO {

    /** 当前款号内的附件文件主键。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long fileId;

    /** 附件归属关系版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer version;

    /** 文件行审核状态，仅由单独的审核动作或对应整组动作维护。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "行审核状态", editable = false, order = 1)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @io.swagger.v3.oas.annotations.media.Schema(accessMode = io.swagger.v3.oas.annotations.media.Schema.AccessMode.READ_ONLY)
    private Boolean approvedFlag;
}
