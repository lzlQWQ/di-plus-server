package com.diluxue.diplus.base.common.domain;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 通用下拉选择项 JSON 契约测试。
 *
 * @author Codex
 * @since 2026/09/03
 */
class SelectOptionVOTest {

    /**
     * 用于验证 Long 精度保护的超大 Snowflake 业务标识。
     */
    private static final Long LARGE_OPTION_VALUE = 1933058779095904256L;

    /**
     * 用于验证标签字段正常保留的展示文本。
     */
    private static final String OPTION_LABEL = "张三（技术部）";

    /**
     * 验证超大 Long 选项标识序列化为 JSON 字符串。
     *
     * <p>执行流程：步骤一 -> 构造携带超大 Long value 的选择项 -> 步骤二 -> 使用 Jackson 序列化 ->
     * 步骤三 -> 断言 value 为字符串而标签保持原始文本。</p>
     *
     * @throws Exception JSON 序列化失败时向上抛出
     */
    @Test
    void serializesLargeOptionValueAsString() throws Exception {
        // 构造携带超大 Long 标识的通用选择项，覆盖前端 JavaScript 整数精度边界。
        SelectOptionVO option = new SelectOptionVO(LARGE_OPTION_VALUE, OPTION_LABEL);
        // 使用 Jackson 序列化选择项，验证 @SerializeAsString 注解应用到通用 value 字段。
        String json = new ObjectMapper().writeValueAsString(option);

        // 断言超大 Long 标识输出为 JSON 字符串，避免客户端精度丢失。
        assertTrue(json.contains("\"value\":\"1933058779095904256\""));
        // 断言选择项标签仍按普通字符串字段输出。
        assertTrue(json.contains("\"label\":\"张三（技术部）\""));
    }
}
