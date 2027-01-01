package com.diluxue.diplus.boot.module.business.dispatch.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.dispatch.domain.entity.DispatchEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 派工与下游质检、入库、计薪共用单据行锁。
 * @author DiPlus
 * @since 2026/12/29
 */
@Mapper
public interface DispatchDao extends BaseMapper<DispatchEntity> {
    /** 在原派工锁内核对工位来源，禁止已关联派工改挂员工。 */
    Long workstationLink(@Param("id") Long id);

    /**
     * 事务内锁定范围内的派工单。
     * @param id 派工主键
     * @param scope 当前用户派工原始数据范围
     * @return 不存在或越界返回空，由调用方统一拒绝
     */
    DispatchEntity lockJob(@Param("id") Long id, @Param("scope") ResolvedDataScope scope);
}
