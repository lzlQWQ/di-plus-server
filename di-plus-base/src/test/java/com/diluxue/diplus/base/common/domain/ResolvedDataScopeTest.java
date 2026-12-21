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
}
