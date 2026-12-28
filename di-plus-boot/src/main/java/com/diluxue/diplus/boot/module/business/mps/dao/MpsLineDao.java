package com.diluxue.diplus.boot.module.business.mps.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsLine;
import org.apache.ibatis.annotations.Mapper;

/** 配码分单明细数据访问。 */
@Mapper
public interface MpsLineDao extends BaseMapper<MpsLine> {
}
