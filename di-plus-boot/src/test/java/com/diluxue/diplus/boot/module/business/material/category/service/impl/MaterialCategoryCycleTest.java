package com.diluxue.diplus.boot.module.business.material.category.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.module.support.dict.dao.DictDataDao;
import com.diluxue.diplus.boot.module.business.material.category.dao.MaterialCategoryDao;
import com.diluxue.diplus.boot.module.business.material.category.domain.dto.MaterialCategoryAddDTO;
import com.diluxue.diplus.boot.module.business.material.category.domain.entity.MaterialCategoryEntity;
import java.util.List;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 在物料写入的实际分类锁定入口和导入事务入口验证父链。
 * @author Codex
 * @since 2026/12/29
 */
class MaterialCategoryCycleTest {
    /** 用模拟的当前读隔离数据库。 */
    private final MaterialCategoryDao dao = mock(MaterialCategoryDao.class);
    /** 导入时使用有效物料类型，仅测试父级约束。 */
    private final DictDataDao dictionary = mock(DictDataDao.class);
    /** 仅注入分类锁与字典，确保拒绝在真实写入前发生。 */
    private final MaterialCategoryServiceImpl service = new MaterialCategoryServiceImpl(null, dictionary, null, null);

    /** 初始化实体映射 -> 替换分类查询，保留实际业务校验。 */
    @BeforeEach
    void setUp() {
        // 使用服务实际的 Lambda 查询，不连接数据库。
        if (TableInfoHelper.getTableInfo(MaterialCategoryEntity.class) == null) {
            // 独立运行时补齐分类表元数据。
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "test"), MaterialCategoryEntity.class);
        }
        // 为当前服务实例提供受控的分类读取序列。
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        ReflectionTestUtils.setField(service, "entityClass", MaterialCategoryEntity.class);
    }

    /** 构造同类型有效分类 -> 指定上级，可空表示根。 */
    private MaterialCategoryEntity node(long id, Long parent) {
        // 静态测试记录只包含锁后校验需要的字段。
        var row = new MaterialCategoryEntity();
        // 标明当前节点及上级，模拟同一棵树。
        row.setId(id);
        row.setParentId(parent);
        row.setKindId(9L);
        row.setDisabledFlag(false);
        return row;
    }

    /** 先模拟直接自选，再模拟上级之间成环 -> 两者均拒绝且不会无限读取。 */
    @Test
    void rejectsSelfAndIndirectCycles() {
        // 第一次调用遇到 1→1，第二次调用遇到 1→2→3→2。
        when(dao.selectOne(any())).thenReturn(node(1, 1L), node(1, 2L), node(2, 3L), node(3, 2L));
        // 两次均在发现重复主键时拒绝。
        assertTrue(assertThrows(BusinessException.class, () -> service.active(1L)).getMessage().contains("循环"));
        assertTrue(assertThrows(BusinessException.class, () -> service.active(1L)).getMessage().contains("循环"));
    }

    /** 分别模拟停用、断链、跨物料类型 -> 任一祖先无效即拒绝。 */
    @Test
    void rejectsInvalidAncestors() {
        // 各路径均从同一有效子类开始。
        var child = node(1, 2L);
        // 停用祖先。
        var disabled = node(2, null);
        disabled.setDisabledFlag(true);
        // 类型不符的祖先。
        var crossed = node(2, null);
        crossed.setKindId(10L);
        // 第二组缺失上级记录。
        when(dao.selectOne(any())).thenReturn(child, disabled, child, null, child, crossed);
        // 三种情况都不可被物料表单引用。
        assertThrows(BusinessException.class, () -> service.active(1L));
        assertThrows(BusinessException.class, () -> service.active(1L));
        assertThrows(BusinessException.class, () -> service.active(1L));
    }

    /** 读取无环父子 -> 返回所选子类，禁止误改引用为根节点。 */
    @Test
    void preservesNormalHierarchy() {
        // 常规多级分类。
        var child = node(1, 2L);
        // 直接父级下仍有一个正常上级。
        when(dao.selectOne(any())).thenReturn(child, node(2, 3L), node(3, null));
        // 保持原单引用的节点。
        assertSame(child, service.active(1L));
    }

    /** 通过导入入口提交历史环的子类 -> 回滚前拒绝插入。 */
    @Test
    void rejectsImportedChildBeforeInsert() {
        // 模拟服务端导入器已解析的分类编码、上级和类型。
        var input = new MaterialCategoryAddDTO();
        // 自带编码避免触发自动发号。
        input.setCode("TEST");
        input.setName("下级");
        input.setParentId(2L);
        input.setKindId(9L);
        // 白名单通过后仍需验证历史父链。
        when(dictionary.lockActiveLabel("material_kind", 9L)).thenReturn("面料");
        when(dao.selectOne(any())).thenReturn(node(2, 3L), node(3, 2L));
        // 导入整批在首次无效关联时失败。
        assertTrue(assertThrows(BusinessException.class, () -> service.saveImported(List.of(input))).getMessage().contains("循环"));
        verify(dao, never()).insert(any(MaterialCategoryEntity.class));
    }
}
