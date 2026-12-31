package com.diluxue.diplus.boot.module.business.mps.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsSampleEntity;
import org.apache.ibatis.annotations.Mapper;

/** 制单样衣账，普通写入与归还额度均在服务层按范围和版本更新。 */
@Mapper
public interface MpsSampleDao extends BaseMapper<MpsSampleEntity> {
}
