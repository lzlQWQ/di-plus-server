package com.diluxue.diplus.boot.module.business.partner.supplier.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.entity.PartnerSupplierPayTypeEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 供应商付款方式明细持久化 DAO，承载标准单表 CRUD 及乐观锁更新。
 *
 * @author lzl
 * @since 2026/12/23
 */
@Mapper
public interface PartnerSupplierPayTypeDao extends BaseMapper<PartnerSupplierPayTypeEntity> {
}
