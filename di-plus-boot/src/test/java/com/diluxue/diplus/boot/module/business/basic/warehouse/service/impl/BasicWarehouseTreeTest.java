package com.diluxue.diplus.boot.module.business.basic.warehouse.service.impl;

import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseEntity;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** 验证用户排序只改变同级展示顺序，原始列表仍可用于恢复。 */
class BasicWarehouseTreeTest {
    @Test
    void sortWithinEachVisibleBranchWithoutChangingOriginalOrder() {
        var root = node(1L, null);
        var a = node(2L, 1L);
        var b = node(3L, 1L);
        var child = node(4L, 2L);
        var orphan = node(5L, 9L);
        var sorted = List.of(orphan, child, b, a, root);
        assertEquals(List.of(orphan, root, b, a, child), BasicWarehouseServiceImpl.preorder(sorted));
        assertEquals(List.of(orphan, child, b, a, root), sorted);
        assertEquals(List.of(root, a, child, b), BasicWarehouseServiceImpl.preorder(List.of(root, a, b, child)));
    }

    private static BasicWarehouseEntity node(Long id, Long parentId) {
        var warehouse = new BasicWarehouseEntity();
        warehouse.setId(id);
        warehouse.setParentId(parentId);
        return warehouse;
    }
}
