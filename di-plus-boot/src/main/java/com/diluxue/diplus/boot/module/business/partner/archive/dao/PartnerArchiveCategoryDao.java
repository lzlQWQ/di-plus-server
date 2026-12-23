package com.diluxue.diplus.boot.module.business.partner.archive.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveCategoryEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 往来单位档案分类多选关系数据访问接口。
 *
 * @author lzl
 * @since 2026/12/23
 */
@Mapper
public interface PartnerArchiveCategoryDao extends BaseMapper<PartnerArchiveCategoryEntity> {
}
