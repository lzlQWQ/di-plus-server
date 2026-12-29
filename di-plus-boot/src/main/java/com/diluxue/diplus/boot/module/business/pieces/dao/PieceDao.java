package com.diluxue.diplus.boot.module.business.pieces.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.pieces.domain.entity.PieceEntity;
import java.util.Collection;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 裁片与半成品专账，单张工票为收发与追溯的最小单位。
 * @author DiPlus
 * @since 2026/12/29
 */
@Mapper
public interface PieceDao extends BaseMapper<PieceEntity> {
    /** 持有工票锁后当前读，防止旧快照漏算其他单据。 */
    List<PieceEntity> locked(@Param("ids") Collection<Long> ids);
}
