package com.diluxue.diplus.base.module.support.operatelog.impl;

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
import com.diluxue.diplus.base.module.support.operatelog.OperateLogDao;
import com.diluxue.diplus.base.module.support.operatelog.OperateLogService;
import com.diluxue.diplus.base.module.support.operatelog.domain.OperateLogEntity;
import com.diluxue.diplus.base.module.support.operatelog.domain.OperateLogVO;
import com.diluxue.diplus.base.module.support.operatelog.domain.dto.query.OperateLogQueryDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

/**
 * 请求操作审计日志业务服务实现。
 *
 * @author lzl
 * @date 2026-08-19
 */
@Slf4j
@Service
public class OperateLogServiceImpl extends ServiceImpl<OperateLogDao, OperateLogEntity> implements OperateLogService {

    /** 单次导出允许的最大记录行数上限。 */
    private static final int MAX_EXPORT_SIZE = 10_000;

    /** 查询未指定起始日期时默认回溯的天数。 */
    private static final long DEFAULT_QUERY_DAYS = 7L;

    /** 单次查询或导出允许的最大时间窗口月数跨度。 */
    private static final long MAX_QUERY_MONTHS = 3L;

    /**
     * 按筛选条件与可见商户范围分页查询请求操作审计日志。
     *
     * 执行流程：补齐默认最近七天起止日期 -> 校验日期跨度不超过三个月 -> 构造分页查询对象 ->
     * 执行数据库分页查询 -> 将实体列表转换为视图分页结果并返回。
     *
     * @param queryDTO 分页与筛选参数（含服务端注入的可见商户集合）
     * @return 分页操作日志视图结果
     */
    @Override
    public PageResult<OperateLogVO> queryPage(OperateLogQueryDTO queryDTO) {
        // 补齐未传入的默认最近七天查询起止日期
        fillDefaultDate(queryDTO);
        // 校验起止日期先后顺序与三个月最大跨度限制
        validateDateRange(queryDTO);
        // 将分页查询参数转换为 MyBatis-Plus 分页载体
        Page<?> page = PageUtil.convert2PageQuery(queryDTO);
        // 查询当前页操作日志实体列表
        List<OperateLogEntity> logEntityList = super.baseMapper.queryPage(page, queryDTO);
        // 将实体列表转换为视图对象并封装统一分页结构返回
        return PageUtil.convert2PageResult(page, logEntityList, OperateLogVO.class);
    }

    /**
     * 查询单条操作审计日志详情（不限制商户范围）。
     *
     * 执行流程：委托带可见商户范围的重载方法并将可见商户列表置为 null -> 返回详情视图。
     *
     * @param operateLogId 操作日志主键
     * @return 操作日志详情视图
     */
    @Override
    public OperateLogVO detail(Long operateLogId) {
        OperateLogEntity operateLogEntity = super.baseMapper.selectById(operateLogId);
        if (operateLogEntity == null) {
            BusinessException exception = new BusinessException(UserErrorCode.DATA_NOT_EXIST);
            log.error("#操作审计日志 - #查询详情目标不存在, #id: {}", operateLogId, exception);
            throw exception;
        }
        // 仅单条详情提供受限的只读标识。
        var result = BeanUtil.copy(operateLogEntity, OperateLogVO.class);
        // 操作权限与管理员身份必须同时满足。
        var actor = RequestUtil.getRequestUser();
        if (actor != null && Boolean.TRUE.equals(actor.getAdministratorFlag())) {
            result.setDetailUserId(result.getOperateUserId());
        }
        return result;
    }

    /**
     * 按筛选条件与可见商户范围查询导出数据，并强制执行 10000 条上限校验。
     *
     * 执行流程：补齐默认起止日期 -> 校验日期跨度不超过三个月 -> 查询最多 10001 条候选数据 ->
     * 若超过 10000 条则记录错误并抛出参数异常 -> 将实体列表转换为视图对象列表并返回。
     *
     * @param queryDTO 导出查询条件（含服务端注入的可见商户集合）
     * @return 导出操作日志视图列表
     */
    @Override
    public List<OperateLogVO> queryExport(OperateLogQueryDTO queryDTO) {
        // 补齐未传入的默认最近七天查询起止日期
        fillDefaultDate(queryDTO);
        // 校验起止日期先后顺序与三个月最大跨度限制
        validateDateRange(queryDTO);
        // 查询最多 10001 条候选操作日志用于上限判断
        PageUtil.validateHeaders(queryDTO);
        List<OperateLogEntity> entities = super.baseMapper.queryExport(queryDTO);
        // 统计当前命中的导出候选记录条数
        int exportCount = entities.size();
        if (exportCount > MAX_EXPORT_SIZE) {
            // 创建导出条数超限业务异常提示调用方缩小筛选范围
            BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "导出数据不能超过10000条，请缩小查询范围");
            // 记录导出超限错误日志及异常堆栈
            log.error("#操作审计日志 - #导出记录数超过上限, #size: {}", exportCount, exception);
            throw exception;
        }
        // 将候选实体列表映射为视图列表返回
        return entities.stream()
                .map(entity -> BeanUtil.copy(entity, OperateLogVO.class))
                .toList();
    }

    /**
     * 为空缺的查询起止日期补齐最近七天至今日默认值。
     *
     * 执行流程：校验查询对象非空，为空则记录错误并抛异常 -> 获取业务时区今日日期 ->
     * 起始日期为空白时设为七天前年月日，结束日期为空白时设为今日年月日。
     *
     * @param form 操作日志查询条件
     */
    private void fillDefaultDate(OperateLogQueryDTO form) {
        if (form == null) {
            // 创建空查询参数非法参数异常
            IllegalArgumentException exception = new IllegalArgumentException("查询参数不能为空");
            // 记录空查询参数异常日志及堆栈
            log.error("#操作审计日志 - #查询参数校验失败, #reason: {}", "查询参数不能为空", exception);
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
            // 默认以今日作为结束日期文本
            String defaultEnd = DateUtil.format(today, DateFormatterEnum.YMD);
            // 回写默认结束日期
            form.setEndDate(defaultEnd);
        }
    }

    /**
     * 校验查询日期窗口的先后顺序与最大三个月跨度约束。
     *
     * 执行流程：按标准年月日格式解析起始与结束日期 -> 若结束日期早于起始日期或超过起始日期加三个月则记录错误并抛异常。
     *
     * @param form 已补齐默认日期的查询条件
     */
    private void validateDateRange(OperateLogQueryDTO form) {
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
            log.error("#操作审计日志 - #查询日期范围非法, #dateRange: {}", dateRange, exception);
            throw exception;
        }
    }
}
