package com.diluxue.diplus.boot.module.business.cutting.domain.dto;

import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 裁剪草稿只接收白名单输入，动作隔离录入字段。
 * @author DiPlus
 * @since 2026/12/29
 */
public record CuttingDTO(
        @Positive Long id, @PositiveOrZero @JsonDeserialize(using = Whole.class) Integer version,
        @Positive Long mpsLineId, @Positive Long scheduleId, @PositiveOrZero @JsonDeserialize(using = Whole.class) Integer sourceVersion,
        @Positive @JsonDeserialize(using = Whole.class) Integer remaining,
        @Positive @Max(100000000) @JsonDeserialize(using = Whole.class) Integer actualQty,
        LocalDate cutDate, @Positive @Max(100000000) @JsonDeserialize(using = Whole.class) Integer quantity,
        @Size(max = 64) @AuditField(policy = AuditFieldPolicy.IGNORE) String marker,
        @Positive @Digits(integer = 9, fraction = 3) BigDecimal markerLength,
        @Positive @JsonDeserialize(using = Whole.class) Integer layers,
        @Positive @JsonDeserialize(using = Whole.class) Integer ratio,
        @Positive @JsonDeserialize(using = Whole.class) Integer bundleSize,
        @Size(max = 500) @AuditField(policy = AuditFieldPolicy.IGNORE) String remark,
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        List<@NotBlank @Pattern(regexp = "[1-9][0-9]{0,18}") String> loosenEmployeeIds,
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        List<@NotBlank @Pattern(regexp = "[1-9][0-9]{0,18}") String> spreadEmployeeIds,
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        List<@NotBlank @Pattern(regexp = "[1-9][0-9]{0,18}") String> cutEmployeeIds,
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        List<@NotBlank @Pattern(regexp = "[1-9][0-9]{0,18}") String> bindEmployeeIds,
        @AuditField(policy = AuditFieldPolicy.IGNORE) Map<String, List<String>> extensions) {
    /** 框架默认可能把 1.9 截断为 1 件，件数和版本只接收整数。 */
    public static final class Whole extends JsonDeserializer<Integer> {
        /** 校验输入类型 -> 读取整数或整数字符串 -> 避免异常输入被静默取整。 */
        @Override
        public Integer deserialize(JsonParser parser, DeserializationContext context) throws IOException {
            if (parser.hasToken(JsonToken.VALUE_NUMBER_INT)) return parser.getIntValue();
            if (parser.hasToken(JsonToken.VALUE_STRING) && parser.getText().matches("[0-9]{1,10}")) {
                // 对齐数据库及业务模型的整数边界。
                long value = Long.parseLong(parser.getText());
                if (value <= Integer.MAX_VALUE) return (int) value;
            }
            return context.reportInputMismatch(Integer.class, "裁剪数量及版本请填写整数");
        }
    }

    /** 每次扫码和拆扎均携带主单版本，工票不可跨单移动。 */
    public record Action(@NotNull @Positive Long id, @NotNull @PositiveOrZero @JsonDeserialize(using = Whole.class) Integer version,
                         @Size(max = 18) @AuditField(policy = AuditFieldPolicy.IGNORE) String ticketNo,
                         @Positive @JsonDeserialize(using = Whole.class) Integer splitQty,
                         @Size(max = 300) @AuditField(policy = AuditFieldPolicy.IGNORE) String reason) {}
    /** 从来源选择器按制单或排产号检索。 */
    public record Search(@Size(max = 100) String keyword, @Positive Long mpsId) {}

    /**
     * 打印请求使用计划版本和本计划已选工票。空选择不能解释为全部。
     * @param version 打开计划时读取的版本，拆扎、扫码或撤审后旧版本不可用
     * @param ticketIds 按预览顺序排列的工票主键，每次限一百张以控制查询参数长度
     */
    public record Labels(@NotNull @PositiveOrZero Integer version,
                         @NotNull @Size(min = 1, max = 100) @AuditField(policy = AuditFieldPolicy.IGNORE)
                         List<@NotNull @Positive Long> ticketIds) {}

    /** 每项沿用单笔草稿校验。批量头不接收可覆盖行来源的额外参数。 */
    public record Batch(@NotNull @Size(min = 2, max = 50) @AuditField(policy = AuditFieldPolicy.IGNORE)
                        List<@NotNull @Valid CuttingDTO> plans) {}
}
