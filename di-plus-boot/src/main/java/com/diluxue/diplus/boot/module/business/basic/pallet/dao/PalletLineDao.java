package com.diluxue.diplus.boot.module.business.basic.pallet.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.basic.pallet.domain.entity.PalletLineEntity;
import java.util.Collection;
import org.apache.ibatis.annotations.Mapper;
import org.slf4j.LoggerFactory;

/**
 * 托盘当前装箱关系。
 * @author Codex
 * @since 2026/12/29
 */
@Mapper
public interface PalletLineDao extends BaseMapper<PalletLineEntity> {
    /**
     * 装箱模块锁定箱贴后检查占用 -> 锁定读取最新关系 -> 在盘时阻止改变来源。
     * @param boxIds 已锁箱贴主键
     * @throws BusinessException 任一箱已装盘
     */
    default void guardBoxes(Collection<Long> boxIds) {
        // 空集合不生成 IN 条件。
        if (boxIds == null || boxIds.isEmpty()) return;
        // 与装盘按箱贴串行，避免重复读事务使用过期快照。
        if (!selectList(Wrappers.lambdaQuery(PalletLineEntity.class).select(PalletLineEntity::getId)
                .in(PalletLineEntity::getBoxId, boxIds).last("LIMIT 1 FOR UPDATE")).isEmpty()) {
            LoggerFactory.getLogger(PalletLineDao.class).error("托盘档案 - 箱贴尚未卸盘, count: {}", boxIds.size());
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "箱贴已装盘，请先卸盘");
        }
    }
}
