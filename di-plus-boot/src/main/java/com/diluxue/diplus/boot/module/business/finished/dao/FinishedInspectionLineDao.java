package com.diluxue.diplus.boot.module.business.finished.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.finished.domain.entity.FinishedInspectionLine;
import org.apache.ibatis.annotations.Mapper;

/** 检验项目数据访问。 */
@Mapper
public interface FinishedInspectionLineDao extends BaseMapper<FinishedInspectionLine> {
}
