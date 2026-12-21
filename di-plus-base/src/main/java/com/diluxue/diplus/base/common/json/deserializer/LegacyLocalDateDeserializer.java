package com.diluxue.diplus.base.common.json.deserializer;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;

import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/** 同时读取历史毫秒时间戳和文本日期。 */
public class LegacyLocalDateDeserializer extends JsonDeserializer<LocalDate> {

    private static final DateTimeFormatter NORMAL = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    @Override
    public LocalDate deserialize(JsonParser parser, DeserializationContext context) throws IOException {
        if (parser.currentToken().isNumeric()) {
            return Instant.ofEpochMilli(parser.getLongValue()).atZone(ZoneId.systemDefault()).toLocalDate();
        }
        String value = parser.getValueAsString();
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        value = value.trim();
        try {
            return LocalDate.parse(value, NORMAL);
        } catch (DateTimeParseException ignored) {
            try {
                return LocalDate.parse(value, DateTimeFormatter.ISO_LOCAL_DATE);
            } catch (DateTimeParseException e) {
                return (LocalDate) context.handleWeirdStringValue(LocalDate.class, value, "无法解析日期");
            }
        }
    }
}
