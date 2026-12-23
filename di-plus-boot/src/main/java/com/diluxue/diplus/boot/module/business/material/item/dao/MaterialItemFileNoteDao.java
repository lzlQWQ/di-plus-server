package com.diluxue.diplus.boot.module.business.material.item.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemFileNoteEntity;
import org.apache.ibatis.annotations.Mapper;

/** 面辅料图档说明，仅通过已授权主档读写。 */
@Mapper
public interface MaterialItemFileNoteDao extends BaseMapper<MaterialItemFileNoteEntity> {
}
