package com.diluxue.diplus.boot.module.business.product.pattern.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.product.pattern.domain.entity.ProductPatternEntity;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 两个来源独立登记审计，共表快照只用于框架差异计算。
 * @author Codex
 * @since 2026/12/29
 */
@Mapper
public interface ProductPatternDao extends BaseMapper<ProductPatternEntity>, DataChangeLogSnapshotProvider {
    /** 已锁住目标版单，按原动作键逐行确认是否仍有动态值，包含不可见和已停用的列。 */
    Long occupiedAction(@Param("id") Long id, @Param("lineIds") List<Long> lineIds);

    /** 对照业务类型 -> 只承接版单及工艺库。 */
    @Override
    default boolean supports(int type) {
        return type == DataChangeLogBusinessTypeEnum.PRODUCT_PATTERN_VALUE
                || type == DataChangeLogBusinessTypeEnum.PRODUCT_CRAFT_BANK_VALUE;
    }

    /** 从原表按主键读取完整快照 -> 交给统一审计处理。 */
    @Override
    default ProductPatternEntity snapshot(Long id) {
        return selectById(id);
    }
}
