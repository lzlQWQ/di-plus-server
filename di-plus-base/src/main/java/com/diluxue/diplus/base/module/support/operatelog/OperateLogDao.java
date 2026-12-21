package com.diluxue.diplus.base.module.support.operatelog;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.module.support.operatelog.domain.OperateLogEntity;
import com.diluxue.diplus.base.module.support.operatelog.domain.dto.query.OperateLogQueryDTO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 请求操作审计日志数据访问接口。
 *
 * @author lzl
 * @date 2026-08-19
 */
@Mapper
public interface OperateLogDao extends BaseMapper<OperateLogEntity> {

    /**
     * 按筛选条件与可见商户范围分页查询操作日志。
     *
     * @param page 分页参数对象
     * @param queryDTO 查询筛选条件（含服务端注入的可见商户集合）
     * @return 当前页操作日志实体列表
     */
    List<OperateLogEntity> queryPage(Page<?> page, @Param("query") OperateLogQueryDTO queryDTO);

    /**
     * 按筛选条件与可见商户范围查询导出候选数据（SQL 侧限制最多读取 10001 条用于上限判断）。
     *
     * @param queryDTO 导出查询条件（含服务端注入的可见商户集合）
     * @return 导出候选操作日志实体列表
     */
    List<OperateLogEntity> queryExport(@Param("query") OperateLogQueryDTO queryDTO);

    void deleteByIds(@Param("idList") List<Long> idList);
}
