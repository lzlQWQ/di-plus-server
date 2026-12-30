package com.diluxue.diplus.boot.module.business.finance.voucher.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.finance.voucher.domain.entity.VoucherExternalClaimEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 外来记账凭证对原有账套与后续账套的编号占用，随凭证写入和释放。
 * @author DiPlus
 * @since 2026/12/30
 */
@Mapper
public interface VoucherExternalClaimDao extends BaseMapper<VoucherExternalClaimEntity> {
}
