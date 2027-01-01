package com.diluxue.diplus.boot.module.business.stock.incoming.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.stock.incoming.domain.entity.IncomingProcessLink;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 只在已授权主单下读写工序，删除档案时另按档案主键全范围检查有效引用。
 * @author DiPlus
 * @since 2026/12/31
 */
@Mapper
public interface IncomingProcessLinkDao extends BaseMapper<IncomingProcessLink> {
    /**
     * 测试是否存在仍然有效的来料单关联，不返回单号、部门或关联数量。
     * @param processId 已经核权并持有排它锁的原工序键
     * @return 命中时为 1，未命中为空，查询异常由外层事务中止删除
     */
    Integer inUse(@Param("processId") Long processId);
}
