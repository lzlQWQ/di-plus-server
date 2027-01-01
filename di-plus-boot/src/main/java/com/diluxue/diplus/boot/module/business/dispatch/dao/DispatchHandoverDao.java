package com.diluxue.diplus.boot.module.business.dispatch.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.dispatch.domain.entity.DispatchHandoverEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 派工交接关联。所有业务访问先通过原派工记录范围，反向检查仅验证存在性。
 * @author DiPlus
 * @since 2027/01/01
 */
@Mapper
public interface DispatchHandoverDao extends BaseMapper<DispatchHandoverEntity> {
}
