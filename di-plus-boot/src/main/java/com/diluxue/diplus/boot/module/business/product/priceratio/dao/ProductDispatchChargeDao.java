package com.diluxue.diplus.boot.module.business.product.priceratio.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.boot.module.business.product.priceratio.domain.entity.ProductDispatchChargeEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 派工计价持久化与事务内变更快照。
 * @author Codex
 * @since 2026/12/29
 */
@Mapper
public interface ProductDispatchChargeDao extends BaseMapper<ProductDispatchChargeEntity>, DataChangeLogSnapshotProvider {

    /** 仅接受本类型的审计请求。 */
    @Override
    default boolean supports(int businessType) {
        return businessType == DataChangeLogBusinessTypeEnum.PRODUCT_DISPATCH_CHARGE_VALUE;
    }

    /** 返回用于差异比对的业务记录，不作为查询响应。 */
    @Override
    default ProductDispatchChargeEntity snapshot(Long id) {
        return selectById(id);
    }

}
