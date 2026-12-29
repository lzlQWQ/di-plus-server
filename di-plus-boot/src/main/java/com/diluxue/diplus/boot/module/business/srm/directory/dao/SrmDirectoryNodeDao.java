package com.diluxue.diplus.boot.module.business.srm.directory.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.srm.directory.domain.entity.SrmDirectoryNodeEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 供货目录当前映射，以唯一键排除同一节点命中多个规范分类。
 * @author Codex
 * @since 2026/12/29
 */
@Mapper
public interface SrmDirectoryNodeDao extends BaseMapper<SrmDirectoryNodeEntity> {
}
