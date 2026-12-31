package com.diluxue.diplus.boot.module.business.mps.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

/** 制单样衣账，按实际提交属性合并草稿。归还单不能手工变更借出来源。 */
@Getter
@Setter
@FieldResource(value = "mpsSample", purpose = FieldResource.Purpose.UPDATE)
public class MpsSampleUpdateDTO {
    /** 台账主键。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @NotNull @Positive
    private Long id;
    /** 并发版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotNull @PositiveOrZero
    private Integer version;
    /** 业务日期。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotNull(groups = FieldAccess.Update.class)
    private LocalDate date;
    /** 用途。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotBlank(groups = FieldAccess.Update.class) @Pattern(regexp = "PHOTO|INSPECTION", groups = FieldAccess.Update.class)
    private String purpose;
    /** 送检类型。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Pattern(regexp = "INTERNAL|EXTERNAL|HQ", groups = FieldAccess.Update.class)
    private String inspection;
    /** 借还人员。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @NotNull(groups = FieldAccess.Update.class) @Positive(groups = FieldAccess.Update.class)
    private Long employeeId;
    /** 仓库。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @NotNull(groups = FieldAccess.Update.class) @Positive(groups = FieldAccess.Update.class)
    private Long warehouseId;
    /** 成品批次。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @NotNull(groups = FieldAccess.Update.class) @Positive(groups = FieldAccess.Update.class)
    private Long lotId;
    /** 件数。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @NotNull(groups = FieldAccess.Update.class) @Positive(groups = FieldAccess.Update.class) @Digits(integer = 12, fraction = 0, groups = FieldAccess.Update.class)
    private BigDecimal quantity;
    /** 备注。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 500, groups = FieldAccess.Update.class)
    private String remark;
    /** 单据动态字段。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;

    /** 批次上限与借出和整单归还的原业务一致。 */
    public static final int BATCH_LIMIT = 5;

    /** 仅以原单主键和并发版本执行审核、反审核与删除。 */
    public record Action(@NotNull @Positive @SerializeAsString Long id, @NotNull @PositiveOrZero Integer version) {}

    /** 同一批次的任一原单失效，全部撤回。 */
    public record Batch(@NotNull @Size(min = 1, max = BATCH_LIMIT) List<@NotNull @Valid Action> records) {}

    /** 归还量留空时使用锁内复核的全部未归还件数。 */
    public record Source(@NotNull @Positive @SerializeAsString Long id, @NotNull @PositiveOrZero Integer version,
                         @Positive @Digits(integer = 12, fraction = 0) @SerializeAsString
                         @AuditField(policy = AuditFieldPolicy.IGNORE) BigDecimal quantity) {}

    /** 按一至五张已审借出单生成独立归还单，可在同一事务内审核和过账。 */
    public record Returns(@NotNull @Size(min = 1, max = BATCH_LIMIT) List<@NotNull @Valid Source> records,
                          @NotNull LocalDate date, @NotNull @Positive @SerializeAsString
                          @AuditField(policy = AuditFieldPolicy.IGNORE) Long employeeId,
                          @Size(max = 500) @AuditField(policy = AuditFieldPolicy.IGNORE) String remark,
                          Boolean autoApprove,
                          @AuditField(policy = AuditFieldPolicy.IGNORE) Map<String, List<String>> extensions) {}
}
