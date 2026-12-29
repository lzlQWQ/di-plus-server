package com.diluxue.diplus.boot.module.business.project.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.project.domain.entity.ProjectLineEntity;
import org.apache.ibatis.annotations.Mapper;

/** 按锁定的项目单头读取和维护稳定行。 */
@Mapper
public interface ProjectLineDao extends BaseMapper<ProjectLineEntity> {}
