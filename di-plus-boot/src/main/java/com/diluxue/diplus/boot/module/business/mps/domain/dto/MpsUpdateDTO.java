package com.diluxue.diplus.boot.module.business.mps.domain.dto;

import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** 制单草稿。未提供的分组保持原样，备注传空串清空，生产资料不接受输入。 */
public record MpsUpdateDTO(@Positive Long id, @PositiveOrZero Integer version,
                           @Positive Long productionId, @PositiveOrZero Integer productionVersion,
                           LocalDate date, LocalDate dueDate, @Size(max = 1000) String remark,
                           @AuditField(policy = AuditFieldPolicy.IGNORE) Map<String,List<String>> extensions,
                           @Size(min = 1, max = 500) List<@NotNull @Valid Line> lines,
                           @Size(max = 500) List<@NotNull @Valid Step> steps) {
    /** 配码行固定绑定一个生产行。 */
    public record Line(@Positive Long id, @Positive Long productionLineId,
                       @Positive @Digits(integer = 12, fraction = 8) BigDecimal quantity,
                       @Size(max = 500) String lineRemark,
                       @AuditField(policy = AuditFieldPolicy.IGNORE) Map<String,List<String>> rowExtensions) {}
    /** 新增工序未填写价格时由授权档案带入。 */
    public record Step(@Positive Long id, @Positive Long operationId,
                       @PositiveOrZero @Digits(integer = 12, fraction = 8) BigDecimal price,
                       @Size(max = 500) String stepRemark,
                       @AuditField(policy = AuditFieldPolicy.IGNORE) Map<String,List<String>> rowExtensions) {}
    /** 流转操作只接受主键和版本。 */
    public record Transition(@NotNull @Positive Long id, @NotNull @PositiveOrZero Integer version) {}

    /** 只接受本次生产单及版本、分组与审核选项。单张分色时可按来源行定位选中的完整颜色组。 */
    public record Batch(@NotEmpty @Size(max = 100) List<@NotNull @Valid Transition> orders,
                        @NotNull Boolean byColor, @NotNull Boolean autoApprove,
                        @Size(min = 1, max = 500) List<@NotNull @Positive Long> lineIds) {}

    /** 只接收选择和编号方式。套装来源、配码、件数均由服务端计算。 */
    public record Suit(@NotNull @Positive Long productionId, @NotNull @PositiveOrZero Integer productionVersion,
                       @NotNull @Min(1) @Max(3) Integer billGenType, @NotNull Boolean autoApprove,
                       @Size(min = 1, max = 500) List<@NotNull @Positive Long> partIds) {}
}
