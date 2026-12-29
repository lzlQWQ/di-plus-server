package com.diluxue.diplus.boot.module.business.cooperation.dao;

import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationLine;
import java.util.Collection;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 只供外购、外协、物料加工在已鉴权的来源单锁内复核总量。跨部门占用只返回来源行键和数量。
 * @author DiPlus
 * @since 2026/12/28
 */
@Mapper
public interface CooperationAllocationDao {
    /**
     * 汇总已审加工产出。只在有权生产订单锁内检查完整性，不对外返回占用明细。
     * @param orderId 已获授权的生产订单
     * @param exclude 当前受审或调整中的加工单
     * @return 按冻结用料主键汇总的已审数量，无占用为空
     */
    List<CooperationLine> processed(@Param("orderId") Long orderId, @Param("exclude") Long exclude);

    /** 按制单行汇总跨工序自制及外协净入库量，排除当前编辑的单据。 */
    List<CooperationLine> mpsReceived(@Param("mpsLineIds") Collection<Long> mpsLineIds,
                                      @Param("exceptStockId") Long exceptStockId, @Param("exceptCoopId") Long exceptCoopId);

    /** 按制单行汇总本工序有效外协加工占用。 */
    List<CooperationLine> mpsUsed(@Param("productionId") Long productionId, @Param("mpsId") Long mpsId,
                                  @Param("processId") Long processId, @Param("exclude") Long exclude);

    /**
     * 按来源行合并所有未作废的占用；已过账退货只抵消原入库占用，结算不释放。
     * @param source 已核验的来源单
     * @param exclude 编辑或冲销时排除的业务单，查选项时为空
     * @return 来源行及净占用，不存在时返回空集合
     */
    List<CooperationLine> reserved(@Param("source") Long source, @Param("exclude") Long exclude);

    /**
     * 生产单锁内计算分工序可加工数量，所有有效外协单均占量。
     * @param orderId 权限内的生产订单
     * @param processId 外发工序，空代表未指定
     * @param exclude 编辑时排除当前外协单
     * @param lock 仅业务写入时需锁定生产行
     * @return 生产行及剩余数，来源已删除时无行
     */
    List<CooperationLine> productionAvailable(@Param("orderId") Long orderId,
                                              @Param("processId") Long processId, @Param("exclude") Long exclude,
                                              @Param("lock") boolean lock);
}
