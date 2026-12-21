package com.diluxue.diplus.base.common.json.typehandler;

import com.fasterxml.jackson.core.type.TypeReference;

import java.util.List;

/**
 * 数据库 JSON {@code List<Integer>} 的精确泛型 TypeHandler。
 *
 * @author Codex
 * @since 2026/09/02
 */
public class IntegerJsonListTypeHandler extends AbstractJsonListTypeHandler<Integer> {

    /**
     * 创建 Integer 数组 JSON TypeHandler。
     *
     * 执行流程：构造 List<Integer> 的精确 TypeReference -> 传入父类绑定 MyBatis-Plus 泛型字段。
     */
    public IntegerJsonListTypeHandler() {
        // 将 Integer 元素泛型传递给父类，确保 XML resultMap 不会只保留 List 原始类型。
        super(new TypeReference<>() {
        });
    }

    /**
     * 创建 MyBatis-Plus 运行时反射使用的 Integer 数组 JSON TypeHandler。
     *
     * 执行流程：接收 Mapper 属性类型 -> 复用精确 Integer 泛型构造逻辑 -> 完成 JSON 数组处理器初始化。
     *
     * @param type Mapper 映射属性类型
     */
    public IntegerJsonListTypeHandler(Class<?> type) {
        // MyBatis-Plus 3.5.12 固定通过 Class 构造器实例化 JSON TypeHandler，实际元素类型由无参构造器绑定。
        this();
    }
}
