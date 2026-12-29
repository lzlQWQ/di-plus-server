package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.boot.module.business.order.domain.dto.ProductionSnapshotPatch;
import com.diluxue.diplus.boot.module.business.order.domain.entity.ProductionMilestoneEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.ProductionSnapshotEntity;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.BeanWrapperImpl;
import static com.diluxue.diplus.boot.module.business.order.service.OrderReferences.check;

/** 生产订单私有明细的统一增删改，单头范围与乐观锁由订单服务统一把关。 */
final class ProductionSection<E extends ProductionSnapshotEntity, P extends ProductionSnapshotPatch> {
    private final BaseMapper<E> mapper;
    private final FieldAccess fields;
    /** 单头组权限。 */
    private final String group;
    /** 子表字段资源。 */
    private final String resource;
    /** 删除行必须具备的核心字段修改权。 */
    private final String removal;
    /** 仅允许接收这些业务字段。 */
    private final List<String> keys;
    /** 写入实体类型。 */
    private final Class<E> type;
    /** 局部更新类型。 */
    private final Class<P> patchType;
    /** 关联键属性到权限字段编码的映射（如 nodeId 共用 nodeName 权限）。 */
    private final Map<String, String> permissionAliases;

    /** 使用每组显式白名单，避免跨表写入审计字段或来源快照。 */
    ProductionSection(BaseMapper<E> mapper, FieldAccess fields, String group, String resource,
                      String removal, Class<E> type, Class<P> patchType, List<String> keys) {
        this(mapper, fields, group, resource, removal, type, patchType, keys, Map.of());
    }

    /**
     * 构造带字段权限别名映射的生产订单子表处理器。
     *
     * 执行流程：步骤一 -> 保存映射器、权限注册表与组资源配置 ->
     * 步骤二 -> 保存可写白名单与属性权限别名映射。
     *
     * @param mapper            子表 MyBatis-Plus Mapper
     * @param fields            字段权限注册表
     * @param group             单头分组字段编码
     * @param resource          子表字段权限资源编码
     * @param removal           删除行所需核心字段编码
     * @param type              持久化实体类型
     * @param patchType         局部更新 DTO 类型
     * @param keys              允许写入的实体属性白名单
     * @param permissionAliases 属性名到对应权限字段编码的别名映射
     */
    ProductionSection(BaseMapper<E> mapper, FieldAccess fields, String group, String resource,
                      String removal, Class<E> type, Class<P> patchType, List<String> keys,
                      Map<String, String> permissionAliases) {
        this.mapper = mapper;
        this.fields = fields;
        this.group = group;
        this.resource = resource;
        this.removal = removal;
        this.type = type;
        this.patchType = patchType;
        this.keys = keys;
        this.permissionAliases = permissionAliases == null ? Map.of() : Map.copyOf(permissionAliases);
    }

    /** 只按已授权的单头主键装载。 */
    List<E> load(Long orderId) {
        return mapper.selectList(Wrappers.lambdaQuery(type).eq(E::getOrderId, orderId).orderByAsc(E::getPositionNo));
    }

    /** 新增订单和编辑追加均校验新增授权，无权的非必填值不落库。 */
    E newRow(Object source) {
        var value = BeanUtil.copy(source, type);
        value.setId(null);
        var properties = new BeanWrapperImpl(value);
        for (String key : keys) {
            // 关联主键与展示名称共用同一权限项时按映射键复核新增写权
            String permKey = permissionAliases.getOrDefault(key, key);
            if (!fields.canEdit(resource + "Create", permKey)) properties.setPropertyValue(key, null);
        }
        return value;
    }

    /** 校验明确删除行所需核心字段修改权。 */
    void requireRemovalPermission() {
        fields.requireEdit(resource, removal);
    }

    /** 合并单条已有行的有权修改属性，返回保留原不可写列的新副本。 */
    E mergeSingle(E original, P patch) {
        var value = BeanUtil.copy(original, type);
        BeanUtil.copyProperties(fields.merge(BeanUtil.copy(original, patchType), patch), value);
        return value;
    }

    /** 采购单不接收生产特有数据。 */
    List<E> create(List<?> submitted, boolean production) {
        if (submitted == null || submitted.isEmpty()) return null;
        check(production, "采购单不支持生产快照");
        fields.requireEdit("fabricPurchaseCreate", group);
        return submitted.stream().map(this::newRow).toList();
    }

    /** 校验单头组，省略组或无编辑权时保留原始记录。 */
    boolean editing(Object input, List<P> submitted, boolean production) {
        if (!fields.submitted(input, group) || !fields.canEdit("fabricPurchase", group)) return false;
        check(submitted != null, "生产快照应提交列表");
        check(production || submitted.isEmpty(), "采购单不支持生产快照");
        return production;
    }

    /** 只允许修改本单原有主键一次，删行还需核心字段修改权。 */
    List<E> merge(List<P> submitted, List<E> existing) {
        var prior = existing.stream().collect(Collectors.toMap(E::getId, Function.identity()));
        var rows = new ArrayList<E>();
        for (var patch : submitted) {
            if (patch.getId() == null) {
                rows.add(newRow(patch));
                continue;
            }
            var original = prior.remove(patch.getId());
            check(original != null, "生产快照重复或不属于此单据");
            var value = BeanUtil.copy(original, type);
            BeanUtil.copyProperties(fields.merge(BeanUtil.copy(original, patchType), patch), value);
            // 换款或换料不能把不可见的单价、配比或尺寸静默挪到另一来源。
            if (keys.contains("itemId")) {
                var before = new BeanWrapperImpl(original);
                var after = new BeanWrapperImpl(value);
                if (!Objects.equals(before.getPropertyValue("itemId"), after.getPropertyValue("itemId"))
                        || keys.contains("materialId") && !Objects.equals(before.getPropertyValue("materialId"), after.getPropertyValue("materialId"))) {
                    for (String key : keys)
                        if (before.getPropertyValue(key) != null) fields.requireEdit(resource, key);
                }
            }
            rows.add(value);
        }
        if (!prior.isEmpty()) fields.requireEdit(resource, removal);
        return rows;
    }

    /** 实体版本及单头主键双重约束，未发生差异的行不改审计信息。 */
    void save(Long orderId, List<E> rows, List<E> existing) {
        if (rows == null) return;
        if (existing == null) existing = List.of();
        if (ProductionMilestoneEntity.class.equals(type)) {
            // 仅周期节点表存在 uk_auto_row 唯一约束，按先删、再解绑置 NULL、后更新与新增三步落库
            saveMilestonesOrdered(orderId, rows, existing);
            return;
        }
        var prior = existing.stream().collect(Collectors.toMap(E::getId, Function.identity()));
        int index = 0;
        for (var row : rows) {
            row.setOrderId(orderId);
            row.setPositionNo(++index);
            if (row.getId() == null) {
                check(mapper.insert(row) == 1, "新增生产快照失败");
            } else if (!row.equals(prior.remove(row.getId()))) {
                row.setUpdateBy(null);
                row.setUpdateTime(null);
                check(mapper.update(row, Wrappers.lambdaUpdate(type).eq(E::getOrderId, orderId)
                        .eq(E::getId, row.getId())) == 1, "生产快照已更新，请刷新");
            }
        }
        if (!prior.isEmpty()) {
            check(mapper.delete(Wrappers.lambdaQuery(type).eq(E::getOrderId, orderId)
                    .in(E::getId, prior.keySet())) == prior.size(), "生产快照已更新，请刷新");
        }
    }

    /**
     * 按防撞唯一键 uk_auto_row 的严格顺序持久化周期节点明细。
     *
     * 执行流程：步骤一 -> 先为最终完整行列表统一分配 orderId 与最终 positionNo，并找出明确待删除行 ->
     * 步骤二 -> 先逻辑删除获准移除的行，触发生成列 active_workflow_row_id 置为 NULL ->
     * 步骤三 -> 再将解除自动身份的旧行（原 workflowRowId 非空而新值为空）显式更新 workflow_row_id = NULL ->
     * 步骤四 -> 最后更新其余变化行并插入新增行，任一步影响行数不符立即抛异常回滚整单。
     *
     * @param orderId  所属生产订单主键
     * @param rows     按最终展示顺序排列的完整待保存行列表
     * @param existing 事务内先前读取的已有行列表
     */
    @SuppressWarnings("unchecked")
    private void saveMilestonesOrdered(Long orderId, List<E> rows, List<E> existing) {
        // 按行主键索引已有记录，用于识别删除行、解绑行与实际变化行
        Map<Long, E> prior = existing.stream().collect(Collectors.toMap(E::getId, Function.identity()));
        // 收集本次保留下来的已有行主键，差集即为明确待逻辑删除行
        Set<Long> keptIds = new HashSet<>();
        int index = 0;
        for (E row : rows) {
            row.setOrderId(orderId);
            row.setPositionNo(++index);
            if (row.getId() != null) {
                keptIds.add(row.getId());
            }
        }
        // 第一步：先逻辑删除获准移除的已有行，释放其可能占用的 active_workflow_row_id
        List<Long> removedIds = existing.stream()
                .map(E::getId)
                .filter(id -> !keptIds.contains(id))
                .toList();
        if (!removedIds.isEmpty()) {
            check(mapper.delete(Wrappers.lambdaQuery(type)
                    .eq(E::getOrderId, orderId)
                    .in(E::getId, removedIds)) == removedIds.size(), "生产快照已更新，请刷新");
        }

        // 第二步：再将解除自动身份的旧行显式通过 LambdaUpdateWrapper 置 workflow_row_id = NULL（不推进版本、不重复 SET 列），释放唯一索引槽位
        for (E row : rows) {
            if (row.getId() == null) continue;
            ProductionMilestoneEntity oldMilestone = (ProductionMilestoneEntity) prior.get(row.getId());
            ProductionMilestoneEntity nextMilestone = (ProductionMilestoneEntity) row;
            if (oldMilestone != null && oldMilestone.getWorkflowRowId() != null
                    && nextMilestone.getWorkflowRowId() == null) {
                LambdaUpdateWrapper<ProductionMilestoneEntity> releaseWrapper = Wrappers.lambdaUpdate(ProductionMilestoneEntity.class)
                        .eq(ProductionMilestoneEntity::getOrderId, orderId)
                        .eq(ProductionMilestoneEntity::getId, row.getId())
                        .eq(oldMilestone.getVersion() != null, ProductionMilestoneEntity::getVersion, oldMilestone.getVersion())
                        .set(ProductionMilestoneEntity::getWorkflowRowId, null);
                check(mapper.update(null, (LambdaUpdateWrapper<E>) releaseWrapper) == 1, "生产快照已更新，请刷新");
            }
        }

        // 第三步：最后统一执行变化行的带实体更新（触发 @Version 递增、自动填充与 FieldStrategy.ALWAYS 写空列），并插入新增行取得真实雪花主键
        for (E row : rows) {
            if (row.getId() == null) {
                check(mapper.insert(row) == 1, "新增生产快照失败");
            } else if (!row.equals(prior.get(row.getId()))) {
                updateMilestoneRow(orderId, row);
            }
        }
    }

    /**
     * 执行单条周期节点记录的带实体更新，触发 @Version 乐观锁与审计自动填充，并在更新后恢复行主键供动态列对齐。
     *
     * 执行流程：步骤一 -> 构造带 orderId 与行主键过滤条件的更新包装器 ->
     * 步骤二 -> 清空审计字段与实体主键后调用 mapper.update(row, wrapper)（依赖实体 FieldStrategy.ALWAYS 安全写空列），finally 恢复主键。
     *
     * @param orderId 所属生产订单主键
     * @param row     待更新的周期节点实体
     */
    @SuppressWarnings("unchecked")
    private void updateMilestoneRow(Long orderId, E row) {
        // 暂存原行主键并在更新前清空实体主键，遵守单表带实体更新规范且更新后恢复供 saveRows 取用
        Long rowId = row.getId();
        LambdaUpdateWrapper<ProductionMilestoneEntity> wrapper = Wrappers.lambdaUpdate(ProductionMilestoneEntity.class)
                .eq(ProductionMilestoneEntity::getOrderId, orderId)
                .eq(ProductionMilestoneEntity::getId, rowId);
        row.setUpdateBy(null);
        row.setUpdateTime(null);
        row.setId(null);
        try {
            check(mapper.update(row, (LambdaUpdateWrapper<E>) wrapper) == 1, "生产快照已更新，请刷新");
        } finally {
            row.setId(rowId);
        }
    }

    /** 随单头逻辑删除。 */
    void delete(Long orderId) {
        mapper.delete(Wrappers.lambdaQuery(type).eq(E::getOrderId, orderId));
    }
}
