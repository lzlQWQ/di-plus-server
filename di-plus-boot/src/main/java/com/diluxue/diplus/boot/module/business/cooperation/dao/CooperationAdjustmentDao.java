package com.diluxue.diplus.boot.module.business.cooperation.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationAdjustment;
import org.apache.ibatis.annotations.Mapper;

/**
 * 加工调整申请。调用方必须先核验原单范围并在写入前锁定原单。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Mapper
public interface CooperationAdjustmentDao extends BaseMapper<CooperationAdjustment> {
}
