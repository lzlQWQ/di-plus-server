package com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

/**
 * 供应商附件列表编辑、混合保存与逻辑删除共用请求参数。
 *
 * <p>编辑支持已有行（必传 {@code id + version}）与混合新增行（无 {@code id}）；
 * 删除仅接收已有行定位 {@code id + version}，拒收非定位业务字段。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@FieldResource(value = "partnerSupplierAttachment", purpose = FieldResource.Purpose.UPDATE)
public class PartnerSupplierAttachmentUpdateDTO {

    /** 所属供应商档案主键 ID。 */
    @Schema(description = "所属供应商主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "所属供应商 ID 不能为空")
    @Positive(message = "所属供应商 ID 必须为正数")
    private Long archiveId;

    /** 所属供应商主表乐观锁版本号。 */
    @Schema(description = "所属供应商主表版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "所属供应商主表版本号不能为空")
    @PositiveOrZero(message = "所属供应商主表版本号不能小于 0")
    private Integer version;

    /** 所属供应商扩展表乐观锁版本号。 */
    @Schema(description = "所属供应商扩展表版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "所属供应商扩展表版本号不能为空")
    @PositiveOrZero(message = "所属供应商扩展表版本号不能小于 0")
    private Integer extensionVersion;

    /** 待保存或待删除的附件明细行列表。 */
    @Schema(description = "附件明细行列表")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotEmpty(message = "附件明细不能为空")
    @Size(max = PartnerSupplierAttachmentAddDTO.MAX_BATCH_ROWS, message = "单次最多提交 200 条附件明细")
    @Valid
    private List<@NotNull(message = "附件明细项不能为空") Row> rows;

    /**
     * 供应商附件编辑与删除单行参数。
     *
     * @author lzl
     * @since 2026/12/23
     */
    @Getter
    @Setter
    @NoArgsConstructor
    @EqualsAndHashCode(callSuper = true)
    public static class Row extends PartnerSupplierAttachmentAddDTO.Row {

        /** 附件行主键 ID；已有行编辑与删除必填，混合新增留空。 */
        @Schema(description = "附件明细 ID")
        @SerializeAsString
        @Positive(message = "附件明细 ID 必须为正数")
        private Long id;

        /** 附件行乐观锁版本号；已有行编辑与删除必填，混合新增留空。 */
        @Schema(description = "行乐观锁版本号")
        @PositiveOrZero(message = "行版本号不能小于 0")
        private Integer version;
    }
}
