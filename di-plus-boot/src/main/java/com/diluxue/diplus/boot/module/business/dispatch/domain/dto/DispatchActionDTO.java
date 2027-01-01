package com.diluxue.diplus.boot.module.business.dispatch.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.validation.constraints.*;

/**
 * 状态流转专用输入。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "dispatchJob", purpose = FieldResource.Purpose.UPDATE)
public class DispatchActionDTO {
    /** 派工主键。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    @NotNull
    @Positive
    private Long id;
    /** 并发版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull
    @PositiveOrZero
    private Integer version;
    /** 实际件数。 */
    @FieldProperty
    @Positive
    @Digits(integer = 12, fraction = 6)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal quantity;
    /** 上线时间。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDateTime onlineAt;
    /** 下线时间。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDateTime offlineAt;
    /** 接收员工。 */
    @FieldProperty
    @SerializeAsString
    @Positive
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long receiverId;
    /** 送出班组主键，仅限对应的交接动作提交。 */
    @FieldProperty
    @SerializeAsString
    @Positive
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long sendTeamId;
    /** 接收班组主键，仅限对应的交接动作提交。 */
    @FieldProperty
    @SerializeAsString
    @Positive
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long receiveTeamId;
    /** 交接仓库主键，仅限对应的交接动作提交。 */
    @FieldProperty
    @SerializeAsString
    @Positive
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long warehouseId;
    /** 交接库位主键，仅限对应的交接动作提交。 */
    @FieldProperty
    @SerializeAsString
    @Positive
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long locationId;
    /** 本次返工件数。 */
    @FieldProperty
    @Positive
    @Digits(integer = 12, fraction = 6)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal reworkQuantity;
    /** 单次签收件数。省略表示签收全部余量。 */
    @FieldProperty("quantity")
    @Positive
    @Digits(integer = 12, fraction = 6)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal receiptQuantity;
    /** 单次修复件数。省略表示修复本轮剩余件数。 */
    @FieldProperty("reworkQuantity")
    @Positive
    @Digits(integer = 12, fraction = 6)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal repairQuantity;
    /** 最近操作原因。 */
    @FieldProperty
    @Size(max = 255)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String reason;
    /** 扫描码。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @Size(max = 100)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String scanCode;
}
