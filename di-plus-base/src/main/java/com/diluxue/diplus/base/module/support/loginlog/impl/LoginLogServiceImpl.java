package com.diluxue.diplus.base.module.support.loginlog.impl;

import com.diluxue.diplus.base.common.util.RequestUtil;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.DateFormatterEnum;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.audit.context.AuditClientTypeEnum;
import com.diluxue.diplus.base.module.support.audit.context.AuditContext;
import com.diluxue.diplus.base.module.support.audit.context.AuditContextHolder;
import com.diluxue.diplus.base.module.support.audit.context.AuditSourceAppEnum;
import com.diluxue.diplus.base.module.support.audit.event.ErrorAuditEventCommand;
import com.diluxue.diplus.base.module.support.audit.event.LoginAuditEventCommand;
import com.diluxue.diplus.base.module.support.audit.web.AuditErrorMarker;
import com.diluxue.diplus.base.module.support.loginlog.LoginLogDao;
import com.diluxue.diplus.base.module.support.loginlog.LoginLogResultEnum;
import com.diluxue.diplus.base.module.support.loginlog.LoginLogService;
import com.diluxue.diplus.base.module.support.loginlog.domain.LoginLogEntity;
import com.diluxue.diplus.base.module.support.loginlog.domain.LoginLogVO;
import com.diluxue.diplus.base.module.support.loginlog.domain.dto.query.LoginLogQueryDTO;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * 登录审计日志业务服务实现。
 *
 * @author lzl
 * @date 2026-08-19
 */
@Service
@Slf4j
public class LoginLogServiceImpl extends ServiceImpl<LoginLogDao, LoginLogEntity> implements LoginLogService {

    /** 单次导出允许的最大记录行数上限。 */
    private static final int MAX_EXPORT_SIZE = 10_000;

    /** 登录账号脱敏截断的最大字符长度。 */
    private static final int MAX_LOGIN_NAME_LENGTH = 100;

    /** 登录失败错误码的最大字符长度。 */
    private static final int MAX_FAILURE_CODE_LENGTH = 200;

    /** 登录备注说明的最大字符长度。 */
    private static final int MAX_REMARK_LENGTH = 500;

    /** 登录失败关联错误事件的 HTTP 状态码。 */
    private static final int AUTH_FAILURE_HTTP_STATUS = 401;

    /** 查询未指定起始日期时默认回溯的天数。 */
    private static final long DEFAULT_QUERY_DAYS = 7L;

    /** 单次查询或导出允许的最大时间窗口月数跨度。 */
    private static final long MAX_QUERY_MONTHS = 3L;

    @Resource
    private AuditEventPublisher auditEventPublisher;

    /**
     * 按筛选条件与可见商户范围分页查询登录审计日志。
     *
     * 执行流程：补齐默认最近七天起止日期 -> 校验日期跨度不超过三个月 -> 构造分页查询对象 ->
     * 执行数据库分页查询 -> 封装并返回统一分页结果。
     *
     * @param queryDTO 分页与筛选参数（含服务端注入的可见商户集合）
     * @return 分页登录日志视图结果
     */
    @Override
    public PageResult<LoginLogVO> queryPage(LoginLogQueryDTO queryDTO) {
        // 补齐未传入的默认最近七天查询起止日期
        fillDefaultDate(queryDTO);
        // 校验起止日期先后顺序与三个月最大跨度限制
        validateDateRange(queryDTO);
        // 将分页查询参数转换为 MyBatis-Plus 分页载体
        Page<?> page = PageUtil.convert2PageQuery(queryDTO);
        // 查询当前页登录日志视图列表
        List<LoginLogVO> logList = super.baseMapper.queryPage(page, queryDTO);
        // 封装统一分页响应结构并返回
        return PageUtil.convert2PageResult(page, logList);
    }

    /**
     * 查询单条登录审计日志详情（不限制商户范围）。
     *
     * 执行流程：委托带可见商户范围的重载方法并将可见商户列表置为 null -> 返回详情视图。
     *
     * @param id 日志记录主键
     * @return 登录日志详情视图
     */
    @Override
    public LoginLogVO queryDetail(Long id) {
        LoginLogEntity entity = super.baseMapper.selectById(id);
        if (entity == null) {
            BusinessException exception = new BusinessException(UserErrorCode.DATA_NOT_EXIST);
            log.error("#登录审计日志 - #查询详情目标不存在, #id: {}", id, exception);
            throw exception;
        }
        // 仅单条详情提供受限的只读标识。
        var result = BeanUtil.copy(entity, LoginLogVO.class);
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
     * 若超过 10000 条则记录错误并抛出参数异常 -> 返回导出视图列表。
     *
     * @param queryDTO 导出查询条件（含服务端注入的可见商户集合）
     * @return 导出登录日志视图列表
     */
    @Override
    public List<LoginLogVO> queryExport(LoginLogQueryDTO queryDTO) {
        // 补齐未传入的默认最近七天查询起止日期
        fillDefaultDate(queryDTO);
        // 校验起止日期先后顺序与三个月最大跨度限制
        validateDateRange(queryDTO);
        // 查询最多 10001 条候选登录日志用于上限判断
        PageUtil.validateHeaders(queryDTO);
        List<LoginLogVO> list = super.baseMapper.queryExport(queryDTO);
        // 统计当前命中的导出候选记录条数
        int exportCount = list.size();
        if (exportCount > MAX_EXPORT_SIZE) {
            // 创建导出条数超限业务异常提示调用方缩小筛选范围
            BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "导出数据不能超过10000条，请缩小查询范围");
            // 记录导出超限错误日志及异常堆栈
            log.error("#登录审计日志 - #导出记录数超过上限, #size: {}", exportCount, exception);
            throw exception;
        }
        return list;
    }

    /**
     * 异步发布登录或登出审计事件，并在认证失败时联动发布错误审计事件。
     *
     * 执行流程：空实体直接忽略 -> 融合登录实体快照与请求上下文构建不可变 {@link AuditContext} ->
     * 清洗登录名、错误码与备注并发布登录审计命令 -> 若登录结果为失败则同请求标识派生认证类错误审计命令 ->
     * 捕获任何内部异常记录错误日志，确保审计失败不影响主登录链路。
     *
     * @param loginLogEntity 携带登录身份、所属商户快照与结果的日志实体
     */
    @Override
    public void log(LoginLogEntity loginLogEntity) {
        try {
            if (loginLogEntity == null) {
                return;
            }
            // 融合传入的登录身份商户快照与当前请求上下文生成不可变审计上下文
            AuditContext context = createContext(loginLogEntity);
            // 清洗控制字符并截断登录名防止日志注入
            String sanitizedLoginName = safeLoginName(loginLogEntity.getLoginName());
            // 清洗并截断失败错误码文本
            String sanitizedFailureCode = safeText(loginLogEntity.getFailureCode(), MAX_FAILURE_CODE_LENGTH);
            // 清洗并截断登录备注文本
            String sanitizedRemark = safeText(loginLogEntity.getRemark(), MAX_REMARK_LENGTH);
            // 构建登录审计事件命令
            LoginAuditEventCommand loginCommand = new LoginAuditEventCommand(
                    context,
                    sanitizedLoginName,
                    loginLogEntity.getLoginResult(),
                    loginLogEntity.getAuthType(),
                    sanitizedFailureCode,
                    sanitizedRemark
            );
            // 发布登录审计事件到异步队列
            auditEventPublisher.publish(loginCommand);
            // 提取登录失败枚举编码用于判断是否需派生错误日志
            Integer failCode = LoginLogResultEnum.LOGIN_FAIL.getValue();
            if (failCode.equals(loginLogEntity.getLoginResult())) {
                // 登录失败时复用同一请求关联上下文构建认证失败错误审计命令
                ErrorAuditEventCommand errorCommand = new ErrorAuditEventCommand(
                        context,
                        "登录认证",
                        "用户登录",
                        null,
                        null,
                        null,
                        null,
                        null,
                        sanitizedFailureCode,
                        sanitizedRemark,
                        AUTH_FAILURE_HTTP_STATUS,
                        AuditErrorMarker.AUTHENTICATION,
                        AuditErrorMarker.WARN,
                        null,
                        null,
                        null,
                        null,
                        0L
                );
                // 发布关联的认证错误审计事件
                auditEventPublisher.publish(errorCommand);
            }
        } catch (Throwable exception) {
            // 提取当前登录用户标识用于错误日志关联
            Long targetUserId = loginLogEntity == null ? null : loginLogEntity.getUserId();
            // 兜底记录审计发布异常，绝不阻断业务登录或登出响应
            log.error("#登录审计日志 - #发布登录审计事件异常, #userId: {}", targetUserId, exception);
        }
    }

    /**
     * 结合登录日志实体显式传入快照与当前线程上下文构建不可变审计上下文。
     *
     * 执行流程：读取当前线程审计上下文 -> 优先采用登录日志实体显式携带的请求标识、用户身份、所属商户快照与来源应用 ->
     * 实体未指定时回退线程上下文，再兜底默认来源应用 -> 补齐发生时间与网络终端信息并构建不可变 {@link AuditContext}。
     *
     * @param entity 登录日志实体快照
     * @return 不可变审计上下文快照
     */
    private AuditContext createContext(LoginLogEntity entity) {
        // 读取当前线程可能已绑定的请求级审计上下文
        AuditContext current = AuditContextHolder.get();
        // 优先取实体指定的请求标识，否则复用线程上下文或新生成随机标识
        String requestId = entity.getRequestId() != null
                ? entity.getRequestId()
                : current == null || current.getRequestId() == null ? UUID.randomUUID().toString() : current.getRequestId();
        // 优先解析登录日志实体显式指定的来源应用，避免后台强踢工作人员端会话时误记为管理端来源
        AuditSourceAppEnum entitySourceApp = AuditSourceAppEnum.fromValue(entity.getSourceApp());
        // 确定最终生效的来源应用，按实体指定优先、线程上下文次之、管理端兜底顺序解析
        AuditSourceAppEnum resolvedSourceApp = entitySourceApp != null
                ? entitySourceApp
                : current == null || current.getSourceApp() == null ? AuditSourceAppEnum.ADMIN : current.getSourceApp();
        // 构建优先保留登录瞬间身份与所属商户快照的不可变审计上下文
        return AuditContext.builder()
                .requestId(requestId)
                .traceId(entity.getTraceId() != null ? entity.getTraceId() : current == null ? null : current.getTraceId())
                .userId(entity.getUserId() != null ? entity.getUserId() : current == null ? null : current.getUserId())
                .userType(entity.getUserType() != null ? entity.getUserType() : current == null ? null : current.getUserType())
                .userName(entity.getUserName() != null ? entity.getUserName() : current == null ? null : current.getUserName())
                .sourceApp(resolvedSourceApp)
                .occurTime(entity.getOccurTime() != null ? entity.getOccurTime() : DateUtil.now())
                .clientIp(entity.getLoginIp() != null ? entity.getLoginIp() : current == null ? null : current.getClientIp())
                .clientIpRegion(entity.getLoginIpRegion() != null ? entity.getLoginIpRegion() : current == null ? null : current.getClientIpRegion())
                .ipChain(entity.getIpChain() != null ? entity.getIpChain() : current == null ? null : current.getIpChain())
                .clientType(current == null || current.getClientType() == null ? AuditClientTypeEnum.UNKNOWN : current.getClientType())
                .userAgent(entity.getUserAgent() != null ? entity.getUserAgent() : current == null ? null : current.getUserAgent())
                .serverInstance(current == null ? null : current.getServerInstance())
                .build();
    }

    /**
     * 剔除登录账号中的控制字符并按上限长度安全截断。
     *
     * 执行流程：空值原样返回 -> 移除所有控制字符并去除首尾空白 -> 超过最大长度时截断返回。
     *
     * @param value 原始登录账号输入
     * @return 安全清洗后的登录账号文本
     */
    private String safeLoginName(String value) {
        if (value == null) {
            return null;
        }
        // 剔除控制字符并裁剪空白防止伪造换行污染审计展示
        String sanitized = value.replaceAll("[\\p{Cntrl}]", "").trim();
        return sanitized.length() <= MAX_LOGIN_NAME_LENGTH ? sanitized : sanitized.substring(0, MAX_LOGIN_NAME_LENGTH);
    }

    /**
     * 剔除通用文本中的控制字符并按指定最大长度截断。
     *
     * 执行流程：空值原样返回 -> 移除控制字符并裁剪首尾空白 -> 按指定上限截断后返回。
     *
     * @param value 原始文本
     * @param maxLength 允许保留的最大字符数
     * @return 安全清洗后的文本
     */
    private String safeText(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        // 移除控制字符并裁剪首尾空白
        String sanitized = value.replaceAll("[\\p{Cntrl}]", "").trim();
        return sanitized.length() <= maxLength ? sanitized : sanitized.substring(0, maxLength);
    }

    /**
     * 查询指定用户在指定结果状态下的最近一条登录记录。
     *
     * 执行流程：提取用户类型编码与登录结果编码 -> 调用数据访问层按主键倒序查询最新一条记录并返回。
     *
     * @param userId 用户主键标识
     * @param userTypeEnum 用户类型枚举
     * @param loginLogResultEnum 登录结果枚举
     * @return 最近一条匹配的登录日志视图；不存在时返回 {@code null}
     */
    @Override
    public LoginLogVO queryLastByUserId(Long userId, UserTypeEnum userTypeEnum, LoginLogResultEnum loginLogResultEnum) {
        // 读取用户类型持久化编码
        Integer userTypeValue = userTypeEnum.getValue();
        // 读取登录结果持久化编码
        Integer loginResultValue = loginLogResultEnum.getValue();
        // 查询该用户最近一条匹配状态的登录记录
        return super.baseMapper.queryLastByUserId(userId, userTypeValue, loginResultValue);
    }

    /**
     * 为空缺的查询起止日期补齐最近七天至今日默认值。
     *
     * 执行流程：校验查询对象非空，为空则记录错误并抛异常 -> 获取业务时区今日日期 ->
     * 起始日期为空白时设为七天前年月日，结束日期为空白时设为今日年月日。
     *
     * @param form 登录日志查询条件
     */
    private void fillDefaultDate(LoginLogQueryDTO form) {
        if (form == null) {
            // 创建空查询参数非法参数异常
            IllegalArgumentException exception = new IllegalArgumentException("查询参数不能为空");
            // 记录空查询参数异常日志及堆栈
            log.error("#登录审计日志 - #查询参数校验失败, #reason: {}", "查询参数不能为空", exception);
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
    private void validateDateRange(LoginLogQueryDTO form) {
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
            log.error("#登录审计日志 - #查询日期范围非法, #dateRange: {}", dateRange, exception);
            throw exception;
        }
    }
}
