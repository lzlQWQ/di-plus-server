package com.diluxue.diplus.boot.module.business.customer.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerAddressEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 仅接受已在客户业务层验证的主档。 */
@Mapper
public interface CustomerAddressDao extends BaseMapper<CustomerAddressEntity> {
    List<String> lockCategories(@Param("dictionary") String dictionary, @Param("values") List<String> values);

    List<com.diluxue.diplus.base.module.support.dict.domain.entity.DictDataEntity> categoryLabels(@Param("dictionary") String dictionary);

    boolean hasDynamicData(@Param("customerId") Long customerId);
}
