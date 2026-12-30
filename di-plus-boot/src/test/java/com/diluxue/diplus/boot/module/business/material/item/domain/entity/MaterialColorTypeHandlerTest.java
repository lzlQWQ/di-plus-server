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

/** 普通查询和带筛选列表必须保留同号异名的物料颜色明细。 */
class MaterialColorTypeHandlerTest {
    /** 含来源主键且名称不同于字典色号的历史行。 */
    private static final String SOURCE = """
            [{"id":"9007199254740993","code":"01","name":"藏青","sortOrder":0},
             {"id":"9007199254740994","code":"01","name":"浅蓝","sortOrder":1}]
            """;

    /** 同一色号的多条明细经数据库读写后仍可按原主键区分。 */
    @Test
    void colorDetailsKeepIdentityAndOrder() throws Exception {
        var handler = new MaterialColorTypeHandler(List.class);
        var mapper = new ObjectMapper();
        var colors = handler.parse(SOURCE);
        assertThat(mapper.readTree(handler.toJson(colors))).isEqualTo(mapper.readTree(SOURCE));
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
    }

    /** 读取编译后的映射，防止测试引用到不同工作树的原文件。 */
    private String xml(String name) throws IOException {
        try (var xml = getClass().getResourceAsStream("/mapper/business/material/" + name + ".xml")) {
            assertThat(xml).isNotNull();
            return new String(xml.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
