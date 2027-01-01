package com.diluxue.diplus.boot.module.business.cutting.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.cutting.domain.entity.CuttingCrewEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 只由完成主单范围校验的裁剪服务维护实际责任人。
 * @author DiPlus
 * @since 2027/01/01
 */
@Mapper
public interface CuttingCrewDao extends BaseMapper<CuttingCrewEntity> {
    // 主键和有效性由裁剪计划主表控制。
}
