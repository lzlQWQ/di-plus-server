package com.diluxue.diplus.boot.module.business.externalrecord.domain.dto;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import java.io.IOException;

/**
 * 外部已办的本地版本和明细位置必须精确匹配，禁止 Jackson 在校验前截断小数。
 *
 * @author Codex
 * @since 2026/12/30
 */
public final class ExternalRecordIntegerDeserializer extends JsonDeserializer<Integer> {

    /**
     * 识别整数或旧客户端的十进制文本 -> 按 32 位整数解析 -> 由原字段约束校验业务范围。
     * 其他类型、非法文本和溢出值通过请求绑定异常拒绝，避免被当成未提交的可选版本。
     */
    @Override
    public Integer deserialize(JsonParser parser, DeserializationContext context) throws IOException {
        // 不允许浮点数、布尔值或容器隐式转换成定位参数。
        if (!parser.hasToken(JsonToken.VALUE_NUMBER_INT) && !parser.hasToken(JsonToken.VALUE_STRING)) {
            // 只报告期望类型，原始输入不写入异常。
            return context.reportInputMismatch(Integer.class, "已办记录版本和明细位置必须使用整数");
        }
        try {
            // 文本与数字使用相同的十进制范围检查，兼容带前导零的旧版文本。
            return Integer.valueOf(parser.getText().trim());
        } catch (NumberFormatException invalid) {
            // 原始异常可能包含请求内容，沿用框架的参数错误处理并隐去具体值。
            return context.reportInputMismatch(Integer.class, "已办记录版本和明细位置须在整数范围内");
        }
    }
}
