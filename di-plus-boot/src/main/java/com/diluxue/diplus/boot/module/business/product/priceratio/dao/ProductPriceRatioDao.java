package com.diluxue.diplus.boot.module.business.product.priceratio.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.boot.module.business.product.priceratio.domain.entity.ProductPriceRatioEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 价格系数持久化与事务内变更快照。
 * @author Codex
 * @since 2026/12/29
 */
@Mapper
public interface ProductPriceRatioDao extends BaseMapper<ProductPriceRatioEntity>, DataChangeLogSnapshotProvider {

    /** 仅接受本类型的审计请求。 */
    @Override
    default boolean supports(int businessType) {
        return businessType == DataChangeLogBusinessTypeEnum.PRODUCT_PRICE_RATIO_VALUE;
    }

    /** 返回用于差异比对的业务记录，不作为查询响应。 */
    @Override
    default ProductPriceRatioEntity snapshot(Long id) {
        return selectById(id);
    }

    /** 同一车间的区间并发检查必须串行，防止交叉区间各自校验通过。 */
    Long lockWarehouse(@Param("id") Long id);
    /** 正式计价锁定已授权的规格版本。 */
    Integer lockSku(@Param("id") Long id);
}
