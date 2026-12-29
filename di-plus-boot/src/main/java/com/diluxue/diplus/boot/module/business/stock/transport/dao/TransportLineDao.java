package com.diluxue.diplus.boot.module.business.stock.transport.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.stock.transport.domain.entity.TransportLine;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.time.LocalDateTime;

/**
 * 库存管理 · 预约与装运货品行读写。
 * @author DiPlus
 * @since 2026/12/29
 */
@Mapper
public interface TransportLineDao extends BaseMapper<TransportLine> {
    /** 仅按已锁定单头和已授权来源查找旧行键，包含已删除明细。 */
    TransportLine previous(@Param("row") TransportLine row);

    /** 仅允许同单同源恢复，保留原始创建记录并推进版本。 */
    int restore(@Param("row") TransportLine row, @Param("actor") Long actor, @Param("time") LocalDateTime time);
}
