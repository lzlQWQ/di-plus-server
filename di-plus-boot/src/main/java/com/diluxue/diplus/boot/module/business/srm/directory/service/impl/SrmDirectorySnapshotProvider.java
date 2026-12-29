package com.diluxue.diplus.boot.module.business.srm.directory.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.srm.directory.dao.SrmDirectoryDao;
import com.diluxue.diplus.boot.module.business.srm.directory.dao.SrmDirectoryNodeDao;
import com.diluxue.diplus.boot.module.business.srm.directory.domain.entity.SrmDirectoryEntity;
import com.diluxue.diplus.boot.module.business.srm.directory.domain.entity.SrmDirectoryNodeEntity;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 供货目录的受限档案变更审计。按稳定顺序记录原节点、工艺和别名。
 * @author Codex
 * @since 2026/12/29
 */
@Component
@RequiredArgsConstructor
public class SrmDirectorySnapshotProvider implements DataChangeLogSnapshotProvider {
    private final SrmDirectoryDao categories;
    private final SrmDirectoryNodeDao nodes;

    /** 比较业务类型 -> 只接管本目录的审计事件。 */
    @Override
    public boolean supports(int type) {
        return type == DataChangeLogBusinessTypeEnum.SRM_DIRECTORY_VALUE;
    }

    /** 查询当前值 -> 分类不存在则返回空 -> 以来源键补全映射并返回。 */
    @Override
    public SrmDirectoryEntity snapshot(Long id) {
        // 快照不包含第三方档案名称、关联供方或动态字段原文。
        var row = categories.selectById(id);
        if (row != null) {
            // 读取当前目录中每种映射的原始顺序。
            hydrate(row, nodes.selectList(Wrappers.lambdaQuery(SrmDirectoryNodeEntity.class)
                    .eq(SrmDirectoryNodeEntity::getCategoryId, id).orderByAsc(SrmDirectoryNodeEntity::getId)));
        }
        return row;
    }

    /** 按映射种类拆分，过滤其余空列 -> 保持相对顺序供编辑、审计共用。 */
    static void hydrate(SrmDirectoryEntity row, List<SrmDirectoryNodeEntity> mappings) {
        // 仅按来源键分组，名称相同不能合并。
        row.setMaterialCategoryIds(mappings.stream().map(SrmDirectoryNodeEntity::getMaterialCategoryId)
                .filter(Objects::nonNull).toList());
        row.setCraftIds(mappings.stream().map(SrmDirectoryNodeEntity::getCraftId).filter(Objects::nonNull).toList());
        row.setAliases(mappings.stream().map(SrmDirectoryNodeEntity::getAliasName).filter(Objects::nonNull).toList());
    }
}
