package com.diluxue.diplus.boot.module.business.srm.profile.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.entity.ProfileChangeEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

/**
 * 供方资料变更申请。
 * @author DiPlus
 * @since 2026/12/29
 */
@Mapper
public interface ProfileChangeDao extends BaseMapper<ProfileChangeEntity> {
    /**
     * 查询当前用户仍需会签的 08 单据，只返回匹配时的申请主键和乐观锁版本。
     * @param actor 经登录验证的当前用户
     * @return 本人待签申请，未命中返回空列表，读取失败向上抛出
     */
    List<ProfileChangeEntity> pendingCountersigns(@Param("actor") Long actor);
}
