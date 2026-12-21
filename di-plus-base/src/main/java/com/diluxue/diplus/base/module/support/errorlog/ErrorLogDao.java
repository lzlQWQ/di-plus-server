package com.diluxue.diplus.base.module.support.errorlog;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.module.support.errorlog.domain.ErrorLogEntity;
import com.diluxue.diplus.base.module.support.errorlog.domain.dto.query.ErrorLogQueryDTO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 错误审计日志数据访问接口。
 *
 * @author Codex
 * @since 2026/08/30
 */
@Mapper
public interface ErrorLogDao extends BaseMapper<ErrorLogEntity> {

    /**
     * 按筛选条件与可见商户范围分页查询错误日志。
     *
     * @param page 分页参数对象
     * @param query 查询筛选条件（含服务端注入的可见商户集合）
     * @return 错误日志实体列表
     */
    List<ErrorLogEntity> queryPage(Page<?> page, @Param("query") ErrorLogQueryDTO query);

    /**
     * 按筛选条件与可见商户范围查询导出候选数据（SQL 侧限制最多读取 10001 条用于上限校验）。
     *
     * @param query 查询筛选条件（含服务端注入的可见商户集合）
     * @return 导出候选错误日志实体列表
     */
    List<ErrorLogEntity> queryExport(@Param("query") ErrorLogQueryDTO query);
}
