package com.diluxue.diplus.boot.module.system.design;

import com.diluxue.diplus.base.config.JsonConfig;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PageRecordIdTest {
    /** 构建主序列化配置 -> 混合历史与新单主键 -> 校验响应类型、来源隔离及版本值。 */
    @Test
    void returnsTextKeysForBothLegacyAndSnowflakeRecords() throws Exception {
        var builder = new Jackson2ObjectMapperBuilder();
        new JsonConfig().customizer().customize(builder);
        var mapper = builder.build();
        // JavaScript 安全整数边界两侧的主键都按原单的字符串契约传递。
        var ids = List.of(123456789012345L, 9007199254740991L, 9007199254740992L, 1234567890123456789L);
        var rows = ids.stream().map(id -> {
            var row = new PageRecords.Entry();
            row.setId(id);
            row.setVersion(2);
            row.setItemId(345L);
            return row;
        }).toList();
        var value = mapper.readTree(mapper.writeValueAsBytes(new PageRecords.Listing(rows.size(), rows)));
        assertTrue(value.get("total").isIntegralNumber());
        for (int index = 0; index < ids.size(); index++) {
            var entry = value.get("rows").get(index);
            assertEquals(ids.get(index).toString(), entry.get("id").textValue());
            assertTrue(entry.get("version").isIntegralNumber());
            assertFalse(entry.has("itemId"));
        }
    }
}
