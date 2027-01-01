package com.diluxue.diplus.boot.module.business.stock.incoming.domain.dto;

import com.diluxue.diplus.base.common.permission.*;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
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
    /** 专用来料加工工序，按主键和选择顺序传入，不可用本厂工序或客户说明替代。 */
    @SerializeElementsAsString
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 50)
    private List<@NotNull @Positive Long> incomingProcessIds;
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

    /**
     * 直接收货与做板共用客户资料，但额外要求工艺和批次，不接受转单来源。
     * @author DiPlus
     * @since 2026/12/29
     */
    @lombok.Getter
    @lombok.Setter
    @FieldResource(value = "stockIncomingCreate", purpose = FieldResource.Purpose.CREATE)
    public static class DirectReceipt extends IncomingAddDTO {
        /** 有效批次内唯一的收货条码，保留前导零。 */
        @FieldProperty(requiredOnCreate = true)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @NotBlank
        @Size(max = 100)
        private String barcode;
        /** 客户来料色号。 */
        @FieldProperty
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @Size(max = 60)
        private String colorCode;
        /** 客户来料尺码。 */
        @FieldProperty
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @Size(max = 60)
        private String sizeCode;

        /** 直收未经过做板确认，须明确本厂承接工序。 */
        @Override
        @NotNull
        public Long getProcessId() {
            // 沿用原单同一字段和权限。
            return super.getProcessId();
        }

        /** 客户委托的工艺要求随直收批次一并录入。 */
        @Override
        @NotBlank
        public String getProcessRemark() {
            // 沿用原单同一字段和权限。
            return super.getProcessRemark();
        }
    }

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
