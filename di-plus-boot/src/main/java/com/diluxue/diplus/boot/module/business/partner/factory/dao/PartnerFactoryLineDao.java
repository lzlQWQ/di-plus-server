package com.diluxue.diplus.boot.module.business.partner.factory.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.entity.PartnerFactoryLineEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 加工厂生产线数据访问接口。
 *
 * <p>归属加工厂领域，常规查询与带实体乐观锁更新复用 MyBatis-Plus 父类方法；
 * 同域行锁与条件逻辑删除由 {@link PartnerFactoryDao} 统一承载在 {@code PartnerFactoryDao.xml} 中。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Mapper
public interface PartnerFactoryLineDao extends BaseMapper<PartnerFactoryLineEntity> {
}
