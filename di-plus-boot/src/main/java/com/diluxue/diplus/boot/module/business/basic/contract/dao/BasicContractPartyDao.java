package com.diluxue.diplus.boot.module.business.basic.contract.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.entity.BasicContractPartyEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 合同主体锁定与持久化。 */
@Mapper
public interface BasicContractPartyDao extends BaseMapper<BasicContractPartyEntity> {
    /** 按主键锁定版本，越界返回空。 */
    Integer lockVersion(@Param("id") Long id);
}
