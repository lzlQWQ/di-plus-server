package com.diluxue.diplus.boot.module.business.finance.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.finance.domain.entity.FinanceLine;
import org.apache.ibatis.annotations.Mapper;

/**
 * 单据科目明细。财务主单统一控制写入和记录范围。
 * @author DiPlus
 * @since 2026/12/28
 */
@Mapper
public interface FinanceLineDao extends BaseMapper<FinanceLine> {
}
