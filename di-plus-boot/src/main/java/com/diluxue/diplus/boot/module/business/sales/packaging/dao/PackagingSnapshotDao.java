package com.diluxue.diplus.boot.module.business.sales.packaging.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.sales.packaging.domain.entity.PackagingSnapshotEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 启用快照写入与原方案下的历史查询。
 * @author DiPlus
 * @since 2026/12/29
 */
@Mapper
public interface PackagingSnapshotDao extends BaseMapper<PackagingSnapshotEntity> {
}
