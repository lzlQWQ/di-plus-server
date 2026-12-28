package com.diluxue.diplus.boot.module.business.product.item.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemTechLineEntity;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;

/** 款号技术资料子表，调用者须先按范围核对款号。 */
@Mapper
public interface ProductItemTechLineDao extends BaseMapper<ProductItemTechLineEntity> {
    /** 主档修改前后只核查已引用的尺码，避免读取技术明细无关字段。 */
    default List<ProductItemTechLineEntity> sizedRows(Long itemId) {
        return selectList(Wrappers.lambdaQuery(ProductItemTechLineEntity.class)
                .select(ProductItemTechLineEntity::getStyleSize)
                .eq(ProductItemTechLineEntity::getItemId, itemId)
                .in(ProductItemTechLineEntity::getGroupCode, List.of("grade", "fill", "box"))
                .isNotNull(ProductItemTechLineEntity::getStyleSize));
    }

    /** 按固定分组和保留顺序取得当前有效行。 */
    default List<ProductItemTechLineEntity> rows(Long itemId, String group) {
        return selectList(Wrappers.lambdaQuery(ProductItemTechLineEntity.class)
                .eq(ProductItemTechLineEntity::getItemId, itemId)
                .eq(ProductItemTechLineEntity::getGroupCode, group)
                .orderByAsc(ProductItemTechLineEntity::getSortOrder)
                .orderByAsc(ProductItemTechLineEntity::getId));
    }
}
