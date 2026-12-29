package com.diluxue.diplus.boot.module.business.srm.profile.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.entity.ProfileChangeEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 供方资料变更申请。
 * @author DiPlus
 * @since 2026/12/29
 */
@Mapper
public interface ProfileChangeDao extends BaseMapper<ProfileChangeEntity> {
}
