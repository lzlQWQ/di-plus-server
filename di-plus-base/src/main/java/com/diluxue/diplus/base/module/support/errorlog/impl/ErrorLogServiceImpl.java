package com.diluxue.diplus.base.module.support.errorlog.impl;

import com.diluxue.diplus.base.common.util.RequestUtil;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.DateFormatterEnum;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.module.support.errorlog.ErrorLogDao;
import com.diluxue.diplus.base.module.support.errorlog.ErrorLogService;
import com.diluxue.diplus.base.module.support.errorlog.domain.ErrorLogEntity;
import com.diluxue.diplus.base.module.support.errorlog.domain.ErrorLogVO;
import com.diluxue.diplus.base.module.support.errorlog.domain.dto.query.ErrorLogQueryDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

/**
 * 错误审计日志查询服务实现。
 *
 * @author Codex
 * @since 2026/08/30
 */
@Slf4j
@Service
public class ErrorLogServiceImpl extends ServiceImpl<ErrorLogDao, ErrorLogEntity> implements ErrorLogService {

    /** 单次导出允许的最大记录行数上限。 */
    private static final int MAX_EXPORT_SIZE = 10_000;

    /** 查询未指定起始日期时默认回溯的天数。 */
    private static final long DEFAULT_QUERY_DAYS = 7L;

    /** 配合 SQL 右开区间过滤时默认结束日期的次日偏移天数。 */
    private static final long EXCLUSIVE_END_DAY_OFFSET = 1L;

    /** 单次查询或导出允许的最大时间窗口月数跨度。 */
    private static final long MAX_QUERY_MONTHS = 3L;

    /**
     * 按筛选条件与可见商户范围分页查询错误审计日志。
     *
     * 执行流程：补齐默认查询起止日期 -> 校验日期跨度不超过三个月 -> 构造分页查询对象 ->
     * 执行数据库分页查询 -> 将实体映射为剥离堆栈信息的视图列表 -> 封装并返回分页结果。
     *
     * @param queryDTO 分页与筛选参数（含服务端注入的可见商户集合）
     * @return 分页错误日志视图结果
     */
    @Override
    public PageResult<ErrorLogVO> queryPage(ErrorLogQueryDTO queryDTO) {
        // 补齐未传入的默认最近七天查询起止日期
        fillDefaultDate(queryDTO);
        // 校验起止日期先后顺序与三个月最大跨度限制
        validateDateRange(queryDTO);
        // 构造 MyBatis-Plus 分页参数载体
        Page<?> page = PageUtil.convert2PageQuery(queryDTO);
        // 查询当前页错误日志实体列表
        List<ErrorLogEntity> entities = super.baseMapper.queryPage(page, queryDTO);
        // 将实体列表转换为默认隐藏异常堆栈的视图列表
        List<ErrorLogVO> list = entities.stream()
                .map(entity -> toView(entity, false))
                .toList();
        // 封装统一分页响应结构并返回
        return PageUtil.convert2PageResult(page, list);
    }

    /**
     * 查询单条错误审计日志详情（默认隐藏内部堆栈）。
     *
     * 执行流程：委托带堆栈开关的重载方法并将开关置为 false -> 返回详情视图。
     *
     * @param id 日志记录主键
     * @return 错误日志详情视图
     */
    @Override
    public ErrorLogVO queryDetail(Long id) {
        // 默认不返回内部系统异常堆栈
        return queryDetail(id, false);
    }

    /**
     * 查询单条错误审计日志详情（不限制商户范围，按独立权限决定是否返回系统异常堆栈）。
     *
     * 执行流程：委托带可见商户范围的重载方法并将可见商户列表置为 null -> 返回详情视图。
     *
     * @param id 日志记录主键
     * @param includeStack 是否包含系统异常堆栈与内部异常消息
     * @return 错误日志详情视图
     */
    @Override
    public ErrorLogVO queryDetail(Long id, boolean includeStack) {
        ErrorLogEntity entity = super.baseMapper.selectById(id);
        if (entity == null) {
            BusinessException exception = new BusinessException(UserErrorCode.DATA_NOT_EXIST);
            log.error("#错误审计日志 - #查询详情目标不存在, #id: {}", id, exception);
            throw exception;
        }
        // 仅单条详情提供受限的只读标识。
        var result = toView(entity, includeStack);
        // 操作权限与管理员身份必须同时满足。
        var actor = RequestUtil.getRequestUser();
        if (actor != null && Boolean.TRUE.equals(actor.getAdministratorFlag())) {
            result.setDetailUserId(result.getUserId());
        }
        return result;
    }

    /**
     * 按筛选条件与可见商户范围查询导出数据，并强制执行 10000 条上限校验。
     *
     * 执行流程：补齐默认起止日期 -> 校验日期跨度不超过三个月 -> 查询最多 10001 条候选数据 ->
     * 若超过 10000 条则记录错误并抛出参数异常 -> 映射为剥离堆栈信息的视图列表并返回。
     *
     * @param queryDTO 导出查询条件（含服务端注入的可见商户集合）
     * @return 导出错误日志视图列表
     */
    @Override
    public List<ErrorLogVO> queryExport(ErrorLogQueryDTO queryDTO) {
        // 补齐未传入的默认最近七天查询起止日期
        fillDefaultDate(queryDTO);
        // 校验起止日期先后顺序与三个月最大跨度限制
        validateDateRange(queryDTO);
        // 查询最多 10001 条候选错误日志用于上限判断
        PageUtil.validateHeaders(queryDTO);
        List<ErrorLogEntity> entities = super.baseMapper.queryExport(queryDTO);
        // 统计当前命中的导出候选记录条数
        int exportCount = entities.size();
        if (exportCount > MAX_EXPORT_SIZE) {
            // 创建导出条数超限业务异常提示调用方缩小筛选范围
            BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "导出数据不能超过10000条，请缩小查询范围");
            // 记录导出超限错误日志及异常堆栈
            log.error("#错误审计日志 - #导出记录数超过上限, #size: {}", exportCount, exception);
            throw exception;
        }
        // 将候选实体列表转换为剥离堆栈的视图列表返回
        return entities.stream()
                .map(entity -> toView(entity, false))
                .toList();
    }

    /**
     * 将错误日志持久化实体转换为查询视图，并根据权限决定是否抹除堆栈与内部异常消息。
     *
     * 执行流程：复制基础属性到视图对象 -> 当未授予堆栈查看权限时将堆栈与内部异常消息置空 -> 返回视图对象。
     *
     * @param entity 错误日志持久化实体
     * @param includeStack 是否保留脱敏堆栈与内部异常消息
     * @return 错误日志视图对象
     */
    private ErrorLogVO toView(ErrorLogEntity entity, boolean includeStack) {
        // 复制实体同名字段到对外视图对象
        ErrorLogVO result = BeanUtil.copy(entity, ErrorLogVO.class);
        if (!includeStack) {
            // 未授予堆栈权限时清空系统异常堆栈
            result.setStackTrace(null);
            // 未授予堆栈权限时清空系统异常内部消息
            result.setExceptionMessage(null);
        }
        return result;
    }

    /**
     * 为空缺的查询起止日期补齐最近七天至次日零点边界默认值。
     *
     * 执行流程：校验查询对象非空，为空则记录错误并抛异常 -> 获取业务时区今日日期 ->
     * 起始日期为空白时设为七天前年月日，结束日期为空白时设为次日年月日。
     *
     * @param form 错误日志筛选条件
     */
    private void fillDefaultDate(ErrorLogQueryDTO form) {
        if (form == null) {
            // 创建空查询参数非法参数异常
            IllegalArgumentException exception = new IllegalArgumentException("查询参数不能为空");
            // 记录空查询参数异常日志及堆栈
            log.error("#错误审计日志 - #查询参数校验失败, #reason: {}", "查询参数不能为空", exception);
            throw exception;
        }
        // 读取上海业务时区当前日期作为默认窗口基准
        LocalDate today = DateUtil.today();
        if (form.getStartDate() == null || form.getStartDate().isBlank()) {
            // 默认回溯最近七天作为起始日期文本
            String defaultStart = DateUtil.format(today.minusDays(DEFAULT_QUERY_DAYS), DateFormatterEnum.YMD);
            // 回写默认起始日期
            form.setStartDate(defaultStart);
        }
        if (form.getEndDate() == null || form.getEndDate().isBlank()) {
            // 默认取次日零点日期文本配合 SQL 右开区间过滤
            String defaultEnd = DateUtil.format(today.plusDays(EXCLUSIVE_END_DAY_OFFSET), DateFormatterEnum.YMD);
            // 回写默认结束日期
            form.setEndDate(defaultEnd);
        }
    }

    /**
     * 校验查询日期窗口的先后顺序与最大三个月跨度约束。
     *
     * 执行流程：按标准年月日格式解析起始与结束日期 -> 若结束日期早于起始日期或超过起始日期加三个月则记录错误并抛异常。
     *
     * @param form 已补齐默认日期的筛选条件
     */
    private void validateDateRange(ErrorLogQueryDTO form) {
        // 解析查询起始日期
        LocalDate start = DateUtil.parseDate(form.getStartDate(), DateFormatterEnum.YMD);
        // 解析查询结束日期
        LocalDate end = DateUtil.parseDate(form.getEndDate(), DateFormatterEnum.YMD);
        // 计算允许的最大查询截止日期边界
        LocalDate maxAllowedEnd = start.plusMonths(MAX_QUERY_MONTHS);
        if (end.isBefore(start) || end.isAfter(maxAllowedEnd)) {
            // 拼接起止日期区间作为单关键参数审计输出
            String dateRange = start + "~" + end;
            // 创建非法查询时间范围参数异常
            IllegalArgumentException exception = new IllegalArgumentException("查询时间范围不能超过三个月且结束时间不得早于开始时间");
            // 记录非法时间跨度错误日志及异常堆栈
            log.error("#错误审计日志 - #查询日期范围非法, #dateRange: {}", dateRange, exception);
            throw exception;
        }
    }
}
