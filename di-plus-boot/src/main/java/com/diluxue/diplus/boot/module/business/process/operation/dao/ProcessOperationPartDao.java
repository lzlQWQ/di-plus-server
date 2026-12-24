package com.diluxue.diplus.boot.module.business.process.operation.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.process.operation.domain.entity.ProcessOperationPartEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 工序与部位唯一关联表数据访问接口（映射 {@code process_operation_part}）。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Mapper
public interface ProcessOperationPartDao extends BaseMapper<ProcessOperationPartEntity> {
}
