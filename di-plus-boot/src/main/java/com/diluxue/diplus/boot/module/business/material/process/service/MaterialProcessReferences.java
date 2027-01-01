package com.diluxue.diplus.boot.module.business.material.process.service;

import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.boot.module.business.material.process.constant.MaterialProcessSource;
import com.diluxue.diplus.boot.module.business.material.process.domain.vo.MaterialProcessVO.Option;
import com.diluxue.diplus.boot.module.business.material.process.domain.vo.MaterialProcessVO;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import static com.diluxue.diplus.boot.module.business.material.process.service.MaterialProcessSources.require;
import static com.diluxue.diplus.boot.module.business.material.process.service.MaterialProcessSources.check;
import static com.diluxue.diplus.boot.module.business.material.process.service.MaterialProcessSources.RESOURCE;

/**
 * 工序明细按来源批量复核。查询只给可见列填名称，写事务对涉及的全部实际来源复查范围。
 * @author Codex
 * @since 2026/12/31
 */
@Service
@RequiredArgsConstructor
class MaterialProcessReferences {
    private final MaterialProcessSources sources;
    private final FieldAccess fields;
    private final PageDesignService design;

    /** 每个请求独立收集原档，禁止跨请求或用户缓存可见范围。 */
    private static final class Batch {
        /** 真实来源类型到去重后原键的映射。 */
        private final Map<MaterialProcessSource, Set<Long>> ids = new EnumMap<>(MaterialProcessSource.class);
        /** 仅存本次查询结果，写入时可另外判定启用状态。 */
        private final Map<MaterialProcessSource, Map<Long, Option>> labels = new EnumMap<>(MaterialProcessSource.class);

        /** 跳过可选的空引用，不从名称反查任何业务键。 */
        void include(MaterialProcessSource type, Long id) {
            if (id != null) ids.computeIfAbsent(type, ignored -> new LinkedHashSet<>()).add(id);
        }

        /** 先验证每个请求键均命中范围，再允许填充结果。 */
        void resolve(MaterialProcessSources sources, boolean lock, boolean active) {
            for (var entry : ids.entrySet()) {
                var found = sources.lookup(entry.getKey(), entry.getValue(), null, lock);
                require(found.keySet().containsAll(entry.getValue()));
                check(!active || found.values().stream().allMatch(row -> Boolean.TRUE.equals(row.getActive())),
                        "关联的外发工序、原料、款号或往来单位已停用，请核实");
                labels.put(entry.getKey(), found);
            }
        }

        /** 仅使用已复核的原档提供名称，不将主键转换为展示字符串。 */
        String label(MaterialProcessSource type, Long id) {
            return id == null ? null : labels.get(type).get(id).getLabel();
        }
    }

    /** 修改前核对旧引用的读取范围，修改后核对最终引用的状态并锁定。 */
    void verify(MaterialProcessRows.Contents rows, boolean active) {
        var refs = new Batch();
        for (var row : rows.steps()) {
            if (row.getOperationId() != null) refs.include(MaterialProcessSource.OUTSOURCE, row.getOperationId());
            if (row.getProcessingMaterialId() != null) refs.include(MaterialProcessSource.FABRIC, row.getProcessingMaterialId());
            if (row.getRecipientId() != null) refs.include(MaterialProcessValidation.source("recipientId", row.getRecipientKind()), row.getRecipientId());
        }
        for (var row : rows.materials()) {
            if (row.getMaterialId() != null) refs.include(MaterialProcessValidation.source("materialId", row.getMaterialKind()), row.getMaterialId());
            if (row.getStyleId() != null) refs.include(MaterialProcessSource.STYLE, row.getStyleId());
            if (row.getSupplierId() != null) refs.include(MaterialProcessSource.SUPPLIER, row.getSupplierId());
        }
        refs.resolve(sources, true, active);
    }

    /** 保留行的业务主键完成授权保存，关联档案只能经本次批量解析后显示。 */
    void present(MaterialProcessVO document, MaterialProcessRows.Contents data) {
        // 下级明细依赖已持久化的工序锚点，工序组不可见时不能由下级反查。
        if (!fields.canView(RESOURCE, "steps")) return;
        var refs = new Batch();
        if (fields.canView(RESOURCE, "steps")) {
            document.setSteps(BeanUtil.copyList(data.steps(), MaterialProcessVO.Step.class));
            // 同一字段资源内的不同明细组使用独立 JSON 排序键，持久化各自保留 seq 列。
            for (int i = 0; i < data.steps().size(); i++) {
                document.getSteps().get(i).setStepSeq(data.steps().get(i).getSeq());
            }
            for (var row : document.getSteps()) {
                if (row.getOperationId() != null) {
                    if (fields.canView(RESOURCE, "operationId")) {
                        refs.include(MaterialProcessSource.OUTSOURCE, row.getOperationId());
                    } else row.setOperationId(null);
                }
                if (row.getProcessingMaterialId() != null) {
                    if (fields.canView(RESOURCE, "processingMaterialId")) {
                        refs.include(MaterialProcessSource.FABRIC, row.getProcessingMaterialId());
                    } else row.setProcessingMaterialId(null);
                }
                if (row.getRecipientId() != null) {
                    if (fields.canView(RESOURCE, "recipientId") && fields.canView(RESOURCE, "recipientKind")) {
                        refs.include(MaterialProcessValidation.source("recipientId", row.getRecipientKind()), row.getRecipientId());
                    } else row.setRecipientId(null);
                }
            }
            design.fillRows(RESOURCE, document.getId(), "steps", document.getSteps(), MaterialProcessVO.Step::getId);
        }
        if (fields.canView(RESOURCE, "materials")) {
            document.setMaterials(BeanUtil.copyList(data.materials(), MaterialProcessVO.Line.class));
            // 同一字段资源内的不同明细组使用独立 JSON 排序键，持久化各自保留 seq 列。
            for (int i = 0; i < data.materials().size(); i++) {
                document.getMaterials().get(i).setMaterialSeq(data.materials().get(i).getSeq());
            }
            for (var row : document.getMaterials()) {
                if (row.getMaterialId() != null) {
                    if (fields.canView(RESOURCE, "materialId") && fields.canView(RESOURCE, "materialKind")) {
                        refs.include(MaterialProcessValidation.source("materialId", row.getMaterialKind()), row.getMaterialId());
                    } else row.setMaterialId(null);
                }
                if (row.getStyleId() != null) {
                    if (fields.canView(RESOURCE, "styleId")) {
                        refs.include(MaterialProcessSource.STYLE, row.getStyleId());
                    } else row.setStyleId(null);
                }
                if (row.getSupplierId() != null) {
                    if (fields.canView(RESOURCE, "supplierId")) {
                        refs.include(MaterialProcessSource.SUPPLIER, row.getSupplierId());
                    } else row.setSupplierId(null);
                }
            }
            design.fillRows(RESOURCE, document.getId(), "materials", document.getMaterials(), MaterialProcessVO.Line::getId);
        }
        if (fields.canView(RESOURCE, "crafts")) {
            document.setCrafts(BeanUtil.copyList(data.crafts(), MaterialProcessVO.Craft.class));
            // 同一字段资源内的不同明细组使用独立 JSON 排序键，持久化各自保留 seq 列。
            for (int i = 0; i < data.crafts().size(); i++) {
                document.getCrafts().get(i).setCraftSeq(data.crafts().get(i).getSeq());
            }
            design.fillRows(RESOURCE, document.getId(), "crafts", document.getCrafts(), MaterialProcessVO.Craft::getId);
        }
        refs.resolve(sources, false, false);
        if (document.getSteps() != null) for (var row : document.getSteps()) {
            if (row.getOperationId() != null) row.setOperationLabel(refs.label(MaterialProcessSource.OUTSOURCE, row.getOperationId()));
            if (row.getProcessingMaterialId() != null) row.setProcessingMaterialLabel(refs.label(MaterialProcessSource.FABRIC, row.getProcessingMaterialId()));
            if (row.getRecipientId() != null) row.setRecipientLabel(refs.label(MaterialProcessValidation.source("recipientId", row.getRecipientKind()), row.getRecipientId()));
        }
        if (document.getMaterials() != null) for (var row : document.getMaterials()) {
            if (row.getMaterialId() != null) row.setMaterialLabel(refs.label(MaterialProcessValidation.source("materialId", row.getMaterialKind()), row.getMaterialId()));
            if (row.getStyleId() != null) row.setStyleLabel(refs.label(MaterialProcessSource.STYLE, row.getStyleId()));
            if (row.getSupplierId() != null) row.setSupplierLabel(refs.label(MaterialProcessSource.SUPPLIER, row.getSupplierId()));
        }
    }
}
