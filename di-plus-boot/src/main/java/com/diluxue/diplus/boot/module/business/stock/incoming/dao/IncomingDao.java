package com.diluxue.diplus.boot.module.business.stock.incoming.dao;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import com.diluxue.diplus.boot.module.business.stock.incoming.domain.vo.IncomingVO;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.stock.incoming.domain.entity.IncomingEntity;

/**
 * 客供来料加工单据持久化。
 * @author DiPlus
 * @since 2026/12/29
 */
@Mapper
public interface IncomingDao extends BaseMapper<IncomingEntity> {
    /**
     * 只统计已授权做板或直收批次范围的正反向业务流水。
     * @param board 已经复核仓库、来源及归属的做板单或直收根单
     * @param dataScope 当前调用者的来料记录范围
     * @return 不带客户或库存明细的汇总，缺失流水按零计
     */
    IncomingVO progress(@Param("board") IncomingEntity board, @Param("dataScope") ResolvedDataScope dataScope);
}
