package com.diluxue.diplus.boot.module.business.reportnote.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.reportnote.domain.entity.ReportNoteEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 报表备注按资源与已核验行键读写。
 * @author DiPlus
 * @since 2026/12/29
 */
@Mapper
public interface ReportNoteDao extends BaseMapper<ReportNoteEntity> {}
