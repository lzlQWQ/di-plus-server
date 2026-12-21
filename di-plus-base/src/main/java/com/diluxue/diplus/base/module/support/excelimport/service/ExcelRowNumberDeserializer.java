package com.diluxue.diplus.base.module.support.excelimport.service;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import java.io.IOException;

/**
 * 行号只接受 JSON 整数，禁止小数或字符串被静默强转。
 * @author Codex
 * @since 2026/09/17
 */
public class ExcelRowNumberDeserializer extends JsonDeserializer<Integer> {
    /**
     * 读取严格整数。执行流程：确认 JSON token 为整数 -> 读取有界整数；
     * 小数、字符串或超范围值交由现有参数异常链拒绝。
     */
    @Override
    public Integer deserialize(JsonParser parser, DeserializationContext context) throws IOException {
        // 局部字段契约不影响其他现有接口的 Jackson 配置。
        if (!parser.hasToken(JsonToken.VALUE_NUMBER_INT)) {
            // 不包含原始输入，只反馈期望类型。
            return (Integer) context.handleUnexpectedToken(Integer.class, parser);
        }
        // Jackson 原生范围检查阻止超出 Integer 的行号截断。
        return parser.getIntValue();
    }
}
