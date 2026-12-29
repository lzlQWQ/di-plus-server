package com.diluxue.diplus.boot.module.business.basic.freight.domain.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import jakarta.validation.constraints.Digits;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 分段运价编辑输入。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "basicFreight", purpose = FieldResource.Purpose.UPDATE)
public class BasicFreightUpdateDTO {
    /** 动态字段仅凭独立修改权增量保存。忽略未提交项，空数组表示显式清空。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;


    /** 主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "请检查主键")
    @Positive(message = "请检查主键")
    private Long id;

    /** 运价名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(message = "请检查运价名称", groups = FieldAccess.Update.class)
    @Size(max = 100, message = "请检查运价名称", groups = FieldAccess.Update.class)
    private String name;

    /** 供应商。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "请检查供应商", groups = FieldAccess.Update.class)
    @Positive(message = "请检查供应商", groups = FieldAccess.Update.class)
    private Long supplierId;

    /** 运输方式。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "请检查运输方式", groups = FieldAccess.Update.class)
    @Positive(message = "请检查运输方式", groups = FieldAccess.Update.class)
    private Long transportId;

    /** 出发地。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(message = "请检查出发地", groups = FieldAccess.Update.class)
    @Size(max = 100, message = "请检查出发地", groups = FieldAccess.Update.class)
    private String depart;

    /** 目的地。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(message = "请检查目的地", groups = FieldAccess.Update.class)
    @Size(max = 100, message = "请检查目的地", groups = FieldAccess.Update.class)
    private String destination;

    /** 生效日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "请检查生效日期", groups = FieldAccess.Update.class)
    private LocalDate beginDate;

    /** 截止日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "请检查截止日期", groups = FieldAccess.Update.class)
    private LocalDate endDate;

    /** 起始数量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "请检查起始数量", groups = FieldAccess.Update.class)
    @Positive(message = "请检查起始数量", groups = FieldAccess.Update.class)
    private Integer minQty;

    /** 截止数量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "请检查截止数量", groups = FieldAccess.Update.class)
    @Positive(message = "请检查截止数量", groups = FieldAccess.Update.class)
    private Integer maxQty;

    /** 计价单位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(message = "请检查计价单位", groups = FieldAccess.Update.class)
    @Size(max = 20, message = "请检查计价单位", groups = FieldAccess.Update.class)
    private String unit;

    /** 单价。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "请检查单价", groups = FieldAccess.Update.class)
    @PositiveOrZero(message = "请检查单价", groups = FieldAccess.Update.class)
    @Digits(integer = 14, fraction = 4, message = "请检查单价", groups = FieldAccess.Update.class)
    private BigDecimal price;

    /** 报价币种档案，旧记录未标币种时保留空值。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(message = "请检查报价币种", groups = FieldAccess.Update.class)
    private Long currencyId;

    /** 运输天数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(message = "请检查运输天数", groups = FieldAccess.Update.class)
    private Integer arrivalDays;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, message = "请检查备注", groups = FieldAccess.Update.class)
    private String remark;

    /** 版本号。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "请检查版本号")
    @PositiveOrZero(message = "请检查版本号")
    private Integer version;

    /**
     * 分段运价停用状态专用请求，禁止混入普通编辑字段。
     *
     * @author Codex
     * @since 2026/12/29
     */
    @Data
    @Schema(name = "BasicFreightStatus")
    public static class Status {

        /** 主键 ID。 */
        @Schema(description = "主键 ID")
        @SerializeAsString
        @NotNull(message = "主键 ID不能为空")
        @Positive(message = "主键 ID必须为正数")
        private Long id;

        /** 乐观锁版本号。 */
        @Schema(description = "乐观锁版本号")
        @NotNull(message = "乐观锁版本号不能为空")
        @PositiveOrZero(message = "乐观锁版本号不能小于零")
        private Integer version;

        /** 停用状态。 */
        @Schema(description = "停用状态")
        @NotNull(message = "目标状态不能为空")
        private Boolean disabledFlag;
    }

    /** 审核与撤审只接受当前版本和主键，不能随审核改价。 */
    @Data
    @Schema(name = "BasicFreightReview")
    public static class Review {
        /** 报价标识。 */
        @NotNull @Positive @SerializeAsString
        private Long id;
        /** 审核前版本。 */
        @NotNull @PositiveOrZero
        private Integer version;
    }
}
