package com.diluxue.diplus.boot.module.business.finance.voucher.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.finance.voucher.domain.entity.VoucherSourceEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 记账凭证来源及占用，随父单一并写入和释放。
 * @author DiPlus
 * @since 2026/12/29
 */
@Mapper
public interface VoucherSourceDao extends BaseMapper<VoucherSourceEntity> {
}
