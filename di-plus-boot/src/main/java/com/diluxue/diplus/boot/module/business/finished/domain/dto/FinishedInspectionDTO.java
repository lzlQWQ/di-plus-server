package com.diluxue.diplus.boot.module.business.finished.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 检验草稿。复检由原检验单定位制单，禁止替换来源、标准和客户方案。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
public record FinishedInspectionDTO(
        @Positive @SerializeAsString Long id, @PositiveOrZero Integer version,
        @Positive @SerializeAsString Long mpsId, @Positive @SerializeAsString Long mpsLineId,
        @Positive @SerializeAsString Long sampleId, @Positive @SerializeAsString Long sampleLineId,
        @PositiveOrZero Integer sampleVersion, @PositiveOrZero Integer gradeVersion,
        @Pattern(regexp = "EARLY|MIDDLE|FINAL") String inspectionStage,
        @PositiveOrZero @Digits(integer = 9, fraction = 0) BigDecimal minorQty,
        @PositiveOrZero @Digits(integer = 9, fraction = 0) BigDecimal majorQty,
        @PositiveOrZero Integer mpsVersion, @PositiveOrZero @SerializeAsString Long expectedPlanId,
        @Positive @SerializeAsString Long parentId, @PositiveOrZero Integer parentVersion,
        LocalDate date, @Positive @Digits(integer = 9, fraction = 0) BigDecimal batchQty,
        @Positive @Digits(integer = 9, fraction = 0) BigDecimal inspectionQty,
        @PositiveOrZero @Digits(integer = 9, fraction = 0) BigDecimal badQty,
        @AuditField(policy = AuditFieldPolicy.IGNORE) @Size(max = 1000) String defect,
        @AuditField(policy = AuditFieldPolicy.IGNORE) @Size(max = 200) String defectImages,
        @AuditField(policy = AuditFieldPolicy.IGNORE) @Size(max = 200) String prenatalImages,
        @AuditField(policy = AuditFieldPolicy.IGNORE) @Size(max = 1000) String remark,
        @AuditField(policy = AuditFieldPolicy.IGNORE) Map<String, List<String>> extensions,
        @Size(max = 2000) List<@NotNull @Positive Long> removedResultIds,
        @Size(max = 2000) List<@NotNull @Valid Line> lines) {

    /** 技术标准由后端生成，记录实测尺寸、工艺和用料检查结果。 */
    public record Line(@Positive @SerializeAsString Long id, @NotBlank @Size(max = 40) String sourceKey,
                       @Positive @SerializeAsString Long criterionId, @PositiveOrZero Integer criterionVersion,
                       @Pattern(regexp = "PASS|FAIL|PENDING|NA") String resultStatus,
                       @AuditField(policy = AuditFieldPolicy.IGNORE) @Size(max = 200) String resultImages,
                       @PositiveOrZero @Digits(integer = 9, fraction = 0) BigDecimal minorDefects,
                       @PositiveOrZero @Digits(integer = 9, fraction = 0) BigDecimal majorDefects,
                       @PositiveOrZero @Digits(integer = 16, fraction = 8) BigDecimal washActual,
                       @PositiveOrZero @Digits(integer = 16, fraction = 8) BigDecimal actual, Boolean qualified,
                       @AuditField(policy = AuditFieldPolicy.IGNORE) @Size(max = 160) String craftPosition,
                       @AuditField(policy = AuditFieldPolicy.IGNORE) @Size(max = 200) String craftImages,
                       Boolean bomInspected,
                       @AuditField(policy = AuditFieldPolicy.IGNORE) @Size(max = 500) String note,
                       @AuditField(policy = AuditFieldPolicy.IGNORE) Map<String, List<String>> rowExtensions) {}

    /** 单据状态变更。 */
    public record Transition(@NotNull @Positive @SerializeAsString Long id, @NotNull @PositiveOrZero Integer version) {}
}
