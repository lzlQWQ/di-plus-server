package com.diluxue.diplus.boot.module.business.stock.dao;

import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockReportVO;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 按服务端已核准的批次或仓库读取库存台账。查询失败直接向上抛出，避免以空报表掩盖异常。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Mapper
public interface StockReportDao {
    /**
     * 以过账时间汇总非零变动，冲销按实际增减方向计入收发。
     *
     * @param ids 已授权批次，缺失或为空时不返回任何记录
     * @param start 起始时刻（含），为空时从首笔开始且期初为零
     * @param end 截止时刻（不含），为空时不限
     * @return 截止前有流水的各批次期初、入库、出库和期末数量
     */
    List<StockReportVO> periods(@Param("ids") Collection<Long> ids, @Param("start") LocalDateTime start,
                                @Param("end") LocalDateTime end);

    /**
     * 按最后实际入库日期计算库龄，冲销不更新实际收发时间。
     *
     * @param ids 已授权批次，缺失或为空时不返回任何记录
     * @param today 业务时区的统计日期
     * @return 最后入库与出库时间和库龄，缺少对应流水的字段为空
     */
    List<StockReportVO> ages(@Param("ids") Collection<Long> ids, @Param("today") LocalDate today);

    /**
     * 倒序读取单个批次的非零流水，每笔结存包含起始时刻和本页之前的所有变动。
     *
     * @param lotId 已核准仓库和来源的批次主键，缺失时无记录
     * @param start 起始时刻（含），为空时不限
     * @param end 截止时刻（不含），为空时不限
     * @param offset 跳过的流水笔数
     * @param size 本页最多返回的流水笔数
     * @return 仅含动作、时间、流水主键及数量的明细
     */
    List<StockReportVO.Event> events(@Param("lotId") Long lotId, @Param("start") LocalDateTime start,
                                     @Param("end") LocalDateTime end, @Param("offset") long offset,
                                     @Param("size") int size);

    /**
     * 执行流程：限定本页专账事件 -> 按增减方向核对物料和实际批次 -> 仅返回待授权的原行键。
     * @param lotId 已核验的专账批次
     * @param materialId 已核验的专账物料
     * @param eventIds 本页的一段实存流水键，空集合不返回记录
     * @return 原单候选，不含任何单号、人员和金额
     */
    List<DedicatedSource> dedicatedSources(@Param("lotId") Long lotId, @Param("materialId") Long materialId,
                                           @Param("eventIds") Collection<Long> eventIds);

    /**
     * 专用库存内部反查投影，不进入流水的对外数据结构。
     * @param eventId 当前流水主键
     * @param recordId 库存明细主键
     * @param kind 待核原单类别
     * @author DiPlus
     * @since 2026/12/31
     */
    record DedicatedSource(Long eventId, Long recordId, String kind) {}

    /**
     * 按流水明细的相同口径统计笔数。
     *
     * @param lotId 已核准仓库和来源的批次主键，缺失时无记录
     * @param start 起始时刻（含），为空时不限
     * @param end 截止时刻（不含），为空时不限
     * @return 区间内非零流水总笔数
     */
    long eventCount(@Param("lotId") Long lotId, @Param("start") LocalDateTime start,
                    @Param("end") LocalDateTime end);

    /**
     * 按授权仓库读取审核生效的安全库存，包括尚无批次的商品。
     *
     * @param warehouses 已授权仓库，缺失或为空时不返回任何记录
     * @return 交由服务层复核来源权限的安全库存明细
     */
    List<Safety> limits(@Param("warehouses") Collection<Long> warehouses);

    /**
     * 安全库存跨表投影，来源与商品标识仅供服务层复核和分组。
     *
     * @param id 安全库存行主键
     * @param documentId 来源单据主键
     * @param warehouseId 生效仓库
     * @param materialId 面辅料主键，与成品二选一
     * @param styleId 成品款号主键，与面辅料二选一
     * @param unit 阈值对应的库存单位
     * @param lowerQuantity 可用量下限
     * @param upperQuantity 可用量上限，为空时不限制
     * @author DiPlus
     * @since 2026/12/28
     */
    public record Safety(Long id, Long documentId, Long warehouseId, Long materialId, Long styleId,
                         String unit, BigDecimal lowerQuantity, BigDecimal upperQuantity, String color, String spec, String materialBarcode) {
        /** 空维度沿用整商品口径。列表、下钻和转采购必须按同一规则归集。 */
        public boolean matches(String lotColor, String lotSpec) {
            return (color == null || color.equals(lotColor)) && (spec == null || spec.equals(lotSpec));
        }
    }
}
