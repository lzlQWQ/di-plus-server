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
 * 月结状态与成品批次范围。期间数量复用收发存查询。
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
     * 在仓库共享锁内以当前读核对源仓和目标仓的封账边界。
     * @param ids 升序去重的已锁仓库主键
     * @return 任一仓最近的封账月份，未封账返回空，读取失败回滚
     */
    LocalDate latest(@Param("ids") List<Long> ids);
}
