package com.diluxue.diplus.boot.module.business.cost.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.boot.module.business.cost.domain.entity.MpsCostEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

/**
 * 核算事件沿制单读取，原单锁与成本修订号共同串行化确认和撤销。
 * @author DiPlus
 * @since 2026/12/29
 */
@Mapper
public interface MpsCostDao extends BaseMapper<MpsCostEntity> {
    /**
     * 批量查每张制单末次事件，按修订号而非主键或时间戳判定。
     * @param ids 非空制单主键集
     * @return 末次事件主键集，查询异常由调用事务处理
     */
    List<Long> latestIds(@Param("ids") List<Long> ids);

    /**
     * 制单操作已持有单头锁，当前读最后一次核算状态 -> 删除时保护所有历史，撤审时保护有效确认。
     * @param mpsId 已锁制单
     * @param deleting 是否物理或逻辑删除
     * @return 存在不可破坏的核算依据时为真，查询失败向上抛出
     */
    default boolean inUseByMps(Long mpsId, boolean deleting) {
        // 使用制单和流水号唯一索引读取已提交的最新状态
        var last = selectOne(Wrappers.lambdaQuery(MpsCostEntity.class).select(MpsCostEntity::getConfirmed)
                .eq(MpsCostEntity::getMpsId, mpsId).orderByDesc(MpsCostEntity::getRevision).last("LIMIT 1 FOR UPDATE"));
        return last != null && (deleting || last.getConfirmed());
    }

    /**
     * 已持有生产制单排他锁，检查同一修订的末次归集状态。只返回是否结案。
     * @param id 制单主键
     * @param revision 原确认修订
     * @return 核算是否仍在结案期间
     */
    boolean closureActive(@Param("id") Long id, @Param("revision") Integer revision);
}
