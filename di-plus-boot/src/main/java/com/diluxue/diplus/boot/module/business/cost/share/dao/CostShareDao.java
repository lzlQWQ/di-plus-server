package com.diluxue.diplus.boot.module.business.cost.share.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.cost.share.domain.entity.CostShareEntity;
import java.time.LocalDate;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 成本分摊单持久化。 */
@Mapper
public interface CostShareDao extends BaseMapper<CostShareEntity> {
    /**
     * 结转和制证前锁定可操作的单据。
     * @param id 分摊单
     * @param dataScope 当前普通写入范围
     * @return 无权或不存在返回空
     */
    Long lock(@Param("id") Long id, @Param("dataScope") ResolvedDataScope dataScope);

    /**
     * 在当前普通范围内筛出与原单有同版制单交集的已结转分摊单。
     * @param id 已验证访问权的已结转分摊单
     * @param through 归属月最后一天，含当日
     * @param dataScope 当前普通数据范围
     * @return 仅返回核对月份及工资来源所需的单头，缺失范围返回空
     */
    List<CostShareEntity> postedRounds(@Param("id") Long id, @Param("through") LocalDate through,
                                        @Param("dataScope") ResolvedDataScope dataScope);

    /**
     * 制单已锁定，跨部门检查是否仍有分摊，不输出单据信息。
     * @param id 制单
     * @return 是否占用，查询异常回滚
     */
    boolean mpsUsed(@Param("id") Long id);

    /**
     * 工资单已锁定，跨部门检查有效结转及草稿。
     * @param id 工资单
     * @return 是否占用，查询异常回滚
     */
    boolean wageUsed(@Param("id") Long id);

    /**
     * 根据已授权制单及确认修订，列出须复核的全部已审分摊单键。不能先按人员缩小分母。
     * @param mpsId 目标制单
     * @param revision 原确认修订
     * @return 待逐单复核的内部主键，任一单失权时调用方必须整次拒绝
     */
    List<Long> allocationIds(@Param("mpsId") Long mpsId, @Param("revision") Integer revision);
}
