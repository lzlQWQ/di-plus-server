package com.diluxue.diplus.base.common.domain;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 已解析数据权限范围值对象单元测试（部门维度）。
 *
 * @author lzl
 */
class ResolvedDataScopeTest {

    @Test
    void departmentScopeCopiesIdsAndProvidesBeanGetters() {
        List<Long> sourceDepartmentIds = new ArrayList<>(List.of(11L, 12L));
        ResolvedDataScope resolvedDataScope = new ResolvedDataScope(
                ResolvedDataScope.Kind.DEPARTMENTS, 1L, sourceDepartmentIds);

        sourceDepartmentIds.add(13L);

        assertEquals(ResolvedDataScope.Kind.DEPARTMENTS, resolvedDataScope.getKind());
        assertEquals(List.of(11L, 12L), resolvedDataScope.getDepartmentIds());
        assertEquals(1L, resolvedDataScope.getUserId());
        assertNull(resolvedDataScope.getDepartmentId());
        List<Long> exposedIds = resolvedDataScope.getDepartmentIds();
        assertThrows(UnsupportedOperationException.class, () -> exposedIds.add(14L));
    }

    @Test
    void selfScopeSupportsOptionalDepartmentBoundary() {
        ResolvedDataScope plainSelfScope = new ResolvedDataScope(
                ResolvedDataScope.Kind.SELF, 10L, List.of());
        assertEquals(ResolvedDataScope.Kind.SELF, plainSelfScope.getKind());
        assertNull(plainSelfScope.getDepartmentId());

        ResolvedDataScope deptSelfScope = new ResolvedDataScope(
                ResolvedDataScope.Kind.SELF, 20L, List.of(), 88L);
        assertEquals(ResolvedDataScope.Kind.SELF, deptSelfScope.getKind());
        assertEquals(88L, deptSelfScope.getDepartmentId());
    }

    /**
     * 验证本人与授权部门并存范围（SELF_OR_DEPARTMENTS）复制不可变部门集合并拒绝非法参数。
     *
     * 执行流程：步骤一 -> 构造 SELF_OR_DEPARTMENTS 并修改原集合验证隔离与不可变性 ->
     * 步骤二 -> 验证空部门、重复部门、非正数部门与附带 departmentId 均被拒绝。
     */
    @Test
    void selfOrDepartmentsCopiesImmutableIdsAndValidatesInvariants() {
        List<Long> sourceDepartmentIds = new ArrayList<>(List.of(21L, 22L));
        ResolvedDataScope scope = new ResolvedDataScope(
                ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, 7L, sourceDepartmentIds);
        sourceDepartmentIds.add(23L);

        assertEquals(ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, scope.getKind());
        assertEquals(7L, scope.getUserId());
        assertEquals(List.of(21L, 22L), scope.getDepartmentIds());
        assertNull(scope.getDepartmentId());
        List<Long> exposedIds = scope.getDepartmentIds();
        assertThrows(UnsupportedOperationException.class, () -> exposedIds.add(24L));

        assertThrows(IllegalArgumentException.class,
                () -> new ResolvedDataScope(ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, 7L, List.of()));
        assertThrows(IllegalArgumentException.class,
                () -> new ResolvedDataScope(ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, 7L, List.of(21L, 21L)));
        assertThrows(IllegalArgumentException.class,
                () -> new ResolvedDataScope(ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, 7L, List.of(0L)));
        assertThrows(IllegalArgumentException.class,
                () -> new ResolvedDataScope(ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, 7L, List.of(21L), 88L));
    }

    @Test
    void invalidFieldCombinationsAreRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 1L, List.of(2L)));
        assertThrows(IllegalArgumentException.class,
                () -> new ResolvedDataScope(ResolvedDataScope.Kind.DEPARTMENTS, 1L, List.of()));
        assertThrows(IllegalArgumentException.class,
                () -> new ResolvedDataScope(ResolvedDataScope.Kind.DEPARTMENTS, 1L, List.of(5L, 5L)));
        assertThrows(IllegalArgumentException.class,
                () -> new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of(), 9L));
        assertThrows(IllegalArgumentException.class,
                () -> new ResolvedDataScope(ResolvedDataScope.Kind.NONE, null, List.of()));
        assertThrows(IllegalArgumentException.class,
                () -> new ResolvedDataScope(null, 1L, List.of()));
    }

    /** 执行流程：构造授权 -> 核对只读副本与部门互斥 -> 拒绝重复、非正和空主键。 */
    @Test
    void warehouseScopeIsIndependentAndImmutable() {
        // 指定仓库必须与部门条件互斥。
        List<Long> ids = new ArrayList<>(List.of(9L));
        ResolvedDataScope scope = new ResolvedDataScope(ResolvedDataScope.Kind.WAREHOUSES, 1L, List.of(), null, ids);
        ids.clear();
        assertEquals(List.of(9L), scope.getWarehouseIds());
        assertThrows(UnsupportedOperationException.class, () -> scope.warehouseIds().clear());
        assertThrows(IllegalArgumentException.class,
                () -> new ResolvedDataScope(ResolvedDataScope.Kind.WAREHOUSES, 1L, List.of(1L), null, List.of(2L)));
        assertThrows(IllegalArgumentException.class,
                () -> new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of(), null, List.of(2L)));
        for (List<Long> invalid : List.of(List.<Long>of(), List.of(0L), List.of(7L, 7L))) {
            assertThrows(IllegalArgumentException.class,
                    () -> new ResolvedDataScope(ResolvedDataScope.Kind.WAREHOUSES, 1L, List.of(), null, invalid));
        }
    }
}
