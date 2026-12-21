package com.diluxue.diplus.base.common.json;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.json.converter.SerializeAsStringModelConverter;
import io.swagger.v3.core.converter.AnnotatedType;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.core.converter.ResolvedSchema;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 业务标识 JSON 字符串契约测试。
 *
 * @author lzl
 * @since 2026/08/28
 */
class SerializeAsStringTest {

    /**
     * 验证历史小 ID 与 Snowflake ID 都固定序列化为字符串。
     *
     * <p>执行流程：构造包含 Long、Integer 与 ID 集合的契约对象 ->
     * 使用 Jackson 序列化 -> 断言所有 ID JSON 值均为字符串。</p>
     *
     * @throws Exception JSON 序列化失败时向上抛出
     */
    @Test
    void serializesScalarAndCollectionIdsAsStrings() throws Exception {
        // 构造同时覆盖历史小 ID、Snowflake ID、Integer ID 和 ID 集合的输出对象。
        SerializeAsStringContract contract = new SerializeAsStringContract();
        // 使用历史小 ID 验证不会再根据安全范围输出 number。
        contract.setHistoricalId(1L);
        // 使用 Snowflake 量级 ID 验证大数仍按字符串输出。
        contract.setSnowflakeId(1933058779095904256L);
        // 使用 Integer 业务键验证同一注解兼容 INT UNSIGNED 语义。
        contract.setBusinessId(2);
        // 构造混合规模的 ID 集合，验证每个元素均按字符串输出。
        contract.setRoleIdList(List.of(1L, 1933058779095904256L));

        // 序列化契约对象，验证字段注解覆盖全局条件 Long 序列化器。
        String json = new ObjectMapper().writeValueAsString(contract);

        assertTrue(json.contains("\"historicalId\":\"1\""));
        assertTrue(json.contains("\"snowflakeId\":\"1933058779095904256\""));
        assertTrue(json.contains("\"businessId\":\"2\""));
        assertTrue(json.contains("\"roleIdList\":[\"1\",\"1933058779095904256\"]"));
    }

    /**
     * 验证 ID 注解携带 OpenAPI 字符串契约。
     *
     * <p>执行流程：读取标量与集合注解上的 OpenAPI 元数据 ->
     * 断言标量和数组元素均声明为 string/int64。</p>
     */
    @Test
    void declaresStringSchemaForScalarAndCollectionIds() {
        // 读取标量 ID 注解携带的 OpenAPI Schema 元数据。
        Schema scalarSchema = SerializeAsString.class.getAnnotation(Schema.class);
        // 读取 ID 集合注解携带的 OpenAPI ArraySchema 元数据。
        ArraySchema collectionSchema = SerializeElementsAsString.class.getAnnotation(ArraySchema.class);

        assertEquals("string", scalarSchema.type());
        assertEquals("int64", scalarSchema.format());
        assertEquals("string", collectionSchema.schema().type());
        assertEquals("int64", collectionSchema.schema().format());
    }

    /**
     * 验证 swagger ModelConverters 真实解析 ID 注解后的 OpenAPI 类型。
     *
     * <p>执行流程：使用 ModelConverters 解析带 ID 注解的模型 ->
     * 读取标量与集合字段 Schema -> 断言字段和值元素均为 string/int64。</p>
     */
    @Test
    void resolvesStringSchemaForScalarAndCollectionIds() {
        // 将测试模型交给 swagger 真实转换器解析，覆盖 SpringDoc 生成 OpenAPI 时使用的模型解析路径。
        // 注册生产环境使用的业务标识转换器，模拟 SpringDoc 收集 ModelConverter Bean 的解析顺序。
        ModelConverters modelConverters = new ModelConverters();
        // 将业务标识转换器加入当前解析器，验证真实 Swagger 转换链会应用字符串契约。
        modelConverters.addConverter(new SerializeAsStringModelConverter());
        // 使用带有生产转换器的真实 Swagger 解析器生成 OpenAPI Schema。
        ResolvedSchema resolvedSchema = modelConverters
                .resolveAsResolvedSchema(new AnnotatedType(SerializeAsStringContract.class));
        // 获取解析出的根对象 Schema，后续按属性名读取 ID 契约。
        io.swagger.v3.oas.models.media.Schema<?> contractSchema = resolvedSchema.schema;
        // 读取历史小 ID 的标量 Schema，确保不会因数值类型回退为 integer。
        io.swagger.v3.oas.models.media.Schema<?> historicalIdSchema = getPropertySchema(contractSchema, "historicalId");
        // 读取角色 ID 集合 Schema，确保数组本身存在且元素类型可继续验证。
        io.swagger.v3.oas.models.media.Schema<?> roleIdListSchema = getPropertySchema(contractSchema, "roleIdList");
        // 获取角色 ID 数组元素 Schema，验证集合元素同样遵循字符串契约。
        io.swagger.v3.oas.models.media.Schema<?> roleIdItemSchema = roleIdListSchema.getItems();

        assertEquals("string", historicalIdSchema.getType());
        assertEquals("int64", historicalIdSchema.getFormat());
        assertEquals("array", roleIdListSchema.getType());
        assertNotNull(roleIdItemSchema);
        assertEquals("string", roleIdItemSchema.getType());
        assertEquals("int64", roleIdItemSchema.getFormat());
    }

    /**
     * 读取模型属性对应的 OpenAPI Schema。
     *
     * <p>执行流程：检查根对象与属性集合 -> 按名称获取属性 ->
     * 属性不存在时立即失败，防止测试对象未被转换器识别。</p>
     *
     * @param modelSchema OpenAPI 模型根 Schema
     * @param propertyName 需要读取的属性名称
     * @return 指定属性的 OpenAPI Schema
     */
    private io.swagger.v3.oas.models.media.Schema<?> getPropertySchema(
            io.swagger.v3.oas.models.media.Schema<?> modelSchema, String propertyName) {
        // 校验根对象已被转换器解析，避免空引用掩盖 OpenAPI 契约遗漏。
        assertNotNull(modelSchema);
        // 校验属性集合已生成，确保后续按字段名读取不会产生假阳性。
        assertNotNull(modelSchema.getProperties());
        // 读取指定属性，并在缺失时输出属性名帮助定位注解解析问题。
        io.swagger.v3.oas.models.media.Schema<?> propertySchema = modelSchema.getProperties().get(propertyName);
        assertNotNull(propertySchema, () -> "未解析到 OpenAPI 属性：" + propertyName);
        return propertySchema;
    }

    /**
     * 仅用于验证 JSON 与 OpenAPI ID 契约的测试数据对象。
     */
    static class SerializeAsStringContract {

        /**
         * 历史数据中的小号 Long 业务标识。
         */
        @SerializeAsString
        private Long historicalId;

        /**
         * 当前新生成的 Snowflake Long 业务标识。
         */
        @SerializeAsString
        private Long snowflakeId;

        /**
         * 保持 INT UNSIGNED 的业务键标识。
         */
        @SerializeAsString
        private Integer businessId;

        /**
         * 角色业务标识集合，元素必须保持字符串契约。
         */
        @SerializeElementsAsString
        private List<Long> roleIdList;

        /**
         * 设置历史数据中的小号 Long 业务标识。
         *
         * <p>执行流程：接收调用方提供的历史标识 -> 保存到测试输出对象。</p>
         *
         * @param historicalId 历史数据中的小号 Long 业务标识
         */
        void setHistoricalId(Long historicalId) {
            this.historicalId = historicalId;
        }

        /**
         * 设置当前新生成的 Snowflake Long 业务标识。
         *
         * <p>执行流程：接收调用方提供的 Snowflake 标识 -> 保存到测试输出对象。</p>
         *
         * @param snowflakeId 当前新生成的 Snowflake Long 业务标识
         */
        void setSnowflakeId(Long snowflakeId) {
            this.snowflakeId = snowflakeId;
        }

        /**
         * 设置保持 INT UNSIGNED 的业务键标识。
         *
         * <p>执行流程：接收调用方提供的业务键标识 -> 保存到测试输出对象。</p>
         *
         * @param businessId 保持 INT UNSIGNED 的业务键标识
         */
        void setBusinessId(Integer businessId) {
            this.businessId = businessId;
        }

        /**
         * 设置角色业务标识集合。
         *
         * <p>执行流程：接收调用方提供的角色标识集合 -> 保存到测试输出对象。</p>
         *
         * @param roleIdList 角色业务标识集合
         */
        void setRoleIdList(List<Long> roleIdList) {
            this.roleIdList = roleIdList;
        }
    }
}
