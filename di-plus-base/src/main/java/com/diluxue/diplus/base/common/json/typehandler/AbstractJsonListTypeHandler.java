package com.diluxue.diplus.base.common.json.typehandler;

import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.fasterxml.jackson.core.type.TypeReference;

import java.util.List;

/**
 * 为数据库 JSON 基础类型数组保留精确元素泛型的公共 MyBatis TypeHandler 基类。
 *
 * <p>MyBatis DAO XML 结果映射只会传入 {@link List} 的原始类型；本类将具体子类提供的
 * {@code TypeReference<List<T>>} 写入 MyBatis-Plus 的受保护泛型字段，使 Jackson 在读取时恢复元素类型。</p>
 *
 * @author Codex
 * @since 2026/09/02
 */
public abstract class AbstractJsonListTypeHandler<T> extends JacksonTypeHandler {

    /**
     * 创建持有精确数组元素泛型的 JSON TypeHandler。
     *
     * 执行流程：以 List 原始类型初始化 MyBatis-Plus 父类 -> 将子类提供的 TypeReference 绑定到父类泛型字段 ->
     * 由父类统一完成 JSON 读写与异常处理。
     *
     * @param typeReference 当前基础数组元素类型的精确泛型引用
     */
    protected AbstractJsonListTypeHandler(TypeReference<List<T>> typeReference) {
        // 父类按 List 原始类型完成 JDBC TypeHandler 初始化，精确元素类型在下一步覆盖。
        super(List.class);
        // 将精确 TypeReference 的 Type 写入父类受保护字段，供 JacksonTypeHandler.parse 构造 JavaType。
        this.genericType = typeReference.getType();
    }
}
