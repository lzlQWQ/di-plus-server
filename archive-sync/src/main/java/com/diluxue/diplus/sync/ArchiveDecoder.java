package com.diluxue.diplus.sync;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.flink.api.common.typeinfo.TypeInformation;
import org.apache.flink.api.common.typeinfo.Types;
import org.apache.flink.cdc.debezium.DebeziumDeserializationSchema;
import org.apache.flink.util.Collector;
import org.apache.kafka.connect.data.Field;
import org.apache.kafka.connect.data.Struct;
import org.apache.kafka.connect.source.SourceRecord;

import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.temporal.ChronoField;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * 将 MySQL 连接器发出的事务边界和行映像转为可恢复的有序事件。
 *
 * @author lzl
 * @since 2026/12/29
 */
record ArchiveDecoder(String system, String schema, Set<String> tables) implements DebeziumDeserializationSchema<String> {
    static final ObjectMapper JSON = new ObjectMapper();
    private static final DateTimeFormatter DATE_TIME = new DateTimeFormatterBuilder()
            .appendPattern("yyyy-MM-dd HH:mm:ss").appendFraction(ChronoField.NANO_OF_SECOND, 0, 6, true)
            .toFormatter();

    /** order 表示行的事务内序号，结束标记内则是订阅行总数。 */
    record Event(String id, String kind, long order, ArchiveRow row) {}

    @Override
    public TypeInformation<String> getProducedType() {
        return Types.STRING;
    }

    /** 流程：区分事务标记和行事件 -> 核对库表 -> 保留前后值、事务标识和序号。 */
    @Override
    public void deserialize(SourceRecord record, Collector<String> out) throws Exception {
        Struct value = (Struct) record.value();
        Event event;
        if (value.schema().field("status") != null) {
            String status = value.getString("status");
            event = new Event(value.getString("id"), status,
                    "END".equals(status) ? value.getInt64("event_count") : 0, null);
        } else {
            if (value.schema().field("op") == null) {
                throw new IllegalStateException("收到结构变更，需重新核对订阅字段");
            }
            Struct source = value.getStruct("source");
            String table = source.getString("table");
            if (!schema.equals(source.getString("db")) || !tables.contains(table)) {
                throw new IllegalStateException("收到非订阅表数据");
            }
            String operation = switch (value.getString("op")) {
                case "c" -> "INSERT";
                case "u" -> "UPDATE";
                case "d" -> "DELETE";
                default -> throw new IllegalStateException("不支持的增量操作");
            };
            Struct tx = value.getStruct("transaction");
            ArchiveRow row = new ArchiveRow(table, operation, image(value.getStruct("before")),
                    image(value.getStruct("after")));
            event = new Event(tx.getString("id"), "ROW", tx.getInt64("total_order"),
                    ArchiveSource.trialRow(system, row));
        }
        out.collect(JSON.writeValueAsString(event));
    }

    /** 流程：保留源列名和显式空值，不为 null 代填列默认值。 */
    private static Map<String, Object> image(Struct data) {
        if (data == null) {
            return Map.of();
        }
        Map<String, Object> image = new LinkedHashMap<>();
        for (Field field : data.schema().fields()) {
            Object value = data.getWithoutDefault(field.name());
            image.put(field.name(), text(field.schema().name(), value));
        }
        return image;
    }

    /** 流程：按连接器逻辑类型还原日期与时间 -> 保留精确小数、布尔编码和二进制内容。 */
    static String text(String type, Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Boolean flag) {
            return flag ? "1" : "0";
        }
        // DATETIME 是本地钟面值，Debezium 按 UTC 编号，无需再加八小时；TIMESTAMP 才带时区。
        if ("io.debezium.time.Timestamp".equals(type)) {
            return DATE_TIME.format(LocalDateTime.ofInstant(Instant.ofEpochMilli((long) value), ZoneOffset.UTC));
        }
        if ("io.debezium.time.MicroTimestamp".equals(type)) {
            long micros = (long) value;
            Instant instant = Instant.ofEpochSecond(micros / 1_000_000, micros % 1_000_000 * 1000);
            return DATE_TIME.format(LocalDateTime.ofInstant(instant, ZoneOffset.UTC));
        }
        if ("io.debezium.time.ZonedTimestamp".equals(type)) {
            return DATE_TIME.format(Instant.parse(value.toString()).atZone(ZoneId.of("Asia/Shanghai")));
        }
        if ("io.debezium.time.Date".equals(type)) {
            return LocalDate.ofEpochDay((int) value).toString();
        }
        if (value instanceof BigDecimal decimal) {
            return decimal.toPlainString();
        }
        if (value instanceof ByteBuffer buffer) {
            ByteBuffer copy = buffer.duplicate();
            byte[] bytes = new byte[copy.remaining()];
            copy.get(bytes);
            return Base64.getEncoder().encodeToString(bytes);
        }
        if (value instanceof byte[] bytes) {
            return Base64.getEncoder().encodeToString(bytes);
        }
        return value.toString();
    }
}
