package com.diluxue.diplus.boot.module.business.task.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.task.domain.entity.OrderApprovalEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 只在校验原单授权后读写审批轨迹。
 * @author DiPlus
 * @since 2026/12/29
 */
@Mapper
public interface OrderApprovalDao extends BaseMapper<OrderApprovalEntity> {
}
