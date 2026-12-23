package com.diluxue.diplus.base.module.support.datachangelog.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.base.module.support.datachangelog.domain.entity.DataChangeLogEntity;
import com.diluxue.diplus.base.module.support.datachangelog.domain.vo.DataChangeLogVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * 数据变更审计日志数据访问接口。
 *
 * @author lzl
 * @date 2026-08-19
 */
@Mapper
public interface DataChangeLogDao extends BaseMapper<DataChangeLogEntity> {

    /**
     * 按业务类型与业务主键查询关联的数据变更记录列表。
     *
     * @param dataId 被变更业务数据主键
     * @param dataType 业务类型编码
     * @return 匹配的数据变更日志视图列表
     */
    List<DataChangeLogVO> selectRecord(@Param("dataId") Long dataId, @Param("dataType") Integer dataType);

    /**
     * 按筛选条件与可见商户范围分页查询数据变更日志。
     *
     * @param page 分页参数对象
     * @param queryDTO 查询筛选条件（含服务端注入的可见商户集合）
     * @return 当前页数据变更日志视图列表
     */
    List<DataChangeLogVO> queryPage(Page<?> page, @Param("query") DataChangeLogQueryDTO queryDTO);

    /**
     * 按筛选条件与可见商户范围查询导出候选数据（SQL 侧限制最多返回 10001 条供服务层校验上限）。
     *
     * @param queryDTO 查询筛选条件（含服务端注入的可见商户集合）
     * @return 导出候选数据变更日志视图列表
     */
    List<DataChangeLogVO> queryExport(@Param("query") DataChangeLogQueryDTO queryDTO);

    /**
     * 按可信业务类型与目标数据主键分页查询受控操作摘要，不读取字段差异及原始前后快照。
     *
     * @param page 分页参数对象
     * @param queryDTO 业务服务覆盖目标业务类型与主键后的查询条件
     * @return 仅含受控摘要列的日志视图列表
     */
    List<DataChangeLogVO> queryByTarget(Page<?> page, @Param("query") DataChangeLogQueryDTO queryDTO);
}
