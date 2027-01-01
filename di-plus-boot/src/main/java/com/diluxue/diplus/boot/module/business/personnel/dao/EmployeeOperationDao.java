package com.diluxue.diplus.boot.module.business.personnel.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.personnel.domain.entity.EmployeeOperationEntity;
import org.apache.ibatis.annotations.Mapper;

/** 员工工序技能归属已核准的员工，不向调用方提供跨员工的查询入口。 */
@Mapper
public interface EmployeeOperationDao extends BaseMapper<EmployeeOperationEntity> {
}
