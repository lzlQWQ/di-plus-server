package com.diluxue.diplus.boot.module.business.product.style.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 款式风格展示数据。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Data
@FieldResource(value = "productStyle", name = "款式风格", purpose = FieldResource.Purpose.OUTPUT)
public class ProductStyleVO {

    /** 主键 ID。 */
    @Schema(description = "主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 乐观锁版本号。 */
    @Schema(description = "乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 风格名称。 */
    @Schema(description = "风格名称")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "风格名称", editable = true, order = 3)
    private String name;

    /** 参考工时（分钟/件）。 */
    @Schema(description = "参考工时（分钟/件）")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "参考工时（分钟/件）", editable = true, order = 4)
    private BigDecimal workMinutes;

    /** 备注。 */
    @Schema(description = "备注")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 5)
    private String remark;

    /** 创建人。 */
    @Schema(description = "创建人")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 6)
    private Long createBy;

    /** 创建时间。 */
    @Schema(description = "创建时间")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 7)
    private LocalDateTime createTime;

    /** 更新人。 */
    @Schema(description = "更新人")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 8)
    private Long updateBy;

    /** 更新时间。 */
    @Schema(description = "更新时间")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 9)
    private LocalDateTime updateTime;
}
