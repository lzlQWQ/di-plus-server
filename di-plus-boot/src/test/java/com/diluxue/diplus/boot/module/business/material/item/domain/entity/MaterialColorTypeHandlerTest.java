package com.diluxue.diplus.boot.module.business.material.item.domain.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.ibatis.type.TypeHandlerRegistry;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** 普通查询、带筛选列表和字典引用检查必须识别同一组物料色号。 */
class MaterialColorTypeHandlerTest {
    /** 含来源主键且名称不同于字典色号的历史行。 */
    private static final String SOURCE = """
            [{"id":"9007199254740993","code":"01","name":"藏青","sortOrder":0},
             {"id":"9007199254740994","code":"02","name":"米白","sortOrder":1}]
            """;

    /** 验证业务、开放接口和变更记录不会收到旧行对象，普通字符串仍按原色号读取。 */
    @Test
    void projectedListPreservesCodesOnly() throws Exception {
        var handler = new MaterialColorTypeHandler(List.class);
        var mapper = new ObjectMapper();
        var colors = handler.parse(SOURCE);
        assertThat(colors).containsExactly("01", "02");
        assertThat(mapper.writeValueAsString(colors)).isEqualTo("[\"01\",\"02\"]");
        assertThat(mapper.readTree(handler.toJson(colors))).isEqualTo(mapper.readTree(SOURCE));
        assertThat(handler.parse("[\"001\",\"A\\\"B\"]")).containsExactly("001", "A\"B");
        assertThat(handler.toJson(List.of("001", "A\"B"))).isEqualTo("[\"001\",\"A\\\"B\"]");
        assertThat(handler.parse("[]")).isEmpty();
    }

    /** 原色号、来源编号和色名不会因新增其他颜色或重排而丢失。 */
    @Test
    void explicitColorChangesRetainSourceIdentityOnlyForRemainingRows() throws Exception {
        var handler = new MaterialColorTypeHandler(List.class);
        var source = handler.parse(SOURCE);
        assertThat(MaterialColorTypeHandler.retain(source, List.of("01", "02"))).isSameAs(source);
        var selected = MaterialColorTypeHandler.retain(source, List.of("02", "NEW"));
        var stored = handler.toJson(selected);
        var result = new ObjectMapper().readTree(stored);
        assertThat(result.size()).isEqualTo(2);
        assertThat(result.at("/0/code").asText()).isEqualTo("02");
        assertThat(result.at("/0/name").asText()).isEqualTo("米白");
        assertThat(result.at("/0/id").asText()).isEqualTo("9007199254740994");
        assertThat(result.at("/0/sortOrder").intValue()).isZero();
        assertThat(result.at("/1").asText()).isEqualTo("NEW");
        assertThat(handler.parse(stored)).containsExactly("02", "NEW");
        assertThat(handler.parse(SOURCE)).containsExactly("01", "02");
        assertThat(MaterialColorTypeHandler.retain(List.of("01"), List.of("03"))).containsExactly("03");
        assertThat(MaterialColorTypeHandler.retain(source, null)).isNull();
    }

    /** 不跳过空行，不把对象文本或中文名当成业务色号。 */
    @Test
    void unknownOrIncompleteColorsAreRejected() {
        var handler = new MaterialColorTypeHandler(List.class);
        for (var json : List.of("null", "{}", "[null]", "[7]", "[false]", "[\" \"]", "[\"001\",{}]",
                "[{\"name\":\"某颜色\"}]", "[{\"code\":\"01\",\"id\":\"2\",\"other\":true}]", "[\"01\"][]")) {
            assertThrows(IllegalArgumentException.class, () -> handler.parse(json));
        }
        assertThrows(IllegalArgumentException.class, () -> MaterialColorTypeHandler.retain(handler.parse("[\"01\",\"01\"]"), List.of("02")));
    }

    /** 仅物料颜色字段绑定专用映射，库存货位、扩展筛选与普通列表一致。 */
    @Test
    void entityAndLocationFilterUseTheSameLocalHandler() throws Exception {
        var field = MaterialItemEntity.class.getDeclaredField("colors").getAnnotation(TableField.class);
        assertThat(field.typeHandler()).isEqualTo(MaterialColorTypeHandler.class);
        assertThat(new TypeHandlerRegistry().getInstance(List.class, field.typeHandler())).isInstanceOf(MaterialColorTypeHandler.class);
        for (String column : List.of("specifications", "attachmentIds", "imageIds")) {
            assertThat(MaterialItemEntity.class.getDeclaredField(column).getAnnotation(TableField.class).typeHandler()).isEqualTo(JacksonTypeHandler.class);
        }
        assertThat(xml("MaterialItemDao")).contains("property=\"colors\" typeHandler=\"" + MaterialColorTypeHandler.class.getName() + "\"");
        assertThat(xml("MaterialConversionDao")).contains("JSON_CONTAINS(m.colors,JSON_QUOTE(d.data_value))",
                "JSON_CONTAINS(m.colors,JSON_OBJECT('code',d.data_value))");
    }

    /** 读取编译后的映射，防止测试引用到不同工作树的原文件。 */
    private String xml(String name) throws IOException {
        try (var xml = getClass().getResourceAsStream("/mapper/business/material/" + name + ".xml")) {
            assertThat(xml).isNotNull();
            return new String(xml.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
