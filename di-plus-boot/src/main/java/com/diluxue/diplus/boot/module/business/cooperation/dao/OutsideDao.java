package com.diluxue.diplus.boot.module.business.cooperation.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationLine;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.OutsideEventEntity;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 在外库存以已授权的原领料行作为唯一批次边界。查询失败向上抛出，禁止使用零余额兜底。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Mapper
public interface OutsideDao extends BaseMapper<OutsideEventEntity> {
    /** 一次只取一段授权领料行及其单头必需字段，不加载整表单头或明细。 */
    record Pick(Long id, Long documentId, Long sourceLineId, Long stockId, Long materialId, String spec,
                LocalDateTime createTime, String kind, String number, Long sourceId, Long warehouseId, LocalDate date) {
        /** 转为原单头模型，供原单权限、引用与动态字段校验复用。 */
        public CooperationDocument header() {
            var doc = new CooperationDocument();
            doc.id = documentId;
            doc.kind = kind;
            doc.number = number;
            doc.sourceId = sourceId;
            doc.warehouseId = warehouseId;
            doc.date = date;
            return doc;
        }

        /** 转为批量核验所需的明细维度，不包含无关的价格或备注。 */
        public CooperationLine line() {
            var row = new CooperationLine();
            row.id = id;
            row.documentId = documentId;
            row.sourceLineId = sourceLineId;
            row.stockId = stockId;
            row.materialId = materialId;
            row.spec = spec;
            return row;
        }
    }

    /**
     * 先按单头范围、原发料仓和业务条件收敛，再按创建时间和主键取下一段实际过账领料行。
     * @param scope 仅服务端构造的单头授权条件，缺失时不命中
     * @param lineId 流水下钻定位的领料行，列表查询时为空
     * @param cursor 上一段最后一行，首段为空
     * @param limit 本次内部装载行数
     * @return 严格按时间与主键倒序的候选行
     */
    List<Pick> picks(@Param(Constants.WRAPPER) LambdaQueryWrapper<CooperationDocument> scope,
                     @Param("lineId") Long lineId, @Param("cursor") Pick cursor, @Param("limit") int limit);

    /** 按同一领料行合并各次过账冲销与尚待过账的退料、核销预留。 */
    record Totals(Long id, BigDecimal quantity, BigDecimal returned, BigDecimal consumed,
                  BigDecimal lossQuantity, BigDecimal reserved) {}

    /** 仅供服务端按单据范围核对原单号，不直接返回技术主键与未授权的原始数量。 */
    record Movement(Long id, Long documentId, String kind, String action, LocalDateTime eventTime,
                    BigDecimal delta, BigDecimal lossQuantity, BigDecimal runningBalance) {}

    /**
     * 对有领料历史的明细求净发料及占用，已冲销历史保留为零余额。
     * @param ids 已校验领料及工厂、物料和原仓范围的明细主键，空时不命中
     * @return 按创建时间、行主键倒序的台账分量，不返回其他单据的身份或价格
     */
    List<Totals> totals(@Param("ids") Collection<Long> ids);

    /**
     * 合并原库存出库流水和在外退料核销流水，按时间和流水主键计算滚动余额。
     * @param lineId 已核准的领料行主键
     * @return 原领料行的实际过账、冲销历史，越权行不得调用本方法
     */
    List<Movement> history(@Param("lineId") Long lineId);
}
