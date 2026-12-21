package com.diluxue.diplus.base.common.domain;

import lombok.extern.slf4j.Slf4j;

import java.util.List;

/**
 * 已解析的数据权限范围。
 *
 * <p>通过互斥的范围类型承载全量、拒绝、本人和指定部门集合，并在构造时固定不可变状态。</p>
 *
 * @param kind 数据权限范围类型
 * @param userId 已通过数据库验证的当前用户标识，所有范围均必须设置
 * @param departmentIds 部门范围对应的部门标识集合，仅 {@link Kind#DEPARTMENTS} 可设置非空集合
 * @param departmentId 本人范围所属部门边界，仅 {@link Kind#SELF} 允许设置
 * @author lzl
 * @since 2026/12/18
 */
@Slf4j
public record ResolvedDataScope(Kind kind, Long userId, List<Long> departmentIds, Long departmentId) {

    /**
     * 创建不携带本人部门边界的数据权限范围。
     *
     * @param kind 数据权限范围类型
     * @param userId 已验证的当前用户标识
     * @param departmentIds 部门标识集合；非 {@link Kind#DEPARTMENTS} 范围传空集合
     */
    public ResolvedDataScope(Kind kind, Long userId, List<Long> departmentIds) {
        this(kind, userId, departmentIds, null);
    }

    /**
     * 校验并固定部门及本人边界。
     */
    public ResolvedDataScope {
        if (kind == null) {
            throw invalidScope(null, "数据权限范围类型不能为空");
        }
        if (userId == null || userId <= 0L) {
            throw invalidScope(kind, "当前用户标识必须为正数");
        }
        if (departmentIds == null) {
            throw invalidScope(kind, "部门集合不能为null");
        }
        if (Kind.DEPARTMENTS == kind) {
            long distinctCount = departmentIds.stream().distinct().count();
            if (departmentIds.isEmpty()
                    || departmentIds.stream().anyMatch(id -> id == null || id <= 0L)
                    || distinctCount != departmentIds.size()) {
                throw invalidScope(kind, "部门范围必须包含有效且不重复的部门标识");
            }
        } else if (!departmentIds.isEmpty()) {
            throw invalidScope(kind, "非部门范围不能包含部门集合");
        }
        if (departmentId != null && (departmentId <= 0L || Kind.SELF != kind)) {
            throw invalidScope(kind, "本人范围所属部门标识配置非法");
        }
        departmentIds = List.copyOf(departmentIds);
    }

    public Kind getKind() {
        return kind;
    }

    public Long getUserId() {
        return userId;
    }

    public List<Long> getDepartmentIds() {
        return departmentIds;
    }

    public Long getDepartmentId() {
        return departmentId;
    }

    private static IllegalArgumentException invalidScope(Kind kind, String message) {
        IllegalArgumentException exception = new IllegalArgumentException(message);
        log.error("#数据权限 - #范围校验失败, #kind: {}", kind, exception);
        return exception;
    }

    /**
     * 数据权限范围类型。
     */
    public enum Kind {
        /** 可访问全部数据。 */
        ALL,
        /** 拒绝访问任何数据。 */
        NONE,
        /** 仅可访问本人数据。 */
        SELF,
        /** 仅可访问指定部门集合数据。 */
        DEPARTMENTS
    }
}
