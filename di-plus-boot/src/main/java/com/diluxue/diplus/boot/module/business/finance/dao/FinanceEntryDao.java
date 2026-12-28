package com.diluxue.diplus.boot.module.business.finance.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.finance.domain.entity.FinanceEntry;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

/**
 * 过账冲销流水。财务主单统一控制写入和记录范围。
 * @author DiPlus
 * @since 2026/12/28
 */
@Mapper
public interface FinanceEntryDao extends BaseMapper<FinanceEntry> {
    /**
     * 读取经财务原单授权的过账及冲销，发生额限定期间，计算期初时保留历史流水。
     *
     * @param ids 服务端按单据种类、归属与来源可见性筛出的本批财务单主键
     * @param endDate 记账截止日，含当日
     * @param startDate 发生额的记账起始日，含当日。需计算期初的视图传空
     * @return 按记账时间、主键倒序的带方向流水，缺少单据或截止日时不返回记录
     */
    List<FinanceEntry> movements(@Param("ids") List<Long> ids, @Param("endDate") LocalDate endDate,
                                 @Param("startDate") LocalDate startDate);
}
