package com.diluxue.diplus.boot.module.business.product.item.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.boot.module.business.product.item.constant.ProductImageTypeEnum;
import lombok.Data;

/**
 * 款号图片展示模型。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Data
@FieldResource(value = "productItemImage", name = "款号图片", purpose = FieldResource.Purpose.OUTPUT)
public class ProductItemImageVO {

    /** 主键 ID。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long id;

    /** 款号 ID。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long itemId;

    /** 图片文件 ID。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long fileId;

    /** 图片用途，见 {@link ProductImageTypeEnum}。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer imageType;

    /** 排序号。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer sortOrder;

    /** 乐观锁版本号。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer version;

    /** 文件行审核状态，仅由单独的审核动作或对应整组动作维护。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "行审核状态", editable = false, order = 1)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @io.swagger.v3.oas.annotations.media.Schema(accessMode = io.swagger.v3.oas.annotations.media.Schema.AccessMode.READ_ONLY)
    private Boolean approvedFlag;

    /** 图片文件。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private FileVO file;
}
