package com.diluxue.diplus.base.common.util;

import com.diluxue.diplus.base.config.LegacyJsonConfig;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class JsonUtilTest {

    private final JsonUtil json = new JsonUtil(new LegacyJsonConfig().legacyJsonMapper());

    @Test
    void serializesAndDeserializesBusinessValues() {
        BusinessValue value = new BusinessValue(922337203685477000L,
                new BigDecimal("12.30"), LocalDateTime.of(2026, 8, 20, 13, 14, 15));

        String text = json.toJson(value);
        assertTrue(text.contains("\"id\":922337203685477000"));
        assertTrue(text.contains("\"amount\":12.30"));
        long epoch = value.when.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        assertTrue(text.contains("\"when\":" + epoch));
        assertEquals(value, json.fromJson(text, BusinessValue.class));
    }

    @Test
    void handlesNullBlankInvalidAndLegacyJson() {
        assertEquals("null", json.toJson(null));
        assertNull(json.fromJson(null, BusinessValue.class));
        assertNull(json.fromJson("  \n", BusinessValue.class));
        assertThrows(RuntimeException.class, () -> json.fromJson("{invalid", BusinessValue.class));

        BusinessValue value = json.fromJson("{id: 7, amount: 1.20, /* old */ when: '2026-08-20 13:14:15',}", BusinessValue.class);
        assertEquals(7L, value.id);
        assertEquals(new BigDecimal("1.20"), value.amount);
        assertEquals(LocalDateTime.of(2026, 8, 20, 13, 14, 15), value.when);
    }

    @Test
    void readsGenericLists() {
        assertEquals(List.of(1L, 2L), json.fromJsonList("[1,2]", Long.class));
        assertEquals(List.of("a", "b"), json.fromJsonList("['a','b']", String.class));
    }

    @Test
    void readsHistoricalEpochDateValues() {
        long epoch = LocalDateTime.of(2026, 8, 20, 13, 14, 15)
                .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        BusinessValue value = json.fromJson("{id:1, amount:2, when:" + epoch + "}", BusinessValue.class);
        assertEquals(LocalDateTime.of(2026, 8, 20, 13, 14, 15), value.when);
    }

    @Test
    void serializesAllHistoricalDateTypesAsEpochMillis() {
        LocalDate date = LocalDate.of(2026, 8, 20);
        LocalDateTime dateTime = LocalDateTime.of(2026, 8, 20, 13, 14, 15);
        Date legacyDate = Date.from(dateTime.atZone(ZoneId.systemDefault()).toInstant());
        String text = json.toJson(new DateValue(date, dateTime, legacyDate));

        long dateEpoch = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        long dateTimeEpoch = dateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        assertTrue(text.contains("\"date\":" + dateEpoch));
        assertTrue(text.contains("\"dateTime\":" + dateTimeEpoch));
        assertTrue(text.contains("\"legacyDate\":" + dateTimeEpoch));
    }

    @Test
    void readsLegacyFixture() throws Exception {
        String fixture = new String(new ClassPathResource("fixtures/legacy-config.json")
                .getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        LegacyFixture value = json.fromJson(fixture, LegacyFixture.class);
        assertEquals("legacy-module", value.basic.moduleName);
        assertEquals(LocalDateTime.of(2026, 8, 20, 13, 14, 15), value.basic.frontDate);
    }

    static class BusinessValue {
        public Long id;
        public BigDecimal amount;
        public LocalDateTime when;

        BusinessValue() {
        }

        BusinessValue(Long id, BigDecimal amount, LocalDateTime when) {
            this.id = id;
            this.amount = amount;
            this.when = when;
        }

        @Override
        public boolean equals(Object other) {
            if (!(other instanceof BusinessValue that)) {
                return false;
            }
            return id.equals(that.id) && amount.equals(that.amount) && when.equals(that.when);
        }

        @Override
        public int hashCode() {
            return id.hashCode();
        }
    }

    static class LegacyFixture {
        public LegacyBasic basic;
    }

    static class LegacyBasic {
        public String moduleName;
        public LocalDateTime frontDate;
    }

    static class DateValue {
        public LocalDate date;
        public LocalDateTime dateTime;
        public Date legacyDate;

        DateValue(LocalDate date, LocalDateTime dateTime, Date legacyDate) {
            this.date = date;
            this.dateTime = dateTime;
            this.legacyDate = legacyDate;
        }
    }
}
