package com.diluxue.diplus.boot.module.business.finance.voucher.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.finance.voucher.domain.entity.VoucherEntity;
import org.apache.ibatis.annotations.Mapper;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import org.apache.ibatis.annotations.Param;

/** 财务账套、制证模板与凭证持久化。 */
@Mapper
public interface VoucherDao extends BaseMapper<VoucherEntity> {
    /** 分类与范围限定后加锁。传入受信业务类型、主键与范围，未命中返回空。 */
    Long lock(@Param("kind") String kind, @Param("id") Long id, @Param("dataScope") ResolvedDataScope dataScope);
}
