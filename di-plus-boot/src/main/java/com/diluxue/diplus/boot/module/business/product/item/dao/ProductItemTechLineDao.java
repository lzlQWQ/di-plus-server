package com.diluxue.diplus.boot.module.business.product.item.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemTechLineEntity;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;

/** 款号技术资料子表，调用者须先按范围核对款号。 */
@Mapper
public interface ProductItemTechLineDao extends BaseMapper<ProductItemTechLineEntity> {
    /** 按固定分组和保留顺序取得当前有效行。 */
    default List<ProductItemTechLineEntity> rows(Long itemId, String group) {
        return selectList(Wrappers.lambdaQuery(ProductItemTechLineEntity.class)
                .eq(ProductItemTechLineEntity::getItemId, itemId)
                .eq(ProductItemTechLineEntity::getGroupCode, group)
                .orderByAsc(ProductItemTechLineEntity::getSortOrder)
                .orderByAsc(ProductItemTechLineEntity::getId));
    }
}
