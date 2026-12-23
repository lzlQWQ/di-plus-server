package com.diluxue.diplus.boot.module.business.partner.account.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.partner.account.constant.PartnerAccountEnum;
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
 * 往来单位收款账户编辑、删除与独立启停共用请求参数。
 *
 * <p>各入口严格按动作校验允许使用的属性：编辑入口不接受顶层目标 {@code status}（支持混合增改并逐项验权）；
 * 删除入口仅接收行定位 {@code id} 与 {@code version}；启停入口必须传顶层目标 {@code status} 及目标行定位。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@FieldResource(value = "partnerAccount", purpose = FieldResource.Purpose.UPDATE)
public class PartnerAccountUpdateDTO {

    /** 所属往来单位档案主键 ID。 */
    @Schema(description = "所属档案主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "所属档案主键 ID 不能为空")
    @Positive(message = "所属档案主键 ID 必须为正数")
    private Long archiveId;

    /** 所属档案主表乐观锁版本号。 */
    @Schema(description = "所属档案主表版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "所属档案版本号不能为空")
    @PositiveOrZero(message = "所属档案版本号不能小于零")
    private Integer version;

    /** 所属档案身份扩展表乐观锁版本号，用于锁定本侧扩展并防并发冲突。 */
    @Schema(description = "所属档案扩展表版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "档案扩展版本号不能为空")
    @PositiveOrZero(message = "所属档案扩展表版本号不能小于零")
    private Integer extensionVersion;

    /**
     * 独立启停接口专用目标状态（0 停用、1 启用）；普通编辑与删除接口禁止传入此字段。
     *
     * @see PartnerAccountEnum#STATUS_DISABLED
     * @see PartnerAccountEnum#STATUS_ENABLED
     */
    @Schema(description = "启停目标状态：0停用、1启用（仅启停接口使用）")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer status;

    /** 待处理的收款账户明细行列表，单行操作以 1 条元素提交。 */
    @Schema(description = "收款账户明细行列表")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotEmpty(message = "收款账户明细不能为空")
    @Size(max = PartnerAccountAddDTO.MAX_BATCH_ROWS, message = "单次最多提交 200 条收款账户")
    @Valid
    private List<@NotNull(message = "收款账户明细项不能为空") Row> rows;

    /**
     * 收款账户编辑、删除与启停单行参数，在可写业务属性基础上增加行主键与乐观锁版本号。
     *
     * @author lzl
     * @since 2026/12/23
     */
    @Getter
    @Setter
    @NoArgsConstructor
    @EqualsAndHashCode(callSuper = true)
    public static class Row extends PartnerAccountAddDTO.Row {

        /** 收款账户主键 ID；编辑已有行、删除及启停必填，批量混合保存新增行时为空。 */
        @Schema(description = "收款账户主键 ID")
        @SerializeAsString
        @Positive(message = "收款账户主键 ID 必须为正数")
        private Long id;

        /** 收款账户乐观锁版本号；编辑已有行、删除及启停必填。 */
        @Schema(description = "收款账户乐观锁版本号")
        @PositiveOrZero(message = "收款账户版本号不能小于零")
        private Integer version;
    }
}
