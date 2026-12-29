package com.diluxue.diplus.boot.module.business.srm.relation.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.entity.RelationChangeEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 变更申请持久化，权限主体由领域服务限定。
 * @author Codex
 * @since 2026/12/29
 */
@Mapper
public interface RelationChangeDao extends BaseMapper<RelationChangeEntity> {
}
