package com.diluxue.diplus.base.common.json.typehandler;

import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.baomidou.mybatisplus.core.toolkit.MybatisUtils;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.diluxue.diplus.base.config.JsonConfig;
import com.diluxue.diplus.base.config.LegacyJsonConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.math.BigDecimal;
import java.lang.reflect.Field;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * base 模块 JSON 基础数组 TypeHandler 的精确泛型读写测试。
 *
 * @author Codex
 * @since 2026/09/02
 */
class JsonListTypeHandlerTest {

    /** 模拟实体中的数组字段，供框架创建处理器时传入字段信息；元素类型由各共享处理器固定。 */
    private List<?> mappedValues;

    /**
     * 验证所有共享数组处理器兼容无参调用、XML 映射和实体字段映射。
     *
     * 执行流程：步骤一 -> 读取测试字段并启动 JSON 配置 -> 步骤二 -> 按三种入口创建处理器 ->
     * 步骤三 -> 校验每条路径的数组值、元素类型和空数组读写；任一入口失败即使测试失败。
     *
     * @param handlerType 需要支持框架创建方式的共享处理器
     * @param values 对应元素类型的测试数组
     * @param elementType 反序列化后必须保持的元素类型
     * @throws Exception 字段或无参构造方法不存在时使测试失败
     */
    @ParameterizedTest
    @MethodSource("sharedHandlers")
    void createsSharedHandlersThroughFramework(Class<? extends JacksonTypeHandler> handlerType,
                                              List<?> values, Class<?> elementType) throws Exception {
        // 传入实体字段信息，覆盖框架优先寻找双参数构造方法、再使用单参数构造方法的路径。
        Field field = JsonListTypeHandlerTest.class.getDeclaredField("mappedValues");
        // 使用应用配置的日期模块与数值规则验证真实 JSON 读写。
        contextRunner.run(context -> {
            // 保留已有直接无参调用的行为。
            assertRoundTrip(handlerType.getConstructor().newInstance(), values, elementType);
            // XML 没有 Field 信息，必须能通过 Class 参数构造方法创建。
            JacksonTypeHandler xmlHandler = (JacksonTypeHandler) MybatisUtils.newJsonTypeHandler(
                    handlerType, List.class, null);
            // 校验 XML 路径没有丢失元素类型或数值精度。
            assertRoundTrip(xmlHandler, values, elementType);
            // 实体映射传入 Field 时也必须保留共享处理器声明的元素类型。
            JacksonTypeHandler entityHandler = (JacksonTypeHandler) MybatisUtils.newJsonTypeHandler(
                    handlerType, List.class, field);
            // 校验实体路径与 XML 路径使用相同的数组语义。
            assertRoundTrip(entityHandler, values, elementType);
            // 空数组仍是空集合，不被转换为空值。
            assertEquals(List.of(), xmlHandler.parse(xmlHandler.toJson(List.of())));
        });
    }

    /**
     * 提供七种共享数组处理器及其精确元素样本。
     *
     * 执行流程：步骤一 -> 构造布尔、数值及日期样本 -> 步骤二 -> 按处理器关联预期元素类型。
     *
     * @return 覆盖全部共享具体处理器的测试参数
     */
    private static Stream<Arguments> sharedHandlers() {
        // 小整数和大 Long 同时覆盖类型保持与精度，日期样本使用固定值避免依赖当前时间。
        return Stream.of(
                Arguments.of(BooleanJsonListTypeHandler.class, List.of(true, false), Boolean.class),
                Arguments.of(IntegerJsonListTypeHandler.class, List.of(1, 2), Integer.class),
                Arguments.of(LongJsonListTypeHandler.class, List.of(1L, 922337203685477000L), Long.class),
                Arguments.of(DoubleJsonListTypeHandler.class, List.of(1.25, 2.5), Double.class),
                Arguments.of(BigDecimalJsonListTypeHandler.class, List.of(new BigDecimal("12.30")), BigDecimal.class),
                Arguments.of(LocalDateJsonListTypeHandler.class, List.of(LocalDate.of(2026, 9, 2)), LocalDate.class),
                Arguments.of(LocalDateTimeJsonListTypeHandler.class,
                        List.of(LocalDateTime.of(2026, 9, 2, 13, 14, 15)), LocalDateTime.class));
    }

    /** 创建包含应用主 ObjectMapper 的最小 Spring 上下文，用于验证 MyBatis-Plus 静态 Mapper 注册。 */
    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(JacksonAutoConfiguration.class))
            .withUserConfiguration(LegacyJsonConfig.class, JsonConfig.class);

    /**
     * 验证 Long、BigDecimal、LocalDate 与 LocalDateTime 数组可按精确泛型读写。
     *
     * 执行流程：启动主 ObjectMapper 上下文 -> 校验 MyBatis-Plus 使用主 Mapper -> 分别序列化并解析四类基础数组 ->
     * 校验集合值和元素运行时类型。
     */
    @Test
    void readsAndWritesSharedScalarListsWithExactElementTypes() {
        // 启动与应用一致的 Jackson 配置，覆盖 JavaTimeModule 和数值序列化定制。
        contextRunner.run(context -> {
            // 读取 Spring 主 ObjectMapper，验证其已被注册给所有 JacksonTypeHandler 实例。
            ObjectMapper primaryObjectMapper = context.getBean(ObjectMapper.class);
            assertSame(primaryObjectMapper, JacksonTypeHandler.getObjectMapper());
            // 验证 Long 数组不会在读取后退化为 Integer。
            assertRoundTrip(new LongJsonListTypeHandler(), List.of(1L, 922337203685477000L), Long.class);
            // 验证高精度数值数组会恢复为 BigDecimal 元素。
            assertRoundTrip(new BigDecimalJsonListTypeHandler(), List.of(new BigDecimal("12.30"), new BigDecimal("0.05")),
                    BigDecimal.class);
            // 验证日期数组使用主 Mapper 的日期模块读取为 LocalDate。
            assertRoundTrip(new LocalDateJsonListTypeHandler(), List.of(LocalDate.of(2026, 9, 2)), LocalDate.class);
            // 验证日期时间数组使用主 Mapper 的日期模块读取为 LocalDateTime。
            assertRoundTrip(new LocalDateTimeJsonListTypeHandler(),
                    List.of(LocalDateTime.of(2026, 9, 2, 13, 14, 15)), LocalDateTime.class);
        });
    }

    /**
     * 断言单个共享 TypeHandler 的序列化和精确泛型反序列化结果。
     *
     * 执行流程：调用 TypeHandler 序列化数组 -> 调用同一 TypeHandler 解析 JSON 文本 -> 校验返回集合 ->
     * 校验首个元素的运行时类型和全部数组值。
     *
     * @param typeHandler 当前待验证的共享 JSON 数组 TypeHandler
     * @param sourceValues 待进行 JSON 读写的基础类型数组
     * @param elementType 读取后首个元素必须保持的运行时类型
     */
    private void assertRoundTrip(JacksonTypeHandler typeHandler, List<?> sourceValues, Class<?> elementType) {
        // 使用共享处理器的父类序列化逻辑生成数据库 JSON 文本。
        String json = typeHandler.toJson(sourceValues);
        // 使用同一处理器按 TypeReference<List<T>> 解析 JSON 文本，恢复精确元素泛型。
        Object parsedValues = typeHandler.parse(json);
        assertInstanceOf(List.class, parsedValues);
        // 将已验证为 List 的读取结果转换为集合，用于检查元素类型和元素值。
        List<?> parsedList = (List<?>) parsedValues;
        assertInstanceOf(elementType, parsedList.get(0));
        assertEquals(sourceValues, parsedList);
    }
}
