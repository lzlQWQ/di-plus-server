package com.diluxue.diplus.boot.module.business.personnel.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.personnel.domain.entity.EmployeeEntity;
import java.util.Collection;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 业务员工范围内锁定。 */
@Mapper
public interface EmployeeDao extends BaseMapper<EmployeeEntity> {
    /**
     * 按主键递增加锁，范围外记录不返回。
     * @param ids 受业务层限制的主键
     * @param dataScope 服务端解析的部门和本人范围
     * @return 范围内的最新记录，调用方检查是否完整
     */
    List<EmployeeEntity> lock(@Param("ids") Collection<Long> ids, @Param("dataScope") ResolvedDataScope dataScope);

    /**
     * 裁剪计划按授权员工主键顺序共享锁定，仅读取在职判断所需的日期。
     * @param ids 已校验且非空的员工主键
     * @param dataScope 业务员工原始操作范围
     * @return 原始范围内的在职判断依据，批量共用员工不会互相排斥
     */
    List<EmployeeEntity> shareForCutting(@Param("ids") Collection<Long> ids, @Param("dataScope") ResolvedDataScope dataScope);
}
