package com.diluxue.diplus.base.common.json.converter;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import io.swagger.v3.core.converter.AnnotatedType;
import io.swagger.v3.core.converter.ModelConverter;
import io.swagger.v3.core.converter.ModelConverterContext;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import org.springframework.stereotype.Component;

import java.lang.annotation.Annotation;
import java.util.Iterator;

/**
 * 将字符串序列化注解转换为 Swagger 可识别的字符串 Schema。
 *
 * <p>执行流程：委托默认 Swagger 转换器解析字段已有描述和校验信息 ->
 * 检查 SerializeAsString 或 SerializeElementsAsString 注解 -> 覆盖标量或数组元素类型为 string/int64。</p>
 *
 * @author lzl
 * @since 2026/08/28
 */
@Component
public class SerializeAsStringModelConverter implements ModelConverter {

    /**
     * 解析带字符串序列化注解的 OpenAPI Schema。
     *
     * <p>执行流程：先委托后续转换器保留原字段元数据 -> 判断当前上下文注解 ->
     * 属性改为 string/int64；集合保持数组且元素为 string/int64 -> 返回 Schema。</p>
     *
     * @param annotatedType Swagger 当前待解析的带注解类型
     * @param context Swagger 模型解析上下文
     * @param chain 后续 Swagger 转换器链
     * @return 已保留字段元数据并修正输出类型的 Schema
     */
    @Override
    public Schema resolve(AnnotatedType annotatedType, ModelConverterContext context,
                          Iterator<ModelConverter> chain) {
        // 委托默认转换器先解析字段描述、必填校验和其他 OpenAPI 元数据。
        Schema resolvedSchema = chain.hasNext() ? chain.next().resolve(annotatedType, context, chain) : null;
        // 使用字符串序列化注解的属性在 OpenAPI 中统一声明为字符串。
        if (hasAnnotation(annotatedType, SerializeAsString.class)) {
            return convertToStringSchema(resolvedSchema);
        }
        // 使用元素字符串序列化注解的集合保持数组结构，同时声明每个元素为字符串。
        if (hasAnnotation(annotatedType, SerializeElementsAsString.class)) {
            return convertToStringElementArraySchema(resolvedSchema);
        }
        return resolvedSchema;
    }

    /**
     * 判断待解析字段是否具有指定字符串序列化注解。
     *
     * <p>执行流程：读取 Swagger 传递的上下文注解 -> 逐项比较注解类型 ->
     * 命中时返回 true，未命中或不存在注解时返回 false。</p>
     *
     * @param annotatedType Swagger 当前待解析的带注解类型
     * @param annotationType 需要识别的字符串序列化注解类型
     * @return 当前字段具有指定注解时返回 true
     */
    private boolean hasAnnotation(AnnotatedType annotatedType, Class<? extends Annotation> annotationType) {
        // 获取字段上下文直接声明的注解，避免将类型级注解误应用到普通数值字段。
        Annotation[] annotations = annotatedType.getCtxAnnotations();
        if (annotations == null) {
            return false;
        }
        // 逐项匹配注解真实类型，确保 SerializeAsString 与 SerializeElementsAsString 分别处理。
        for (Annotation annotation : annotations) {
            if (annotation.annotationType().equals(annotationType)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 将属性 Schema 转换为 string/int64。
     *
     * <p>执行流程：复用默认转换器已生成的 Schema -> 缺失时创建字符串 Schema ->
     * 覆盖类型与格式，保留字段描述、示例和必填元数据。</p>
     *
     * @param resolvedSchema 默认转换器已生成的 Schema
     * @return 声明为 string/int64 的标量 Schema
     */
    private Schema convertToStringSchema(Schema resolvedSchema) {
        // 默认转换器未生成 Schema 时创建字符串 Schema，避免中断 OpenAPI 文档生成。
        Schema stringSchema = resolvedSchema == null ? new StringSchema() : resolvedSchema;
        // 将属性的输出类型声明为字符串，与 Jackson 的序列化结果保持一致。
        stringSchema.setType("string");
        // 保留既有 int64 格式声明，维持 Long 或 Integer 字段的接口文档约定。
        stringSchema.setFormat("int64");
        return stringSchema;
    }

    /**
     * 将集合 Schema 转换为元素 string/int64 的数组。
     *
     * <p>执行流程：复用默认数组 Schema -> 缺失时创建数组 Schema ->
     * 构造字符串元素 Schema -> 覆盖数组元素定义并返回。</p>
     *
     * @param resolvedSchema 默认转换器已生成的集合 Schema
     * @return 元素声明为 string/int64 的数组 Schema
     */
    private Schema convertToStringElementArraySchema(Schema resolvedSchema) {
        // 默认转换器未生成集合 Schema 时创建通用 Schema，保持 OpenAPI 数组结构完整。
        Schema collectionSchema = resolvedSchema == null ? new Schema() : resolvedSchema;
        // 声明当前属性为数组，保持集合的实际 JSON 结构。
        collectionSchema.setType("array");
        // 创建元素字符串 Schema，避免集合元素被默认解析为 integer。
        StringSchema itemSchema = new StringSchema();
        // 保留集合元素既有的 int64 格式声明，与数值字段的文档约定保持一致。
        itemSchema.setFormat("int64");
        // 覆盖数组元素 Schema，与 Jackson 按字符串输出元素的行为保持一致。
        collectionSchema.setItems(itemSchema);
        return collectionSchema;
    }
}
