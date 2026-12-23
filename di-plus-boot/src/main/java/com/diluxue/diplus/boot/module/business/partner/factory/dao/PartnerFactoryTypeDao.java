package com.diluxue.diplus.boot.module.business.partner.factory.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.entity.PartnerFactoryTypeEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 加工厂与加工类型多选关系数据访问接口。
 *
 * <p>归属往来单位加工厂领域，供加工类型删除前全量有效引用检查及加工厂档案同步维护使用。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Mapper
public interface PartnerFactoryTypeDao extends BaseMapper<PartnerFactoryTypeEntity> {
}
