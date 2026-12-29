package com.diluxue.diplus.boot.module.business.performance.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.performance.domain.entity.PerformanceAccountEntity;
import java.math.BigDecimal;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 绩效与额外奖励读写，范围和来源由业务层构造。
 * @author DiPlus
 * @since 2026/12/29
 */
@Mapper
public interface PerformanceAccountDao extends BaseMapper<PerformanceAccountEntity> {
    /**
     * 在生产单权限内锁定原单，和生产单反向变更串行。
     * @param id 已校验任务对应的生产单
     * @param active 新占用要求生产单仍处于已审可用状态
     * @param scope 原始生产订单部门及本人范围
     * @return 获锁的订单主键，缺失时业务层拒绝
     */
    Long lockOrder(@Param("id") Long id, @Param("active") boolean active, @Param("scope") ResolvedDataScope scope);

    /**
     * 只读锁定款号工时，阻止本次结算期间工时变更。
     * @param id 从已锁原单中取得的唯一款号
     * @param scope 原始款号部门及本人范围
     * @return 每件生产分钟数，缺失时业务层拒绝
     */
    BigDecimal lockMinutes(@Param("id") Long id, @Param("scope") ResolvedDataScope scope);
}
