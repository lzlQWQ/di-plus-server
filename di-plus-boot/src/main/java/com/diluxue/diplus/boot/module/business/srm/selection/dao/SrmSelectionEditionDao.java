package com.diluxue.diplus.boot.module.business.srm.selection.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.srm.selection.domain.entity.SrmSelectionEditionEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 选商报表版本元数据与只追加的封存依据。
 * @author Codex
 * @since 2026/12/29
 */
@Mapper
public interface SrmSelectionEditionDao extends BaseMapper<SrmSelectionEditionEntity> {
}
