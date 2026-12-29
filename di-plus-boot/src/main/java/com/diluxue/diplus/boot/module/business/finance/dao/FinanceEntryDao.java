package com.diluxue.diplus.boot.module.business.finance.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.finance.domain.entity.FinanceEntry;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 过账冲销流水。财务主单统一控制写入和记录范围。
 * @author DiPlus
 * @since 2026/12/28
 */
@Mapper
public interface FinanceEntryDao extends BaseMapper<FinanceEntry> {
    /** 过账时一次性冻结已核对的对账来源。旧过账和冲销不触发。 */
    int captureSeason(@Param("id") Long id);

    /** 季节查询内部行，关联款号仅用于权限复核。 */
    record Season(Long documentId, String sourceType, Long styleId, String season, BigDecimal amount) {}

    /** 只读取过账快照，返回每一对账行保留的原币金额。 */
    List<Season> seasonRows(@Param("ids") List<Long> ids);

    /** 生效的收付款或核销关系，金额为原币正数。历史核销时间不明时金额为空，禁止按零计算。 */
    record Link(Long documentId, Long relatedId, String kind, BigDecimal amount) {}

    /** 仅可传已授权的单据，查到的另一侧还需验证来源与行权限。 */
    List<Link> links(@Param("ids") List<Long> ids, @Param("kind") String kind,
                     @Param("openAsOf") LocalDateTime openAsOf);

    /**
     * 读取经财务原单授权的过账及冲销，发生额限定期间，计算期初时保留历史流水。
     *
     * @param ids 服务端按单据种类、归属与来源可见性筛出的本批财务单主键
     * @param endDate 记账截止日，含当日
     * @param startDate 发生额的记账起始日，含当日。需计算期初的视图传空
     * @param openAsOf 指定未结时点时只取该时点尚未冲销的原过账
     * @return 按记账时间、主键倒序的带方向流水，缺少单据或截止日时不返回记录
     */
    List<FinanceEntry> movements(@Param("ids") List<Long> ids, @Param("endDate") LocalDate endDate,
                                 @Param("startDate") LocalDate startDate, @Param("openAsOf") LocalDateTime openAsOf);
}
