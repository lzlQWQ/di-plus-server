package com.diluxue.diplus.boot.module.business.notice.dao;

import com.diluxue.diplus.boot.module.business.notice.domain.entity.NoticeLine;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 跨单据的需求占用只按有权来源取合计，不返回其他部门的单据或人员。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Mapper
public interface NoticeSourceDao {
    /** 生产订单通过部门范围核验后取当前锁并清理同事务旧查询，防止通知与直接领料并发超出计划。 */
    Long lockPlan(@Param("order") Long order);

    /** 制单为空时计算整张生产单占量，否则只计该制单。当前编辑的通知单头和行整体排除。 */
    List<NoticeLine> occupied(@Param("order") Long order, @Param("mps") Long mps, @Param("except") Long except);

    /**
     * 在已授权生产单写锁内查找待处理领料来源，供撤审或取消确认前逐行核验。
     * @param order 已核实范围及版本的生产订单主键
     * @return 未转通知及未过账领料的去重用料和配码键，不含其他部门的单号、仓库或数量
     */
    List<NoticeLine> pendingIssues(@Param("order") Long order);

    /** 仅加回同一外协单、同一通知的有效用料行，绝不排除领料单。 */
    List<NoticeLine> original(@Param("source") Long source, @Param("except") Long except);
}
