package com.diluxue.diplus.boot.module.business.supply.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.DeliverySignatureEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 送货单的有效签收关系，仅随原单签收事务写入，反向操作按真实目标检查占用。
 * @author DiPlus
 * @since 2026/12/29
 */
@Mapper
public interface DeliverySignatureDao extends BaseMapper<DeliverySignatureEntity> {}
