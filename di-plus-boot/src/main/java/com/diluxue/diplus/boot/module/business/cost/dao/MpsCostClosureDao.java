package com.diluxue.diplus.boot.module.business.cost.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.cost.domain.entity.MpsCostClosureEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 归集事件只追加。制单行锁与原核算共用，联合唯一键防止同版重复提交。
 * @author DiPlus
 * @since 2027/01/01
 */
@Mapper
public interface MpsCostClosureDao extends BaseMapper<MpsCostClosureEntity> {
}
