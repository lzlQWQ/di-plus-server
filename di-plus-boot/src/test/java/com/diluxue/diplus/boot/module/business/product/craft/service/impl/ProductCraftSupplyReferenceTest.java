package com.diluxue.diplus.boot.module.business.product.craft.service.impl;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.product.craft.dao.ProductCraftDao;
import com.diluxue.diplus.boot.module.business.product.craft.domain.dto.ProductCraftBatchVersionDTO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.entity.ProductCraftEntity;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 验证批量删除不会让目录保留失效工艺。
 * @author Codex
 * @since 2026/12/29
 */
class ProductCraftSupplyReferenceTest {
    /** 提交逆序的两个工艺 -> 按主键锁定 -> 任一个被映射则拒绝整批。 */
    @Test
    void refusesWholeBatchBeforeFirstDelete() {
        // 通过模拟 DAO 避免接触实际工艺数据。
        var dao = mock(ProductCraftDao.class);
        // 关联拒绝必须在操作会话复查和审计之前生效。
        var service = new ProductCraftServiceImpl(null, null, null, null, null, null, null, null, null);
        // 保留真实服务层的版本、排序和依赖校验。
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        // 按照调用方选择顺序提供记录。
        var input = new ProductCraftBatchVersionDTO();
        // 两项使用同一有效版本。
        input.setItems(List.of(2L, 1L).stream().map(id -> {
            // 只提交定位字段。
            var item = new ProductCraftBatchVersionDTO.Item();
            // 模拟页面携带的旧版本。
            item.setId(id);
            item.setVersion(1);
            return item;
        }).toList());
        // 服务必须按主键顺序核实两个工艺的引用。
        var sorted = List.of(1L, 2L);
        // 模拟锁定后读取目标工艺的当前版本。
        when(dao.selectByIdsForUpdate(sorted)).thenReturn(sorted.stream().map(id -> {
            // 只提供校验版本所需的数据。
            var row = new ProductCraftEntity();
            // 当前版本与请求一致。
            row.setId(id);
            row.setVersion(1);
            return row;
        }).toList());
        // 目标之一已有供货分类映射。
        when(dao.referencedBySupplyCategory(sorted)).thenReturn(true);
        // 任何工艺都不能被部分删除。
        assertTrue(assertThrows(BusinessException.class, () -> service.delete(input)).getMessage().contains("供货分类"));
        verify(dao, never()).softDeleteByIdAndVersion(any(), any(), any(), any());
    }
}
