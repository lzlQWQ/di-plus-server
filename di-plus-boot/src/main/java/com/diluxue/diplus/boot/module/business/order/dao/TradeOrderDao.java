package com.diluxue.diplus.boot.module.business.order.dao;

import java.util.Set;
import java.util.List;

import org.apache.ibatis.annotations.Param;

import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 面料采购单数据访问。 */
@Mapper
public interface TradeOrderDao extends BaseMapper<TradeOrderEntity> {
    /** 在已获生产订单操作权限后核实销售来源，禁止恢复已释放的转产占用。 */
    boolean hasSalesOrigin(@Param("id") Long id);

    /** 来源鉴权后对指定档案做当前读，防止并发删除造成悬空引用。 */
    Long lockArchive(@Param("field") String field, @Param("id") Long id);

    /** 仅用于权限校验后的当前读。 */
    List<Long> lockItems(@Param("ids") Set<Long> ids, @Param("product") boolean product);
}
