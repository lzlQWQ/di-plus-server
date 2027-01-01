package com.diluxue.diplus.boot.module.business.annual.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.annual.domain.entity.AnnualQuotaEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 企划额度的有序行，读取和变更须先核对所属主单的范围与版本。
 * @author DiPlus
 * @since 2026/12/31
 */
@Mapper
public interface AnnualQuotaDao extends BaseMapper<AnnualQuotaEntity> {
}
