package com.diluxue.diplus.boot.module.business.cooperation.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationAdjustment;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 加工调整申请。调用方必须先核验原单范围并在写入前锁定原单。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Mapper
public interface CooperationAdjustmentDao extends BaseMapper<CooperationAdjustment> {
    /**
     * 锁定已授权加工单的过账入库来源，与结算开单使用同一锁。
     * @param id 原单主键
     * @return 按键排序的收货单主键，无收货时返回空集合
     */
    List<Long> lockReceipts(@Param("id") Long id);

    /**
     * 按收货来源检查所有部门的有效结算占用，不返回结算内容。
     * @param id 已锁加工单主键
     * @return 有结算草稿、待过账或过账记录时返回真
     */
    boolean hasSettlement(@Param("id") Long id);
}
