package com.diluxue.diplus.boot.module.business.basic.warehouse.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.aop.WarehouseAuditAccess;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.domain.DataChangeLogFieldChange;
import com.diluxue.diplus.base.module.support.datachangelog.domain.vo.DataChangeLogVO;
import com.diluxue.diplus.boot.module.business.basic.location.dao.BasicLocationDao;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 库位主档及关系快照。仓库与库位共用同一日志读取边界。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Component
@RequiredArgsConstructor
public class WarehouseSnapshotProvider implements DataChangeLogSnapshotProvider, WarehouseAuditAccess {

    /** 业务字段目录，与范围代码和日志类型分开。 */
    private static final String WAREHOUSE = "basicWarehouse";
    /** 库位字段目录。 */
    private static final String LOCATION = "basicLocation";
    /** 关联显示值沿用归属字段的查看权，不允许直接输出关联主键。 */
    private static final Map<String, String> REFERENCES = Map.of(
            "parentLabel", "parentId", "customerLabel", "customerId", "customerCodeLabel", "customerId",
            "companyLabel", "companyId", "departmentLabel", "departmentId", "warehouseInLabel", "warehouseInId",
            "locationInLabel", "locationInId", "warehouseLabel", "warehouseId");

    private final BasicWarehouseDao warehouses;
    private final BasicLocationDao locations;
    private final MaterialItemDao materials;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final FieldAccess access;

    /** 执行流程：仅认领库位 -> 仓库实体快照由仓库 DAO 提供。 */
    @Override
    public boolean supports(int businessType) {
        return businessType == DataChangeLogBusinessTypeEnum.BASIC_LOCATION_VALUE;
    }

    /** 执行流程：缺少仓库查询权时返回空 -> 否则按当前账户解析查询及操作并集。 */
    @Override
    public ResolvedDataScope readScope() {
        // 操作范围不单独赋予业务菜单权限。
        return StpAdminUtil.getLogic().hasPermission("basic:warehouse:query")
                ? resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY) : null;
    }

    /** 执行流程：检查库位查询动作 -> 交给日志 SQL 叠加仓库范围。 */
    @Override
    public boolean canQueryLocation() {
        // 只有仓库查询权时不能读取库位记录。
        return StpAdminUtil.getLogic().hasPermission("basic:location:query");
    }

    /**
     * 执行流程：读实体，缺失返回空 -> 读取登记的业务值 -> 以稳定关联键比较多选，独立保留当时名称和编码。
     * @param id 库位主键
     * @return 供审计切面计算差异的原始值，不按写入者的查看权缩减
     */
    @Override
    public Object snapshot(Long id) {
        // 库位不存在时不能制造仅含关系的快照。
        var row = locations.selectById(id);
        if (row == null) return null;
        // 仅比较业务值，排除排序键、版本号和审计人员主键。
        Map<String, String> snapshot = new LinkedHashMap<>();
        // 按字段目录读取实体实际有的属性，不将显示模型混入审计。
        var bean = new BeanWrapperImpl(row);
        for (var field : access.catalog()) {
            // 跳过另行记录归属标签的仓库和非实体字段。
            String key = field.fieldCode();
            if (!LOCATION.equals(field.resourceCode()) || !field.editable() || "warehouseId".equals(key)
                    || !bean.isReadableProperty(key)) continue;
            // 明确保留 false 与 0。
            Object value = bean.getPropertyValue(key);
            if (value != null) snapshot.put(key, value.toString());
        }
        // 关联切换必须比较主键，不能只按可能相同的名称判断。
        var owner = warehouses.selectById(row.getWarehouseId());
        snapshot.put("warehouseLabel", owner.getId() + ":" + owner.getName());
        // 前三段为来源、稳定主键和标签列，其后是未拆分的完整文本。
        for (String label : locations.auditLabels(id)) {
            // 以关联为键而非列表下标，移除一项不会使之后所有行都被记为变化。
            String[] parts = label.split(":", 4);
            // 最后一段是完整的历史文本，其余部分为稳定的关系键。
            snapshot.put(parts[0] + ":" + parts[1] + ":" + parts[2], parts[3]);
        }
        return snapshot;
    }

    /**
     * 执行流程：去除原始快照 -> 无详情权限时只留摘要 -> 逐项裁剪普通值、单选及多选的历史标签。
     * @param row 已在 SQL 层通过所属仓库检查的记录
     */
    @Override
    public void filter(DataChangeLogVO row) {
        // 不允许通过原始快照、扩展内容或标题绕过字段授权。
        row.setBeforeData(null);
        row.setAfterData(null);
        row.setExtensionData(null);
        row.setTargetDataName(null);
        // 摘要不显示包含内部字段在内的变更总数。
        row.setChangeSummary(row.getOperation());
        if (!StpAdminUtil.getLogic().hasPermission("support:dataChangeLog:detail")) {
            row.setChangeDetail(null);
            return;
        }
        // 仅处理结构化差异，不能用当前的业务名称补写旧日志。
        var detail = row.getChangeDetail();
        if (detail == null || detail.getFields() == null) return;
        // 两类档案的同名字段使用各自的目录。
        String resource = supports(row.getBusinessType()) ? LOCATION : WAREHOUSE;
        // 批量复核本条变更涉及的辅料，过滤移出当前范围的原值。
        Set<Long> visibleItems = visibleAccessories(detail.getFields());
        // 只保留两侧至少有一个获准值的差异。
        List<DataChangeLogFieldChange> visible = new ArrayList<>();
        for (var change : detail.getFields()) {
            // 多选的内部键和单选的主键前缀都不能直接交给页面。
            String key = change.getField();
            if (key.contains(":")) {
                // 多选仅表示成员增减，不显示内部键。
                if (!showMember(change, visibleItems)) continue;
            } else if (REFERENCES.containsKey(key)) {
                // 移仓前后的两侧必须各自判断。
                String field = REFERENCES.get(key);
                if (!access.canView(resource, field)) continue;
                change.setBefore(reference(key, change.getBefore()));
                change.setAfter(reference(key, change.getAfter()));
                if (change.getBefore() == null && change.getAfter() == null) continue;
                change.setField(field);
            } else if (REFERENCES.containsValue(key) || "createBy".equals(key) || "updateBy".equals(key)
                    || !access.canView(resource, key)) {
                continue;
            }
            // 使用授权目录的中文标签，避免将快照的内部属性名暴露给读者。
            change.setLabel(access.definition(resource, change.getField()).fieldName());
            visible.add(change);
        }
        // 覆盖原集合，不允许序列化未过滤的值。
        detail.setFields(visible);
    }

    /** 执行流程：缺少来源查询或组查看权时返回空集 -> 按辅料档案范围查询可见主键。 */
    private Set<Long> visibleAccessories(List<DataChangeLogFieldChange> changes) {
        // 只有库位快照包含辅料多选。
        Set<Long> ids = changes.stream().map(DataChangeLogFieldChange::getField)
                .filter(key -> key.startsWith("accessoryIds:")).map(key -> Long.valueOf(key.split(":", 3)[1]))
                .collect(Collectors.toSet());
        if (ids.isEmpty() || !access.canView(LOCATION, "accessoryIds")
                || !StpAdminUtil.getLogic().hasPermission("material:accessory:query")) return Set.of();
        // 显式指定辅料，不使用日志请求的控制器推断物料类别。
        var query = Wrappers.lambdaQuery(MaterialItemEntity.class).select(MaterialItemEntity::getId)
                .eq(MaterialItemEntity::getAccessoryFlag, true).in(MaterialItemEntity::getId, ids);
        // 过滤条件同时包含档案类别、未删除、本人或部门授权。
        return materials.selectList(scopes.query(query, MaterialArchive.ACCESSORY.scope, MaterialItemEntity::getDepartmentId))
                .stream().map(MaterialItemEntity::getId).collect(Collectors.toSet());
    }

    /** 执行流程：复核多选组和来源范围 -> 优先展示名称，仅有编码权改用编码 -> 去除内部键。 */
    private boolean showMember(DataChangeLogFieldChange change, Set<Long> visibleItems) {
        // 解析写入时记录的关系类型、主键和标签列。
        String[] key = change.getField().split(":", 3);
        if (!access.canView(LOCATION, key[0])) return false;
        // 客户为企业共享，辅料还须有 202 范围。
        boolean customer = "customerIds".equals(key[0]);
        if (customer ? !StpAdminUtil.getLogic().hasPermission("customer:archive:query")
                : !visibleItems.contains(Long.valueOf(key[1]))) return false;
        // 同一成员只显示一列可读标签。
        String source = customer ? "customer" : MaterialArchive.ACCESSORY.resource;
        if (!access.canView(source, key[2]) || ("code".equals(key[2]) && access.canView(source, "name"))) return false;
        // 只输出多选字段名。
        change.setField(key[0]);
        return true;
    }

    /** 执行流程：分离历史来源键与标签 -> 检查当前业务及来源字段权限 -> 无权时丢弃该侧值。 */
    private String reference(String key, String value) {
        if (value == null) return null;
        // 只切分一次，名称本身允许包含冒号。
        int boundary = value.indexOf(':');
        // 来源键只用于判权，不下发给日志使用者。
        Long id = Long.valueOf(value.substring(0, boundary));
        // 只有该来源允许的标签才可展示。
        boolean allowed = switch (key) {
            case "customerLabel" -> StpAdminUtil.getLogic().hasPermission("customer:archive:query")
                    && access.canView("customer", "name");
            case "customerCodeLabel" -> StpAdminUtil.getLogic().hasPermission("customer:archive:query")
                    && !access.canView("customer", "name") && access.canView("customer", "code");
            case "departmentLabel" -> StpAdminUtil.getLogic().hasPermission("system:department:query");
            case "companyLabel" -> StpAdminUtil.getLogic().hasPermission("basic:company:query")
                    && access.canView("basicCompany", "name");
            case "locationInLabel" -> canQueryLocation() && access.canView(LOCATION, "name")
                    && mayRead(locations.auditWarehouseId(id));
            case "warehouseLabel", "parentLabel", "warehouseInLabel" ->
                    access.canView(WAREHOUSE, "name") && mayRead(id);
            default -> false;
        };
        // 已授权时使用原名称，绝不回查当前值替换。
        return allowed ? value.substring(boundary + 1) : null;
    }

    /** 执行流程：解析当前可查仓库 -> 只有全部或显式指定的仓库可见。 */
    private boolean mayRead(Long id) {
        if (id == null) return false;
        // 不沿仓库父子关系扩大权限。
        var scope = readScope();
        return scope != null && (scope.kind() == ResolvedDataScope.Kind.ALL || scope.warehouseIds().contains(id));
    }
}
