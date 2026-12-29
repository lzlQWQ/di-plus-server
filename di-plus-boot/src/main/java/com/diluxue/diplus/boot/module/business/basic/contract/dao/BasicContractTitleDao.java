package com.diluxue.diplus.boot.module.business.basic.contract.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.entity.BasicContractTitleEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 合同抬头锁定与持久化。 */
@Mapper
public interface BasicContractTitleDao extends BaseMapper<BasicContractTitleEntity> {
    /** 按主键锁定版本，越界返回空。 */
    Integer lockVersion(@Param("id") Long id);
}
