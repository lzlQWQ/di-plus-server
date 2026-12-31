package com.diluxue.diplus.base.common.domain;

import lombok.extern.slf4j.Slf4j;

import java.util.List;

/**
 * 已解析的数据权限范围。
 *
 * <p>通过互斥的范围类型承载全量、拒绝、本人、指定部门集合、本人与部门并存范围及指定仓库，并在构造时固定不可变状态。</p>
 *
 * @param kind 数据权限范围类型
 * @param userId 已通过数据库验证的当前用户标识，所有范围均必须设置
 * @param departmentIds 部门范围对应的部门标识集合，仅 {@link Kind#DEPARTMENTS} 与 {@link Kind#SELF_OR_DEPARTMENTS} 可设置非空集合
 * @param departmentId 本人范围所属部门边界，仅 {@link Kind#SELF} 允许设置
 * @param warehouseIds 指定仓库集合，仅 WAREHOUSES 可非空
 * @author lzl
 * @since 2026/12/18
 */
@Slf4j
public record ResolvedDataScope(Kind kind, Long userId, List<Long> departmentIds, Long departmentId,
                                List<Long> warehouseIds, ReadLinks links, ProductStage productStage) {
    /** 旧构造仅代表归属范围，不能据此放行真实款号。 */
    public ResolvedDataScope(Kind kind, Long userId, List<Long> departmentIds, Long departmentId,
                             List<Long> warehouseIds, ReadLinks links) {
        this(kind, userId, departmentIds, departmentId, warehouseIds, links, ProductStage.UNRESOLVED);
    }

    /** 款类来自服务端当前有效授权，与部门、本人、本人关联和仓库范围分别求交。 */
    public enum ProductStage {
        UNRESOLVED, NONE, FORMAL, DESIGN, BOTH;

        /** 仅对明确的持久化阶段或合法的新建阶段放行。 */
        public boolean allows(Boolean designFlag) {
            return designFlag != null && (this == BOTH || (designFlag ? this == DESIGN : this == FORMAL));
        }
    }

    /** 保留当前归属和本人关联，附加由权限解析器确定的款类。 */
    public ResolvedDataScope withProductStage(ProductStage stage) {
        return new ResolvedDataScope(kind, userId, departmentIds, departmentId, warehouseIds, links, stage);
    }

    /** 供 MyBatis 的条件片段获取可信款类范围。 */
    public ProductStage getProductStage() {
        return productStage;
    }

    /** 仅显式的业务查看入口携带，原写入范围与来源锁定不使用关联授权。 */
    public record ReadLinks(String resource, List<String> fields, List<String> dynamic) {
        public ReadLinks {
            fields = List.copyOf(fields);
            dynamic = List.copyOf(dynamic);
        }
    }

    public ResolvedDataScope(Kind kind, Long userId, List<Long> departmentIds, Long departmentId, List<Long> warehouseIds) {
        this(kind,userId,departmentIds,departmentId,warehouseIds,null);
    }

    /** 支撑模块只能向系统模块请求可信的员工范围，不接收浏览器传入的范围。 */
    public interface EmployeeNames {
        /** @return 具备姓名权时的员工范围，缺少姓名权时返回空并禁止姓名关联，解析异常向上传播 */
        ResolvedDataScope employeeNameScope();
    }


    /**
     * 创建不携带本人部门边界的数据权限范围。
     *
     * 执行流程：步骤一 -> 委托规范构造器完成参数校验，并将本人部门边界置空。
     *
     * @param kind 数据权限范围类型
     * @param userId 已验证的当前用户标识
     * @param departmentIds 部门标识集合；非部门类范围传空集合
     */
    public ResolvedDataScope(Kind kind, Long userId, List<Long> departmentIds) {
        this(kind, userId, departmentIds, null);
    }

    /**
     * 创建原部门业务范围。执行流程：传入空仓库集合 -> 由规范构造器校验边界。
     * @param kind 范围类型
     * @param userId 当前员工
     * @param departmentIds 授权部门
     * @param departmentId 本人归属部门
     */
    public ResolvedDataScope(Kind kind, Long userId, List<Long> departmentIds, Long departmentId) {
        this(kind, userId, departmentIds, departmentId, List.of());
    }

    /**
     * 校验并固定部门、仓库及本人边界。
     *
     * 执行流程：步骤一 -> 校验范围类型与当前用户标识为有效正数 ->
     * 步骤二 -> 校验部门集合在部门或本人并存范围内非空、为正数且无重复，其余范围必须为空 ->
     * 步骤三 -> 校验本人部门边界仅在 SELF 范围下允许设置正数，并冻结不可变部门集合。
     */
    public ResolvedDataScope {
        if (productStage == null) productStage = ProductStage.UNRESOLVED;
        if (kind == null) {
            throw invalidScope(null, "数据权限范围类型不能为空");
        }
        if (userId == null || userId <= 0L) {
            throw invalidScope(kind, "当前用户标识必须为正数");
        }
        if (departmentIds == null) {
            throw invalidScope(kind, "部门集合不能为null");
        }
        // 判断当前范围类型是否要求携带非空且不重复的授权部门集合
        boolean requiresDepartments = Kind.DEPARTMENTS == kind || Kind.SELF_OR_DEPARTMENTS == kind;
        if (requiresDepartments) {
            // 统计去重后的部门数量，确保授权部门集合不存在重复标识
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
        // 仓库范围只接受非空正数集合，其他范围不得夹带仓库。
        if (warehouseIds == null || (kind == Kind.WAREHOUSES) == warehouseIds.isEmpty()
                || warehouseIds.stream().anyMatch(id -> id == null || id <= 0L)
                || warehouseIds.stream().distinct().count() != warehouseIds.size()) {
            throw invalidScope(kind, "仓库范围必须独立配置有效且不重复的仓库标识");
        }
        // 防止构造后调用方追加授权。
        warehouseIds = List.copyOf(warehouseIds);
        // 冻结部门集合为不可变副本，防止构造后被外部修改
        departmentIds = List.copyOf(departmentIds);
    }

    /** 执行流程：直接返回不可变仓库集合，供 XML 表达式读取。 */
    public List<Long> getWarehouseIds() {
        return warehouseIds;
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
        DEPARTMENTS,
        /** 可访问本人记录或指定部门集合数据。 */
        SELF_OR_DEPARTMENTS,
        /** 只允许指定仓库及其直属库位。 */
        WAREHOUSES
    }
}
