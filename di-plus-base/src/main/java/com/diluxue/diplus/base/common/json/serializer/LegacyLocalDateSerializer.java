package com.diluxue.diplus.base.common.json.serializer;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.SerializerProvider;

import java.io.IOException;
import java.time.LocalDate;
import java.time.ZoneId;

/** 将 LocalDate 按历史兼容格式写成系统时区下的毫秒时间戳。 */
public class LegacyLocalDateSerializer extends JsonSerializer<LocalDate> {

    @Override
    public void serialize(LocalDate value, JsonGenerator generator, SerializerProvider provider) throws IOException {
        long epochMillis = value.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        generator.writeNumber(epochMillis);
    }
}
