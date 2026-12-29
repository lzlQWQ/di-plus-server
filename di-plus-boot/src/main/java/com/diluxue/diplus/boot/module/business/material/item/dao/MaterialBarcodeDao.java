package com.diluxue.diplus.boot.module.business.material.item.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialBarcodeEntity;
import org.apache.ibatis.annotations.Mapper;

/** 主档授权后才能读取或补齐条码。 */
@Mapper
public interface MaterialBarcodeDao extends BaseMapper<MaterialBarcodeEntity> {
}
