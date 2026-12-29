package com.diluxue.diplus.boot.module.business.stock.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockMonth;
import com.diluxue.diplus.boot.module.business.stock.service.StockLots.Lot;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 月结状态与成品、物料批次范围。期间数量复用收发存查询。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Mapper
public interface StockMonthDao extends BaseMapper<StockMonth> {
    /** 成品历史批次及第一次发生非零变动的过账时间。 */
    class Batch extends Lot {
        /** 确定首个待结月及期末前已经入账的批次。 */
        public LocalDateTime firstEvent;
    }

    /**
     * 获取指定仓的成品批次，包含已冲销批次，调用方必须复核款号授权。
     * @param warehouseId 已核准仓库
     * @return 按批次倒序返回，不存在时为空集合，查询失败向上抛出
     */
    List<Batch> batches(@Param("warehouseId") Long warehouseId);

    /**
     * 物料历史批次，同仓的成品批次永不混入。
     * @param warehouseId 已核准仓库
     * @return 按批次倒序返回，不存在时为空集合，查询失败向上抛出
     */
    List<Batch> materialBatches(@Param("warehouseId") Long warehouseId);

    /**
     * 在仓库共享锁内以当前读核对源仓和目标仓的封账边界。
     * @param ids 升序去重的已锁仓库主键
     * @return 任一仓最近的封账月份，未封账返回空，读取失败回滚
     */
    LocalDate latest(@Param("ids") List<Long> ids);

    /**
     * 仅检查物料封账边界，成品月结不影响物料。
     * @param ids 升序去重的已锁仓库主键
     * @return 任一仓最近的物料封账月份，未封账返回空，读取失败回滚
     */
    LocalDate latestMaterial(@Param("ids") List<Long> ids);

    /**
     * 整仓封账前核对每个中间月末，禁止用后续月份的入库抵平前期负数。
     * @param ids 经整仓来源授权复核的成品或物料批次
     * @param end 最后待结月份的下一月首日零点
     * @return 任一月末余额为负返回真，查询失败回滚
     */
    boolean hasDeficit(@Param("ids") List<Long> ids, @Param("end") LocalDateTime end);

    /** 锁定、解锁及重算保留原月结人和时间，更新版本及独立审计。 */
    int revise(@Param("state") StockMonth state, @Param("locked") boolean locked);

    /** 供应商送货按业务日期独立封账，关期边界和版本始终在同一行。 */
    class Delivery {
        /** 最早封账月份，最后一次撤销时一并释放。 */
        public LocalDate firstPeriod;
        /** 最后封账月份，空表示未封账。 */
        public LocalDate latest;
        /** 每次单月推进或撤销递增。 */
        public Integer version;
    }

    /** 普通查询使用一致性快照，送货写入共享锁，送货月结独占锁。 */
    Delivery delivery(@Param("exclusive") Boolean exclusive);

    /** 仅在关期行仍是期望版本时推进或撤回一个月。 */
    int changeDelivery(@Param("state") Delivery state, @Param("previous") LocalDate previous, @Param("userId") Long userId);
}
