package com.diluxue.diplus.boot.module.business.material.category.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.material.category.dao.MaterialCategoryDao;
import com.diluxue.diplus.boot.module.business.material.category.domain.entity.MaterialCategoryEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** 物料分类同级排序审计，仅记录节点主键与排序值，避免快照泄露分类名称。 */
@Component
@RequiredArgsConstructor
public class MaterialCategorySnapshotProvider implements DataChangeLogSnapshotProvider {
    private final MaterialCategoryDao categories;

    /** 只接收公司共享物料分类事件。 */
    @Override
    public boolean supports(int type) {
        return type == DataChangeLogBusinessTypeEnum.MATERIAL_CATEGORY_VALUE;
    }

    /** 记录被选择节点所在完整兄弟组，以便核查重号整理时的全部变化。 */
    @Override
    public Object snapshot(Long id) {
        // 记录已被移除时无快照。
        var current = categories.selectById(id);
        if (current == null) return null;
        // 仅提取实际参与排序的列，根分类使用 NULL 父级。
        var parent = current.getParentId();
        var rows = categories.selectList(Wrappers.lambdaQuery(MaterialCategoryEntity.class)
                .select(MaterialCategoryEntity::getId, MaterialCategoryEntity::getSortOrder)
                .eq(parent != null, MaterialCategoryEntity::getParentId, parent)
                .isNull(parent == null, MaterialCategoryEntity::getParentId)
                .orderByAsc(MaterialCategoryEntity::getSortOrder)
                .orderByDesc(MaterialCategoryEntity::getCreateTime, MaterialCategoryEntity::getId));
        // 使用稳定主键区分交换双方。
        var values = new java.util.LinkedHashMap<String, Integer>();
        rows.forEach(row -> values.put("sortOrder_" + row.getId(), row.getSortOrder()));
        return values;
    }
}
