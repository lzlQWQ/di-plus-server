package com.diluxue.diplus.boot.module.business.material.process.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.boot.module.business.material.process.dao.MaterialProcessCraftDao;
import com.diluxue.diplus.boot.module.business.material.process.dao.MaterialProcessLineDao;
import com.diluxue.diplus.boot.module.business.material.process.dao.MaterialProcessStepDao;
import com.diluxue.diplus.boot.module.business.material.process.domain.dto.MaterialProcessAddDTO;
import com.diluxue.diplus.boot.module.business.material.process.domain.dto.MaterialProcessUpdateDTO;
import com.diluxue.diplus.boot.module.business.material.process.domain.entity.MaterialProcessCraftEntity;
import com.diluxue.diplus.boot.module.business.material.process.domain.entity.MaterialProcessLineEntity;
import com.diluxue.diplus.boot.module.business.material.process.domain.entity.MaterialProcessStepEntity;
import com.diluxue.diplus.boot.module.business.material.process.domain.vo.MaterialProcessVO;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import static com.diluxue.diplus.boot.module.business.material.process.service.MaterialProcessSources.require;
import static com.diluxue.diplus.boot.module.business.material.process.service.MaterialProcessSources.check;
import static com.diluxue.diplus.boot.module.business.material.process.service.MaterialProcessSources.RESOURCE;

/**
 * 分别增删改工序、原料及工艺。父档锁和版本由工序服务持有，任何一步失败均回滚。
 * @author Codex
 * @since 2026/12/31
 */
@Service
@RequiredArgsConstructor
class MaterialProcessRows {
    private final MaterialProcessStepDao steps;
    private final MaterialProcessLineDao materials;
    private final MaterialProcessCraftDao crafts;
    private final FieldAccess fields;
    private final PageDesignService design;
    private final MaterialProcessReferences references;

    /** 同一次操作获得的完整快照。行号仅排序，同档案内关系只认实际主键。 */
    record Contents(List<MaterialProcessStepEntity> steps, List<MaterialProcessLineEntity> materials,
                    List<MaterialProcessCraftEntity> crafts) {
        /** 只接受当前锁定快照中已有的工序主键。 */
        Set<Long> stepIds() {
            return steps.stream().map(MaterialProcessStepEntity::getId).collect(Collectors.toSet());
        }
    }

    /** 已有行、实际写入行、动态值对齐保存。只有新建行的原键允许为空。 */
    private static final class Changes {
        /** 行级扩展更新，保留调用顺序。 */
        private final List<DetailColumn> rows = new ArrayList<>();
        /** 已持久化的旧行，新增行用空占位。 */
        private final List<Long> before = new ArrayList<>();
        /** 由服务端分配或确认的行键。 */
        private final List<Long> after = new ArrayList<>();

        /** 校验保存后确实取得行主键，供动态列原子更新。 */
        void add(DetailColumn row, Long from, Long to) {
            check(to != null && to > 0, "未取得工序明细行主键");
            rows.add(row);
            before.add(from);
            after.add(to);
        }
    }

    /** 依固定顺序查询，避免按序号或名称定位同名行。 */
    Contents read(Long id, boolean lock) {
        // 加工工序只读取该父档案未被逻辑删除的行。
        var stepsQuery = Wrappers.lambdaQuery(MaterialProcessStepEntity.class)
                .eq(MaterialProcessStepEntity::getProcessId, id)
                .orderByAsc(MaterialProcessStepEntity::getSeq).orderByAsc(MaterialProcessStepEntity::getId);
        if (lock) stepsQuery.last("FOR UPDATE");
        // 加工用料只读取该父档案未被逻辑删除的行。
        var materialsQuery = Wrappers.lambdaQuery(MaterialProcessLineEntity.class)
                .eq(MaterialProcessLineEntity::getProcessId, id)
                .orderByAsc(MaterialProcessLineEntity::getSeq).orderByAsc(MaterialProcessLineEntity::getId);
        if (lock) materialsQuery.last("FOR UPDATE");
        // 工艺明细只读取该父档案未被逻辑删除的行。
        var craftsQuery = Wrappers.lambdaQuery(MaterialProcessCraftEntity.class)
                .eq(MaterialProcessCraftEntity::getProcessId, id)
                .orderByAsc(MaterialProcessCraftEntity::getSeq).orderByAsc(MaterialProcessCraftEntity::getId);
        if (lock) craftsQuery.last("FOR UPDATE");
        return new Contents(steps.selectList(stepsQuery), materials.selectList(materialsQuery), crafts.selectList(craftsQuery));
    }

    /** 当前字段及写权限共同控制旧行，不可借新增权清除受限的原值。 */
    private void editable(String field, Object value, boolean creating) {
        if (value != null) {
            require(fields.canView(RESOURCE, field) && fields.canEdit(creating ? RESOURCE + "Create" : RESOURCE, field));
        }
    }

    /** 变更集合为空时保留全部原行。 */
    private static <T> List<T> list(List<T> values) {
        return values == null ? List.of() : values;
    }

    /** 先审查组和每个真实行主键，再对同一事务内的数据库快照做完备校验。 */
    Contents save(Long id, Contents original, MaterialProcessUpdateDTO input) {
        // 关联来源已撤权时，不得修改或通过删除绕过。
        references.verify(original, false);
        var anchors = original.stepIds();
        saveMaterials(id, original.materials(), input, anchors);
        saveCrafts(id, original.crafts(), input, anchors);
        saveSteps(id, original.steps(), input);
        return verify(id);
    }

    /** 删除时同样经过每行原归属、受限字段和动态列检查，不执行无条件整表删除。 */
    void clear(Long id, Contents original) {
        var changes = new MaterialProcessUpdateDTO();
        changes.setDeletedSteps(original.steps().stream().map(MaterialProcessStepEntity::getId).toList());
        changes.setDeletedMaterials(original.materials().stream().map(MaterialProcessLineEntity::getId).toList());
        changes.setDeletedCrafts(original.crafts().stream().map(MaterialProcessCraftEntity::getId).toList());
        save(id, original, changes);
    }

    /** 校验事务内最终状态，不能仅验证请求包含的少量行。 */
    Contents verify(Long id) {
        var saved = read(id, true);
        MaterialProcessValidation.validate(saved.steps(), saved.materials(), saved.crafts());
        references.verify(saved, true);
        return saved;
    }

    /** 同步阶段先复制工序并取得真实键，再映射来源工序下的原料和工艺。 */
    void copy(Long id, Contents original, MaterialProcessVO source) {
        // 覆盖旧档案前必须具备完整的读取和删除权限。
        clear(id, original);
        var insert = new MaterialProcessUpdateDTO();
        insert.setNewSteps(BeanUtil.copyList(source.getSteps(), MaterialProcessAddDTO.Step.class));
        var mapped = saveSteps(id, List.of(), insert);
        check(mapped.size() == source.getSteps().size(), "同步工序数量出现变化");
        // 映射顺序严格遵从来源 List，避免按名称关联到错误的同名工序。
        var keys = new HashMap<Long, Long>();
        for (int i = 0; i < mapped.size(); i++) keys.put(source.getSteps().get(i).getId(), mapped.get(i));
        var lines = BeanUtil.copyList(source.getMaterials(), MaterialProcessAddDTO.Line.class);
        lines.forEach(row -> row.setStepId(keys.get(row.getStepId())));
        insert.setNewMaterials(lines);
        var craftRows = BeanUtil.copyList(source.getCrafts(), MaterialProcessAddDTO.Craft.class);
        craftRows.forEach(row -> row.setStepId(keys.get(row.getStepId())));
        insert.setNewCrafts(craftRows);
        var anchors = new HashSet<>(mapped);
        saveMaterials(id, List.of(), insert, anchors);
        saveCrafts(id, List.of(), insert, anchors);
        verify(id);
    }

    /** 校验同一原档和分组内行主键，拒绝重复删除及跨档案替换。 */
    private static Set<Long> removals(List<Long> keys, Set<Long> existing) {
        var requested = list(keys);
        var unique = new LinkedHashSet<>(requested);
        require(unique.size() == requested.size() && existing.containsAll(unique));
        return unique;
    }

    /** 新行和变更行的每个动态值都通过统一设计服务校验，删除时不能跨行继承。 */
    private void extensions(Long id, String group, Changes changes, Set<Long> removed) {
        design.saveRowChanges(RESOURCE, id, group, changes.rows, changes.before, changes.after, removed);
    }


    /** 加工工序的变更明确分流，既有行禁止覆盖未提交或不可见的字段。 */
    private List<Long> saveSteps(Long id, List<MaterialProcessStepEntity> original,
                                   MaterialProcessUpdateDTO input) {
        // 删除与更新必须互斥，新增行不能通过传入主键覆盖同名行。
        var previous = original.stream().collect(Collectors.toMap(MaterialProcessStepEntity::getId, Function.identity()));
        var removed = removals(input.getDeletedSteps(), previous.keySet());
        var edits = list(input.getSteps());
        var additions = list(input.getNewSteps());
        if (removed.isEmpty() && edits.isEmpty() && additions.isEmpty()) return List.of();
        require(fields.canView(RESOURCE, "steps") && fields.canView(RESOURCE, "steps")
                && fields.canEdit(RESOURCE, "steps"));
        if (!additions.isEmpty()) require(fields.canEdit(RESOURCE + "Create", "steps"));
        var seen = new HashSet<>(removed);
        for (var key : removed) {
            var old = previous.get(key);
            // 移除前逐项检查有值的旧字段，动态值交由设计服务另行校验。
            editable("operationId", old.getOperationId(), false);
            editable("inputType", old.getInputType(), false);
            editable("processingMaterialId", old.getProcessingMaterialId(), false);
            editable("recipientKind", old.getRecipientKind(), false);
            editable("recipientId", old.getRecipientId(), false);
            editable("price", old.getPrice(), false);
            editable("wasteRate", old.getWasteRate(), false);
            editable("ratioNote", old.getRatioNote(), false);
            editable("requirement", old.getRequirement(), false);
            editable("stepRemark", old.getStepRemark(), false);
            check(steps.delete(Wrappers.lambdaQuery(MaterialProcessStepEntity.class)
                    .eq(MaterialProcessStepEntity::getId, key).eq(MaterialProcessStepEntity::getProcessId, id)) == 1, "原明细已变化");
        }
        var changes = new Changes();
        for (var row : edits) {
            var old = previous.get(row.getId());
            require(old != null && seen.add(row.getId()));
            // 更新只接受本次合法提交的属性，显式清空与无权省略分别处理。
            var merged = fields.merge(BeanUtil.copy(old, MaterialProcessUpdateDTO.Step.class), row);
            if (!Objects.equals(old.getRecipientKind(), merged.getRecipientKind())) {
                require(fields.submitted(row, "recipientId") && fields.canEdit(RESOURCE, "recipientId"));
            }
            if (fields.submitted(row, "recipientId")) require(fields.canView(RESOURCE, "recipientKind"));
            var write = Wrappers.lambdaUpdate(MaterialProcessStepEntity.class)
                    .eq(MaterialProcessStepEntity::getId, row.getId()).eq(MaterialProcessStepEntity::getProcessId, id);
            // 未修改的字段不写入 SQL，避免触碰受限原值。
            if (fields.submitted(row, "stepSeq")) write.set(MaterialProcessStepEntity::getSeq,
                    merged.getStepSeq() == null ? old.getSeq() : merged.getStepSeq());
            if (fields.submitted(row, "operationId")) write.set(MaterialProcessStepEntity::getOperationId, merged.getOperationId());
            if (fields.submitted(row, "inputType")) write.set(MaterialProcessStepEntity::getInputType, merged.getInputType());
            if (fields.submitted(row, "processingMaterialId")) write.set(MaterialProcessStepEntity::getProcessingMaterialId, merged.getProcessingMaterialId());
            if (fields.submitted(row, "recipientKind")) write.set(MaterialProcessStepEntity::getRecipientKind, merged.getRecipientKind());
            if (fields.submitted(row, "recipientId")) write.set(MaterialProcessStepEntity::getRecipientId, merged.getRecipientId());
            if (fields.submitted(row, "price")) write.set(MaterialProcessStepEntity::getPrice, merged.getPrice());
            if (fields.submitted(row, "wasteRate")) write.set(MaterialProcessStepEntity::getWasteRate, merged.getWasteRate());
            if (fields.submitted(row, "ratioNote")) write.set(MaterialProcessStepEntity::getRatioNote, merged.getRatioNote());
            if (fields.submitted(row, "requirement")) write.set(MaterialProcessStepEntity::getRequirement, merged.getRequirement());
            if (fields.submitted(row, "stepRemark")) write.set(MaterialProcessStepEntity::getStepRemark, merged.getStepRemark());
            if (StringUtils.isNotBlank(write.getSqlSet())) {
                check(steps.update(null, write) == 1, "原明细已变化");
            }
            changes.add(row, row.getId(), row.getId());
        }
        // 保留已有顺序，新行默认追加在当前组尾部。
        int position = original.stream().mapToInt(MaterialProcessStepEntity::getSeq).max().orElse(0);
        var created = new ArrayList<Long>();
        for (var row : additions) {
            editable("operationId", row.getOperationId(), true);
            editable("inputType", row.getInputType(), true);
            editable("processingMaterialId", row.getProcessingMaterialId(), true);
            editable("recipientKind", row.getRecipientKind(), true);
            editable("recipientId", row.getRecipientId(), true);
            editable("price", row.getPrice(), true);
            editable("wasteRate", row.getWasteRate(), true);
            editable("ratioNote", row.getRatioNote(), true);
            editable("requirement", row.getRequirement(), true);
            editable("stepRemark", row.getStepRemark(), true);
            var value = BeanUtil.copy(row, MaterialProcessStepEntity.class);
            value.setProcessId(id);
            value.setDeleted(false);
            value.setSeq(row.getStepSeq() == null ? Math.addExact(position, 1) : row.getStepSeq());
            position = Math.max(position, value.getSeq());
            check(steps.insert(value) == 1, "未能保存工序明细");
            changes.add(row, null, value.getId());
            created.add(value.getId());
        }
        extensions(id, "steps", changes, removed);
        return created;
    }

    /** 加工用料的变更明确分流，既有行禁止覆盖未提交或不可见的字段。 */
    private List<Long> saveMaterials(Long id, List<MaterialProcessLineEntity> original,
                                   MaterialProcessUpdateDTO input, Set<Long> anchors) {
        // 删除与更新必须互斥，新增行不能通过传入主键覆盖同名行。
        var previous = original.stream().collect(Collectors.toMap(MaterialProcessLineEntity::getId, Function.identity()));
        var removed = removals(input.getDeletedMaterials(), previous.keySet());
        var edits = list(input.getMaterials());
        var additions = list(input.getNewMaterials());
        if (removed.isEmpty() && edits.isEmpty() && additions.isEmpty()) return List.of();
        require(fields.canView(RESOURCE, "steps") && fields.canView(RESOURCE, "materials")
                && fields.canEdit(RESOURCE, "materials"));
        if (!additions.isEmpty()) require(fields.canEdit(RESOURCE + "Create", "materials"));
        var seen = new HashSet<>(removed);
        for (var key : removed) {
            var old = previous.get(key);
            // 移除前逐项检查有值的旧字段，动态值交由设计服务另行校验。
            editable("materialKind", old.getMaterialKind(), false);
            editable("materialId", old.getMaterialId(), false);
            editable("styleId", old.getStyleId(), false);
            editable("supplierId", old.getSupplierId(), false);
            editable("colorCode", old.getColorCode(), false);
            editable("colorName", old.getColorName(), false);
            editable("ratio", old.getRatio(), false);
            editable("quantity", old.getQuantity(), false);
            editable("unit", old.getUnit(), false);
            editable("fabricColorMatch", old.getFabricColorMatch(), false);
            editable("buckleSpec", old.getBuckleSpec(), false);
            editable("orientation", old.getOrientation(), false);
            editable("lengthNote", old.getLengthNote(), false);
            editable("compositeSpec", old.getCompositeSpec(), false);
            editable("generateOrder", old.getGenerateOrder(), false);
            editable("model", old.getModel(), false);
            editable("weight", old.getWeight(), false);
            editable("lineRemark", old.getLineRemark(), false);
            check(materials.delete(Wrappers.lambdaQuery(MaterialProcessLineEntity.class)
                    .eq(MaterialProcessLineEntity::getId, key).eq(MaterialProcessLineEntity::getProcessId, id)) == 1, "原明细已变化");
        }
        var changes = new Changes();
        for (var row : edits) {
            var old = previous.get(row.getId());
            require(old != null && seen.add(row.getId()));
            // 更新只接受本次合法提交的属性，显式清空与无权省略分别处理。
            var merged = fields.merge(BeanUtil.copy(old, MaterialProcessUpdateDTO.Line.class), row);
            if (!Objects.equals(old.getMaterialKind(), merged.getMaterialKind())) {
                require(fields.submitted(row, "materialId") && fields.canEdit(RESOURCE, "materialId"));
            }
            if (fields.submitted(row, "materialId")) require(fields.canView(RESOURCE, "materialKind"));
            var write = Wrappers.lambdaUpdate(MaterialProcessLineEntity.class)
                    .eq(MaterialProcessLineEntity::getId, row.getId()).eq(MaterialProcessLineEntity::getProcessId, id);
            // 未修改的字段不写入 SQL，避免触碰受限原值。
            if (fields.submitted(row, "materialSeq")) write.set(MaterialProcessLineEntity::getSeq,
                    merged.getMaterialSeq() == null ? old.getSeq() : merged.getMaterialSeq());
            if (fields.submitted(row, "materialKind")) write.set(MaterialProcessLineEntity::getMaterialKind, merged.getMaterialKind());
            if (fields.submitted(row, "materialId")) write.set(MaterialProcessLineEntity::getMaterialId, merged.getMaterialId());
            if (fields.submitted(row, "styleId")) write.set(MaterialProcessLineEntity::getStyleId, merged.getStyleId());
            if (fields.submitted(row, "supplierId")) write.set(MaterialProcessLineEntity::getSupplierId, merged.getSupplierId());
            if (fields.submitted(row, "colorCode")) write.set(MaterialProcessLineEntity::getColorCode, merged.getColorCode());
            if (fields.submitted(row, "colorName")) write.set(MaterialProcessLineEntity::getColorName, merged.getColorName());
            if (fields.submitted(row, "ratio")) write.set(MaterialProcessLineEntity::getRatio, merged.getRatio());
            if (fields.submitted(row, "quantity")) write.set(MaterialProcessLineEntity::getQuantity, merged.getQuantity());
            if (fields.submitted(row, "unit")) write.set(MaterialProcessLineEntity::getUnit, merged.getUnit());
            if (fields.submitted(row, "fabricColorMatch")) write.set(MaterialProcessLineEntity::getFabricColorMatch, merged.getFabricColorMatch());
            if (fields.submitted(row, "buckleSpec")) write.set(MaterialProcessLineEntity::getBuckleSpec, merged.getBuckleSpec());
            if (fields.submitted(row, "orientation")) write.set(MaterialProcessLineEntity::getOrientation, merged.getOrientation());
            if (fields.submitted(row, "lengthNote")) write.set(MaterialProcessLineEntity::getLengthNote, merged.getLengthNote());
            if (fields.submitted(row, "compositeSpec")) write.set(MaterialProcessLineEntity::getCompositeSpec, merged.getCompositeSpec());
            if (fields.submitted(row, "generateOrder")) write.set(MaterialProcessLineEntity::getGenerateOrder, merged.getGenerateOrder());
            if (fields.submitted(row, "model")) write.set(MaterialProcessLineEntity::getModel, merged.getModel());
            if (fields.submitted(row, "weight")) write.set(MaterialProcessLineEntity::getWeight, merged.getWeight());
            if (fields.submitted(row, "lineRemark")) write.set(MaterialProcessLineEntity::getLineRemark, merged.getLineRemark());
            if (StringUtils.isNotBlank(write.getSqlSet())) {
                check(materials.update(null, write) == 1, "原明细已变化");
            }
            changes.add(row, row.getId(), row.getId());
        }
        // 保留已有顺序，新行默认追加在当前组尾部。
        int position = original.stream().mapToInt(MaterialProcessLineEntity::getSeq).max().orElse(0);
        var created = new ArrayList<Long>();
        for (var row : additions) {
            require(row.getStepId() != null && anchors.contains(row.getStepId()));
            editable("materialKind", row.getMaterialKind(), true);
            editable("materialId", row.getMaterialId(), true);
            editable("styleId", row.getStyleId(), true);
            editable("supplierId", row.getSupplierId(), true);
            editable("colorCode", row.getColorCode(), true);
            editable("colorName", row.getColorName(), true);
            editable("ratio", row.getRatio(), true);
            editable("quantity", row.getQuantity(), true);
            editable("unit", row.getUnit(), true);
            editable("fabricColorMatch", row.getFabricColorMatch(), true);
            editable("buckleSpec", row.getBuckleSpec(), true);
            editable("orientation", row.getOrientation(), true);
            editable("lengthNote", row.getLengthNote(), true);
            editable("compositeSpec", row.getCompositeSpec(), true);
            editable("generateOrder", row.getGenerateOrder(), true);
            editable("model", row.getModel(), true);
            editable("weight", row.getWeight(), true);
            editable("lineRemark", row.getLineRemark(), true);
            var value = BeanUtil.copy(row, MaterialProcessLineEntity.class);
            value.setProcessId(id);
            value.setDeleted(false);
            value.setSeq(row.getMaterialSeq() == null ? Math.addExact(position, 1) : row.getMaterialSeq());
            position = Math.max(position, value.getSeq());
            check(materials.insert(value) == 1, "未能保存工序明细");
            changes.add(row, null, value.getId());
            created.add(value.getId());
        }
        extensions(id, "materials", changes, removed);
        return created;
    }

    /** 工艺明细的变更明确分流，既有行禁止覆盖未提交或不可见的字段。 */
    private List<Long> saveCrafts(Long id, List<MaterialProcessCraftEntity> original,
                                   MaterialProcessUpdateDTO input, Set<Long> anchors) {
        // 删除与更新必须互斥，新增行不能通过传入主键覆盖同名行。
        var previous = original.stream().collect(Collectors.toMap(MaterialProcessCraftEntity::getId, Function.identity()));
        var removed = removals(input.getDeletedCrafts(), previous.keySet());
        var edits = list(input.getCrafts());
        var additions = list(input.getNewCrafts());
        if (removed.isEmpty() && edits.isEmpty() && additions.isEmpty()) return List.of();
        require(fields.canView(RESOURCE, "steps") && fields.canView(RESOURCE, "crafts")
                && fields.canEdit(RESOURCE, "crafts"));
        if (!additions.isEmpty()) require(fields.canEdit(RESOURCE + "Create", "crafts"));
        var seen = new HashSet<>(removed);
        for (var key : removed) {
            var old = previous.get(key);
            // 移除前逐项检查有值的旧字段，动态值交由设计服务另行校验。
            editable("craft", old.getCraft(), false);
            editable("craftRemark", old.getCraftRemark(), false);
            check(crafts.delete(Wrappers.lambdaQuery(MaterialProcessCraftEntity.class)
                    .eq(MaterialProcessCraftEntity::getId, key).eq(MaterialProcessCraftEntity::getProcessId, id)) == 1, "原明细已变化");
        }
        var changes = new Changes();
        for (var row : edits) {
            var old = previous.get(row.getId());
            require(old != null && seen.add(row.getId()));
            // 更新只接受本次合法提交的属性，显式清空与无权省略分别处理。
            var merged = fields.merge(BeanUtil.copy(old, MaterialProcessUpdateDTO.Craft.class), row);
            var write = Wrappers.lambdaUpdate(MaterialProcessCraftEntity.class)
                    .eq(MaterialProcessCraftEntity::getId, row.getId()).eq(MaterialProcessCraftEntity::getProcessId, id);
            // 未修改的字段不写入 SQL，避免触碰受限原值。
            if (fields.submitted(row, "craftSeq")) write.set(MaterialProcessCraftEntity::getSeq,
                    merged.getCraftSeq() == null ? old.getSeq() : merged.getCraftSeq());
            if (fields.submitted(row, "craft")) write.set(MaterialProcessCraftEntity::getCraft, merged.getCraft());
            if (fields.submitted(row, "craftRemark")) write.set(MaterialProcessCraftEntity::getCraftRemark, merged.getCraftRemark());
            if (StringUtils.isNotBlank(write.getSqlSet())) {
                check(crafts.update(null, write) == 1, "原明细已变化");
            }
            changes.add(row, row.getId(), row.getId());
        }
        // 保留已有顺序，新行默认追加在当前组尾部。
        int position = original.stream().mapToInt(MaterialProcessCraftEntity::getSeq).max().orElse(0);
        var created = new ArrayList<Long>();
        for (var row : additions) {
            require(row.getStepId() != null && anchors.contains(row.getStepId()));
            editable("craft", row.getCraft(), true);
            editable("craftRemark", row.getCraftRemark(), true);
            var value = BeanUtil.copy(row, MaterialProcessCraftEntity.class);
            value.setProcessId(id);
            value.setDeleted(false);
            value.setSeq(row.getCraftSeq() == null ? Math.addExact(position, 1) : row.getCraftSeq());
            position = Math.max(position, value.getSeq());
            check(crafts.insert(value) == 1, "未能保存工序明细");
            changes.add(row, null, value.getId());
            created.add(value.getId());
        }
        extensions(id, "crafts", changes, removed);
        return created;
    }
}
