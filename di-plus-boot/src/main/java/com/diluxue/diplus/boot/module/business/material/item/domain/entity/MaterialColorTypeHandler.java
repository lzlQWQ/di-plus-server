package com.diluxue.diplus.boot.module.business.material.item.domain.entity;

import com.diluxue.diplus.base.common.json.typehandler.AbstractJsonListTypeHandler;
import com.diluxue.diplus.boot.module.business.material.item.domain.bo.MaterialItemParts;
import com.fasterxml.jackson.core.type.TypeReference;

/**
 * 物料档案与货位筛选共用颜色明细映射，保留每行的编号、色号、名称和顺序。
 *
 * @author Codex
 * @since 2026/12/30
 */
public final class MaterialColorTypeHandler extends AbstractJsonListTypeHandler<MaterialItemParts.Color> {

    /** XML 映射只提供原始列表类型，由处理器补全明细类型。 */
    public MaterialColorTypeHandler(Class<?> type) {
        super(new TypeReference<>() {});
    }
}
