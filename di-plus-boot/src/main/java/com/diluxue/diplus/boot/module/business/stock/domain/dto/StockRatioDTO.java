package com.diluxue.diplus.boot.module.business.stock.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import java.io.IOException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * 仅替换当前配货草稿的分箱方案。普通库存更新不接受配比，配比入口也不能改写库存行。
 *
 * @author DiPlus
 * @since 2027/01/01
 */
public record StockRatioDTO(
        @SerializeAsString @JsonDeserialize(using=StockRatioDTO.Key.class) @NotNull @Positive Long id, @JsonDeserialize(using=StockRatioDTO.Whole.class) @NotNull @PositiveOrZero Integer version,
        @JsonDeserialize(using=StockRatioDTO.Flag.class) @NotNull Boolean clear,
        @NotNull @Size(max=100) @AuditField(policy=AuditFieldPolicy.IGNORE) List<@Valid @NotNull Group> groups) {
    /** 按数组次序保存，一组可指定多箱完全相同的配比，尾包每组一箱。 */
    public record Group(@JsonDeserialize(using=StockRatioDTO.Whole.class) @NotNull @Positive @Max(100) Integer boxCount, @JsonDeserialize(using=StockRatioDTO.Flag.class) @NotNull Boolean tail,
                        @NotNull @Size(min=1,max=StockUpdateDTO.MAX_LINES) List<@Valid @NotNull Cell> lines) {}
    /** 主键与版本必须同时吻合，单组内不合并重复来源。 */
    public record Cell(@SerializeAsString @JsonDeserialize(using=StockRatioDTO.Key.class) @NotNull @Positive Long id, @JsonDeserialize(using=StockRatioDTO.Whole.class) @NotNull @PositiveOrZero Integer version,
                       @JsonDeserialize(using=StockRatioDTO.Whole.class) @NotNull @Positive Integer unitsPerBox) {}

    /** 只按锁定的已保存配比生成草稿，不能夹带临时配比或目标单据。 */
    public record Source(@SerializeAsString @JsonDeserialize(using=StockRatioDTO.Key.class) @NotNull @Positive Long id,
                         @JsonDeserialize(using=StockRatioDTO.Whole.class) @NotNull @PositiveOrZero Integer version) {}

    /** 主键只接受约定的十进制字符串。JSON 浮点数或 JS 已丢精度的数字不得转成另一张原单。 */
    public static final class Key extends JsonDeserializer<Long> {
        /** 先限定数字文本，再解析正整数范围。 */
        @Override
        public Long deserialize(JsonParser parser, DeserializationContext context) throws IOException {
            if (!parser.hasToken(JsonToken.VALUE_STRING) || !parser.getText().matches("[1-9][0-9]{0,18}")) {
                return context.reportInputMismatch(Long.class, "配货主键须为十进制字符串");
            }
            try {
                return Long.valueOf(parser.getText());
            } catch (NumberFormatException error) {
                return context.reportInputMismatch(Long.class, "配货主键超出范围");
            }
        }
    }

    /** 版本、箱数和件数只接受原始整数，不允许 Jackson 把小数截断后再交业务层。 */
    public static final class Whole extends JsonDeserializer<Integer> {
        /** 保持整数类型，再由字段约束校验界限。 */
        @Override
        public Integer deserialize(JsonParser parser, DeserializationContext context) throws IOException {
            if (!parser.hasToken(JsonToken.VALUE_NUMBER_INT)) {
                return context.reportInputMismatch(Integer.class, "配货版本、箱数和件数须为整数");
            }
            return parser.getIntValue();
        }
    }

    /** 清空指令和尾包标记禁止把非零数字隐式当成勾选。 */
    public static final class Flag extends JsonDeserializer<Boolean> {
        /** 显式布尔值才有业务含义。 */
        @Override
        public Boolean deserialize(JsonParser parser, DeserializationContext context) throws IOException {
            if (!parser.hasToken(JsonToken.VALUE_TRUE) && !parser.hasToken(JsonToken.VALUE_FALSE)) return context.reportInputMismatch(Boolean.class, "清空和尾包须使用布尔值");
            return parser.getBooleanValue();
        }
    }
}
