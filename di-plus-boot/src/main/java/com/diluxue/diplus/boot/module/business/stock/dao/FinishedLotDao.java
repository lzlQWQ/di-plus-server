package com.diluxue.diplus.boot.module.business.stock.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.FinishedLotChange;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 成品批次变更及占用来源。只在授权业务服务内使用。
 * @author DiPlus
 * @since 2026/12/29
 */
@Mapper
public interface FinishedLotDao extends BaseMapper<FinishedLotChange> {
    /** 来源单及实际占用，合并为带符号调整量，未裁剪数据不得直接输出。 */
    record Claim(Long id, Long documentId, String kind, BigDecimal quantity, boolean cooperation, boolean merged) {}

    /** 查询实际扣减可用的明细及关联调整行，查不到返回空集合。
     * @param id 成品批次主键
     * @return 单行来源键、类别及数量
     */
    List<Claim> claims(@Param("id") Long id);

    /** 复核尚未完成的盘点、入出库调整等挂单。
     * @param ids 已经锁定的成品批次
     * @return 任一批次仍有关联挂单时为真
     */
    boolean pending(@Param("ids") Collection<Long> ids);

    /** 比对来源业务归属、价格及备注，无法逐行确认相同则拒绝合并。
     * @param ids 成品批次主键集合
     * @return 完全一致的行数，不一致时返回零
     */
    int compatible(@Param("ids") Collection<Long> ids);
}
