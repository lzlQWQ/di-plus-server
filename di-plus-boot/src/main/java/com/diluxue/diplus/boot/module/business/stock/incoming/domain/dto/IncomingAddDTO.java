package com.diluxue.diplus.boot.module.business.stock.incoming.domain.dto;

import com.diluxue.diplus.base.common.permission.*;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.business.stock.incoming.constant.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.math.BigDecimal;
import java.util.Map;
import java.util.List;
import com.diluxue.diplus.base.module.support.audit.security.*;
import lombok.Data;
import jakarta.validation.constraints.*;

/**
 * 客供做板输入，独立于有既定来源的转单。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "stockIncomingCreate", purpose = FieldResource.Purpose.CREATE)
public class IncomingAddDTO {
    /** 客户。 */
    @SerializeAsString
    @FieldProperty(requiredOnCreate = true)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotNull
    @Positive
    private Long customerId;
    /** 保管仓库。 */
    @SerializeAsString
    @FieldProperty(requiredOnCreate = true)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotNull
    @Positive
    private Long warehouseId;
    /** 本厂外发工序。 */
    @SerializeAsString
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Positive
    private Long processId;
    /** 客户款号。 */
    @FieldProperty(requiredOnCreate = true)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotBlank
    @Size(max = 80)
    private String customerItem;
    /** 单位。 */
    @FieldProperty(requiredOnCreate = true)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotBlank
    @Size(max = 20)
    private String unit;
    /** 合同号。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 80)
    private String contractNo;
    /** 工艺说明。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 500)
    private String processRemark;
    /** 部位。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 60)
    private String part;
    /** 加工单价。 */
    @FieldProperty(requiredOnCreate = true)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotNull
    @PositiveOrZero
    @Digits(integer = 12, fraction = 6)
    private BigDecimal price;
    /** 业务日期。 */
    @FieldProperty(requiredOnCreate = true)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotNull
    private LocalDate date;
    /** 单据数量。 */
    @FieldProperty(requiredOnCreate = true)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotNull
    @Positive
    @Digits(integer = 12, fraction = 6)
    private BigDecimal quantity;
    /** 备注。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 500)
    private String remark;
    /** 自定义字段。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;

    /** 转单只允许来源、数量、日期、收货批次及备注，客户和工价取原单。 */
    @Data
    @FieldResource(value = "stockIncomingCreate", purpose = FieldResource.Purpose.CREATE)
    public static class Transfer {
        /** 来源单据。 */
        @SerializeAsString
        @FieldProperty(requiredOnCreate = true)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @NotNull
        @Positive
        private Long sourceId;
        /** 来源版本。 */
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @NotNull
        @PositiveOrZero
        private Integer sourceVersion;
        /** 业务日期。 */
        @FieldProperty(requiredOnCreate = true)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @NotNull
        private LocalDate date;
        /** 单据数量。 */
        @FieldProperty(requiredOnCreate = true)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @NotNull
        @Positive
        @Digits(integer = 12, fraction = 6)
        private BigDecimal quantity;
        /** 备注。 */
        @FieldProperty
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @Size(max = 500)
        private String remark;
        /** 收货条码。 */
        @FieldProperty
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @Size(max = 100)
        private String barcode;
        /** 色号。 */
        @FieldProperty
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @Size(max = 60)
        private String colorCode;
        /** 尺码。 */
        @FieldProperty
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @Size(max = 60)
        private String sizeCode;
        /** 自定义字段。 */
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Map<String, List<String>> extensions;
    }
}
