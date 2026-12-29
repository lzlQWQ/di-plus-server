package com.diluxue.diplus.boot.module.business.supply.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.DeliveryBarcodeEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 已发卷匹条码的唯一登记，仅在所属送货记录锁内新增。
 * @author DiPlus
 * @since 2026/12/29
 */
@Mapper
public interface DeliveryBarcodeDao extends BaseMapper<DeliveryBarcodeEntity> {}
