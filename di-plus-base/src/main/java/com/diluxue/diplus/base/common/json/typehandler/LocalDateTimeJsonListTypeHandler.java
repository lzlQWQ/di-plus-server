package com.diluxue.diplus.base.common.json.typehandler;

import com.fasterxml.jackson.core.type.TypeReference;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 数据库 JSON {@code List<LocalDateTime>} 的精确泛型 TypeHandler。
 *
 * @author Codex
 * @since 2026/09/02
 */
public class LocalDateTimeJsonListTypeHandler extends AbstractJsonListTypeHandler<LocalDateTime> {

    /**
     * 创建 LocalDateTime 数组 JSON TypeHandler。
     *
     * 执行流程：构造 List<LocalDateTime> 的精确 TypeReference -> 传入父类绑定 MyBatis-Plus 泛型字段。
     */
    public LocalDateTimeJsonListTypeHandler() {
        // 将 LocalDateTime 元素泛型传递给父类，确保 XML resultMap 不会只保留 List 原始类型。
        super(new TypeReference<>() {
        });
    }

    /**
     * 供 MyBatis-Plus 创建 LocalDateTime 数组处理器。
     *
     * 执行流程：步骤一 -> 接收映射属性类型 -> 步骤二 -> 复用无参构造方法绑定精确元素类型。
     *
     * @param type 映射属性类型，数组元素类型由本处理器固定
     */
    public LocalDateTimeJsonListTypeHandler(Class<?> type) {
        // 保留已有 List<LocalDateTime> 类型绑定，同时支持 XML 和实体映射的反射创建方式。
        this();
    }
}
