package com.diluxue.diplus.boot.module.business.finance.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.finance.domain.entity.FinanceLine;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.Collection;
import java.util.List;

/**
 * 单据科目明细。财务主单统一控制写入和记录范围。
 * @author DiPlus
 * @since 2026/12/28
 */
@Mapper
public interface FinanceLineDao extends BaseMapper<FinanceLine> {
    /** 按来源合计有效草稿及已过账占用，编辑排除本单，不泄露其他部门记录。 */
    List<FinanceLine> allocations(@Param("type") String type, @Param("ids") Collection<Long> ids,
                                  @Param("excluding") Long excluding);
}
