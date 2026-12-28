package com.diluxue.diplus.boot.module.business.finance.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.finance.domain.entity.FinanceEntry;
import org.apache.ibatis.annotations.Mapper;

/**
 * 过账冲销流水。财务主单统一控制写入和记录范围。
 * @author DiPlus
 * @since 2026/12/28
 */
@Mapper
public interface FinanceEntryDao extends BaseMapper<FinanceEntry> {
}
