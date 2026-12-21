package com.diluxue.diplus.base.handler;

import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import lombok.Data;
import org.apache.ibatis.reflection.MetaObject;
import org.apache.ibatis.reflection.SystemMetaObject;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * MyBatis-Plus 公共字段填充处理器测试。
 *
 * @author Codex
 * @since 2026/09/02
 */
class MybatisPlusFillHandlerTest {

    /**
     * 验证逻辑删除枚举值符合数据库存储约定。
     *
     * 执行流程：读取未删除和已删除枚举值 -> 校验分别为 0 和 1。
     */
    @Test
    void exposesDeletedEnumValues() {
        // 校验未删除枚举值为数据库约定的 0。
        assertEquals(0, DeletedEnum.NOT_DELETED.getValue());
        // 校验已删除枚举值为数据库约定的 1。
        assertEquals(1, DeletedEnum.DELETED.getValue());
    }

    /**
     * 验证新增 Boolean 类型逻辑删除字段时填入未删除值。
     *
     * 执行流程：构造 deleted 为空的实体元对象 -> 执行插入填充 -> 校验字段为 false。
     */
    @Test
    void fillsBooleanDeletedWithNotDeletedValue() {
        // 构造未设置逻辑删除状态的 Boolean 实体，模拟常规新增场景。
        BooleanDeletedEntity entity = new BooleanDeletedEntity();
        // 将实体包装成 MyBatis 元对象，使测试路径与框架调用保持一致。
        MetaObject metaObject = SystemMetaObject.forObject(entity);

        // 执行插入填充，验证 Boolean 属性能够映射为数据库未删除值 0。
        new MybatisPlusFillHandler().insertFill(metaObject);

        // 校验逻辑删除状态已初始化为 false，对应数据库值 0。
        assertFalse(entity.getDeleted());
    }

    /**
     * 验证新增 Integer 类型逻辑删除字段时填入数值 0。
     *
     * 执行流程：构造 deleted 为空的实体元对象 -> 执行插入填充 -> 校验字段为 0。
     */
    @Test
    void fillsIntegerDeletedWithZero() {
        // 构造未设置逻辑删除状态的 Integer 实体，覆盖仓库中的数值字段模型。
        IntegerDeletedEntity entity = new IntegerDeletedEntity();
        // 将实体包装成 MyBatis 元对象，使测试覆盖实际 setter 类型识别逻辑。
        MetaObject metaObject = SystemMetaObject.forObject(entity);

        // 执行插入填充，为数值逻辑删除字段写入未删除枚举值。
        new MybatisPlusFillHandler().insertFill(metaObject);

        // 校验逻辑删除状态使用未删除枚举约定的数值。
        assertEquals(DeletedEnum.NOT_DELETED.getValue(), entity.getDeleted());
    }

    /**
     * 验证新增实体已显式设置逻辑删除状态时不会被默认值覆盖。
     *
     * 执行流程：构造 deleted 为 true 的实体元对象 -> 执行插入填充 -> 校验原值保持不变。
     */
    @Test
    void preservesExplicitDeletedValue() {
        // 构造已显式设置逻辑删除状态的实体，验证默认填充的边界。
        BooleanDeletedEntity entity = new BooleanDeletedEntity();
        // 显式设置删除状态，模拟调用方有意写入该字段的场景。
        entity.setDeleted(Boolean.TRUE);
        // 将实体包装成 MyBatis 元对象，使填充策略能够读取已有属性值。
        MetaObject metaObject = SystemMetaObject.forObject(entity);

        // 执行插入填充，已有逻辑删除状态应由 fillStrategy 保留。
        new MybatisPlusFillHandler().insertFill(metaObject);

        // 校验显式删除状态未被默认的未删除值覆盖。
        assertTrue(entity.getDeleted());
    }

    /**
     * 使用 Boolean 表达逻辑删除状态的测试实体。
     */
    @Data
    private static class BooleanDeletedEntity {

        /** 逻辑删除状态，false 对应数据库未删除值 0。 */
        private Boolean deleted;
    }

    /**
     * 使用 Integer 表达逻辑删除状态的测试实体。
     */
    @Data
    private static class IntegerDeletedEntity {

        /** 逻辑删除状态，0 表示未删除。 */
        private Integer deleted;
    }
}
