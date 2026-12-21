package com.diluxue.diplus.base.module.support.errorlog;

import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.module.support.errorlog.domain.ErrorLogEntity;
import com.diluxue.diplus.base.module.support.errorlog.domain.ErrorLogVO;
import com.diluxue.diplus.base.module.support.errorlog.domain.dto.query.ErrorLogQueryDTO;

import java.util.List;

/**
 * 错误审计日志查询服务接口。
 *
 * @author Codex
 * @since 2026/08/30
 */
public interface ErrorLogService extends IService<ErrorLogEntity> {

    /**
     * 按筛选条件与可见商户范围分页查询错误审计日志（默认隐藏内部堆栈与异常消息）。
     *
     * @param queryDTO 分页与筛选参数（含服务端注入的可见商户集合）
     * @return 分页错误日志视图结果
     */
    PageResult<ErrorLogVO> queryPage(ErrorLogQueryDTO queryDTO);

    /**
     * 查询单条错误审计日志详情（默认隐藏内部堆栈）。
     *
     * @param id 日志记录主键
     * @return 错误日志详情视图
     */
    ErrorLogVO queryDetail(Long id);

    /**
     * 查询单条错误审计日志详情（不限制商户范围，按权限决定是否返回异常堆栈）。
     *
     * @param id 日志记录主键
     * @param includeStack 是否包含系统异常堆栈与内部异常消息
     * @return 错误日志详情视图
     */
    ErrorLogVO queryDetail(Long id, boolean includeStack);

    List<ErrorLogVO> queryExport(ErrorLogQueryDTO queryDTO);
}
