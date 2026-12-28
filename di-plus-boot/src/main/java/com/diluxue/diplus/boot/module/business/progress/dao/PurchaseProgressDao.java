package com.diluxue.diplus.boot.module.business.progress.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.progress.domain.entity.PurchaseProgressEvent;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.Collection;
import java.util.List;

/**
 * 按已获授权的采购行批量查阅和追加进度事件。
 * @author DiPlus
 * @since 2026/12/29
 */
@Mapper
public interface PurchaseProgressDao extends BaseMapper<PurchaseProgressEvent> {
    /** 每行只取最新事件，避免跟进历史随列表页重复加载。 */
    List<PurchaseProgressEvent> latest(@Param("ids") Collection<Long> ids);
}
