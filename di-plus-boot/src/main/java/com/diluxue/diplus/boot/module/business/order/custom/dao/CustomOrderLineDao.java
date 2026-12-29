package com.diluxue.diplus.boot.module.business.order.custom.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import com.diluxue.diplus.boot.module.business.order.custom.domain.entity.CustomOrderLine;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 定制与通知明细。由所属单据负责范围和版本校验。 */
@Mapper
public interface CustomOrderLineDao extends BaseMapper<CustomOrderLine> {
    /**
     * 撤销通知时确认原生产草稿是否已在生产端作废或删除。
     * @param condition 服务端限定原始主键、生产单类型和当前操作者范围
     * @return 锁定后的状态，缺行即拒绝整批
     */
    List<TradeOrderEntity> lockTargetsIncludingDeleted(@Param(Constants.WRAPPER) Wrapper<TradeOrderEntity> condition);
}
