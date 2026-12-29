package com.diluxue.diplus.boot.module.business.finance.voucher.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.finance.voucher.domain.entity.VoucherLine;
import org.apache.ibatis.annotations.Mapper;

/** 记账凭证分录持久化。 */
@Mapper
public interface VoucherLineDao extends BaseMapper<VoucherLine> {
}
