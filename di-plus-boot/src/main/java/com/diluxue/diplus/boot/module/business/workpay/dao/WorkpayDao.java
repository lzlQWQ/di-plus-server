package com.diluxue.diplus.boot.module.business.workpay.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.workpay.domain.entity.WorkpayEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 员工月工资，明细继承工资单范围。 */
@Mapper
public interface WorkpayDao extends BaseMapper<WorkpayEntity> {
    /** 对已授权单据取排他锁，等待完成后重读权限和状态，已删除返回空。 */
    @Select("SELECT id FROM workpay_sheet WHERE id=#{id} AND deleted=0 FOR UPDATE")
    Long lock(@Param("id") Long id);

    /** 员工锁内查询已计绩效并过账的工资，不暴露其他部门明细。 */
    @Select("SELECT id FROM workpay_sheet WHERE employee_id=#{employeeId} AND active_month=#{month} "
            +"AND include_reward=1 AND status='POSTED' FOR UPDATE")
    Long closed(@Param("employeeId") Long employeeId,@Param("month") String month);
}
