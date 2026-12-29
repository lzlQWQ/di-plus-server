package com.diluxue.diplus.boot.module.business.srm.profile.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.entity.ProfileEventEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 供方审批节点历史。
 * @author DiPlus
 * @since 2026/12/29
 */
@Mapper
public interface ProfileEventDao extends BaseMapper<ProfileEventEntity> {
}
