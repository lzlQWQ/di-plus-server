package com.diluxue.diplus.base.module.support.audit.web;

import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.module.support.audit.context.AuditClientTypeEnum;
import com.diluxue.diplus.base.module.support.audit.context.AuditContext;
import com.diluxue.diplus.base.module.support.audit.context.AuditSourceAppEnum;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 单次 HTTP 请求生命周期内的审计状态。
 *
 * <p>该对象仅由 Filter、认证拦截器和 ResponseBodyAdvice 在请求线程中补充；请求结束时冻结为
 * {@link AuditContext}，异步线程不得持有本对象。</p>
 *
 * @author Codex
 * @since 2026/08/30
 */
@Getter
public class AuditRequestState {

    /** Servlet 请求属性键。 */
    public static final String ATTRIBUTE = AuditRequestState.class.getName();

    /** 当前请求的关联标识。 */
    private final String requestId;

    /** 请求进入服务端时的业务时间快照。 */
    private final LocalDateTime occurTime;

    /** 用于计算请求耗时的单调时钟起始纳秒值。 */
    private final long startNanos;

    /** 经可信代理规则解析后的真实客户端 IP 地址。 */
    private final String clientIp;

    /** 经校验的代理转发地址链文本。 */
    private final String ipChain;

    /** 当前请求是否来自受信反向代理。 */
    private final boolean trustedProxy;

    /** 客户端上报的原始 User-Agent 请求头。 */
    private final String userAgent;

    /** 识别出的客户端终端类型。 */
    private final AuditClientTypeEnum clientType;

    /** 当前请求归属的来源应用端。 */
    private final AuditSourceAppEnum sourceApp;

    /** 处理当前请求的服务实例标识。 */
    private final String serverInstance;

    /** 单次请求内错误审计事件去重标记，防止同一失败重复记入错误日志。 */
    private final AtomicBoolean errorRecorded = new AtomicBoolean();

    /** 认证拦截器解析后的当前请求用户身份快照。 */
    private volatile RequestUser requestUser;

    /** 响应增强器捕获的响应体摘要快照。 */
    private volatile AuditResponseSummary responseSummary;

    /** 请求完成时的最终 HTTP 状态码。 */
    private volatile Integer httpStatus;

    /** 请求失败时记录的错误分类编码。 */
    private volatile Integer errorType;

    /** 请求失败时记录的错误级别编码。 */
    private volatile Integer errorLevel;

    /** 统一响应体中的业务状态码文本。 */
    private volatile String responseCode;

    /** 统一响应体中的提示消息文本。 */
    private volatile String responseMessage;

    /** Spring MVC 匹配到的标准化路由模板。 */
    private volatile String routePath;

    /** 处理当前请求的控制器方法签名。 */
    private volatile String handler;

    /** 控制器声明或推导出的业务模块名称。 */
    private volatile String module;

    /** 控制器声明或推导出的业务操作名称。 */
    private volatile String operation;

    /** 服务层校验通过后的账号安全操作目标与提交结果快照。 */
    private volatile AccountOperationAudit accountOperation;

    /** 单次请求内记录的锁后实际授权变更明细列表，保持记录顺序。 */
    private final List<GrantChange> grantChanges = new ArrayList<>();

    /** 授权变更事务是否已提交生效；一旦标记为已提交，后续清理失败不得将其覆盖为未提交。 */
    private volatile boolean grantChangesCommitted;

    /** 授权变更处理结果是否已明确落定（提交或回滚）。 */
    private volatile boolean grantChangesFinalized;

    /** 授权提交后或单独重试清理时会话下线、缓存清理未完成的去重账号主键集合。 */
    private final Set<Long> cleanupFailedUserIds = new LinkedHashSet<>();

    /**
     * 创建单次 HTTP 请求的审计运行态容器。
     *
     * 执行流程：记录请求关联标识、发生时间与起始纳秒时钟 -> 保存客户端网络与终端元数据 ->
     * 对缺失的客户端类型与来源应用回退默认值。
     *
     * @param requestId 请求关联标识
     * @param clientIp 真实客户端 IP
     * @param ipChain 代理转发地址链
     * @param trustedProxy 是否来自受信代理
     * @param userAgent 原始 User-Agent
     * @param clientType 客户端类型
     * @param sourceApp 来源应用
     * @param serverInstance 服务实例标识
     */
    public AuditRequestState(String requestId, String clientIp, String ipChain, boolean trustedProxy, String userAgent,
                             AuditClientTypeEnum clientType, AuditSourceAppEnum sourceApp, String serverInstance) {
        this.requestId = requestId;
        // 通过统一时区日期工具采集请求发生时间
        this.occurTime = DateUtil.now();
        // 采集单调时钟纳秒起点用于请求结束时计算耗时
        this.startNanos = System.nanoTime();
        this.clientIp = clientIp;
        this.ipChain = ipChain;
        this.trustedProxy = trustedProxy;
        this.userAgent = userAgent;
        this.clientType = clientType == null ? AuditClientTypeEnum.UNKNOWN : clientType;
        this.sourceApp = sourceApp == null ? AuditSourceAppEnum.ADMIN : sourceApp;
        this.serverInstance = serverInstance;
    }

    /**
     * 更新账号安全操作目标快照，保持操作者身份与被操作目标彼此独立。
     *
     * 执行流程：接收服务层已校验的目标元数据 -> 写入请求审计状态供响应阶段组装审计事件。
     *
     * @param operation 已校验的账号操作目标元数据
     */
    public void setAccountOperation(AccountOperationAudit operation) {
        this.accountOperation = operation;
    }

    /**
     * 记录一条锁后核实出的实际授权差异，无差异时不虚构变更明细。
     *
     * 执行流程：步骤一 -> 比较变更前后值，完全相等时直接忽略 ->
     * 步骤二 -> 在同步块内追加不可变的授权差异记录，仅保存来源、目标、变更项与前后值。
     *
     * @param source   授权来源标识（如角色菜单、角色范围、角色字段、个人授权或角色成员）
     * @param targetId 授权对象主键标识（角色 ID、员工 ID 或菜单 ID）
     * @param item     具体变更项目标识（如菜单项、业务范围、字段标识或成员关系）
     * @param before   锁后读取的变更前授权值
     * @param after    本次拟写入的变更后授权值
     */
    public synchronized void recordGrantChange(String source, Long targetId, String item, Object before, Object after) {
        // 变更前后值完全一致时不虚构授权差异，避免无变化提交污染审计明细
        if (Objects.equals(before, after)) {
            return;
        }
        // 记录锁后实际授权差异，不采集原始请求体、员工资料或敏感凭据
        this.grantChanges.add(new GrantChange(source, targetId, item, before, after));
    }

    /**
     * 在事务提交、回滚或清理结果明确后更新授权变更处理结果；清理失败不得覆盖已提交标记。
     *
     * 执行流程：步骤一 -> 标记授权变更结果已落定 ->
     * 步骤二 -> 若本次报告已提交则固定 committed=true；若之前已提交则拒绝被后续失败回退为 false ->
     * 步骤三 -> 收集去重后的有效清理失败账号标识。
     *
     * @param committed     事务是否已提交生效
     * @param failedUserIds 提交后注销或缓存清理未完成的账号主键集合，可为空
     */
    public synchronized void finishGrantChanges(boolean committed, Collection<Long> failedUserIds) {
        // 标记事务或清理处理结果已明确落定
        this.grantChangesFinalized = true;
        // 一旦数据库写入已提交，后续会话清理失败或再次调用绝不覆盖已提交标记
        if (committed) {
            this.grantChangesCommitted = true;
        }
        // 合并并去重本次清理失败的有效账号标识
        if (failedUserIds != null) {
            for (Long userId : failedUserIds) {
                if (userId != null && userId > 0L) {
                    this.cleanupFailedUserIds.add(userId);
                }
            }
        }
    }

    /**
     * 生成当前请求授权变更与清理结果的不可变审计快照，供过滤器发布操作和错误日志使用。
     *
     * 执行流程：步骤一 -> 若既无实际授权差异也无清理失败账号则返回 null ->
     * 步骤二 -> 根据已提交状态与清理失败账号集合计算最终结果枚举（未明确落定的变更按已回滚处理） ->
     * 步骤三 -> 构造并返回包含差异列表、提交标记、结果状态与去重失败账号的不可变快照。
     *
     * @return 不可变授权变更审计快照；无任何授权变更与清理失败记录时返回 {@code null}
     */
    public synchronized GrantChangeAudit snapshotGrantChanges() {
        if (this.grantChanges.isEmpty() && this.cleanupFailedUserIds.isEmpty()) {
            return null;
        }
        // 仅当明确标记提交时才视为已生效；未落定（如异常中止或冲突回滚）一律视为未提交
        boolean committed = this.grantChangesFinalized && this.grantChangesCommitted;
        // 区分已提交成功、已提交但清理未完成与已回滚三种最终处理结果
        GrantChangeResult result;
        if (!committed) {
            result = GrantChangeResult.ROLLED_BACK;
        } else if (!this.cleanupFailedUserIds.isEmpty()) {
            result = GrantChangeResult.COMMITTED_CLEANUP_INCOMPLETE;
        } else {
            result = GrantChangeResult.COMMITTED;
        }
        return new GrantChangeAudit(List.copyOf(this.grantChanges), committed, result, List.copyOf(this.cleanupFailedUserIds));
    }

    /**
     * 单条锁后授权差异记录，仅保存来源、对象、变更项与前后值，不采集请求体、员工资料或凭据。
     *
     * @param source   授权来源标识
     * @param targetId 授权对象主键标识
     * @param item     授权变更项标识
     * @param before   变更前授权值
     * @param after    变更后授权值
     * @author lzl
     * @since 2026/12/21
     */
    public record GrantChange(String source, @SerializeAsString Long targetId, String item, Object before, Object after) {
    }

    /**
     * 授权变更最终处理结果枚举，清晰区分已提交、已提交但清理失败与已回滚。
     *
     * @author lzl
     * @since 2026/12/21
     */
    public enum GrantChangeResult {
        /** 数据库写入已提交且受影响账号全部下线清理完成。 */
        COMMITTED,
        /** 数据库写入已提交生效，但部分账号下线或缓存清理失败。 */
        COMMITTED_CLEANUP_INCOMPLETE,
        /** 冲突、校验失败或异常导致事务回滚，变更未生效。 */
        ROLLED_BACK
    }

    /**
     * 请求级授权变更与会话清理结果的不可变审计快照。
     *
     * @param changes       锁后实际发生的授权差异明细列表
     * @param committed     数据库变更是否已提交生效
     * @param result        最终处理结果枚举
     * @param failedUserIds 下线或缓存清理失败的去重账号标识列表
     * @author lzl
     * @since 2026/12/21
     */
    public record GrantChangeAudit(
            List<GrantChange> changes,
            boolean committed,
            GrantChangeResult result,
            @SerializeElementsAsString List<Long> failedUserIds
    ) {
        /**
         * 冻结差异列表与失败账号列表为不可变副本。
         *
         * 执行流程：步骤一 -> 复制变更列表与失败账号列表防止外部修改。
         */
        public GrantChangeAudit {
            changes = List.copyOf(changes);
            failedUserIds = List.copyOf(failedUserIds);
        }
    }

    /**
     * 写入已认证请求用户快照。
     *
     * 执行流程：接收认证通过后的请求用户身份 -> 保存至当前请求审计状态。
     *
     * @param user 当前已认证请求用户
     */
    public void setRequestUser(RequestUser user) {
        this.requestUser = user;
    }

    /**
     * 写入控制器路由模板和业务语义描述。
     *
     * 执行流程：接收路由模板、处理器签名及模块操作文案 -> 更新当前请求审计状态。
     *
     * @param routePath 标准化路由模板
     * @param handler 控制器处理器标识
     * @param module 业务模块名称
     * @param operation 业务操作名称
     */
    public void setHandler(String routePath, String handler, String module, String operation) {
        this.routePath = routePath;
        this.handler = handler;
        this.module = module;
        this.operation = operation;
    }

    /**
     * 写入统一响应摘要副本。
     *
     * 执行流程：保存响应摘要引用 -> 若摘要非空则提取业务响应码与响应消息同步到状态字段；摘要为空则保留原值。
     *
     * @param summary 响应摘要快照
     */
    public void setResponseSummary(AuditResponseSummary summary) {
        this.responseSummary = summary;
        if (summary != null) {
            // 读取响应摘要中的数值状态码以决定是否格式化为文本
            Integer summaryCode = summary.code();
            // 将非空业务响应码转换为字符串形式保存
            this.responseCode = summaryCode == null ? null : String.valueOf(summaryCode);
            // 提取响应摘要中的业务提示消息保存
            this.responseMessage = summary.message();
        }
    }

    /**
     * 写入最终 HTTP 响应状态码。
     *
     * 执行流程：接收 Servlet 响应状态码 -> 保存至当前请求审计状态。
     *
     * @param status HTTP 状态码
     */
    public void setHttpStatus(Integer status) {
        this.httpStatus = status;
    }

    /**
     * 标记当前请求已触发错误审计候选，用于同一请求内的错误日志去重。
     *
     * 执行流程：原子比较并设置错误标记 -> 首次标记成功时保存错误分类与级别并返回 true；重复标记时忽略覆盖并返回 false。
     *
     * @param type 错误分类编码
     * @param level 错误级别编码
     * @return 首次标记返回 {@code true}，同一请求内重复标记返回 {@code false}
     */
    public boolean markError(Integer type, Integer level) {
        // 原子抢占错误记录权，确保同一请求最多生成一条错误日志
        boolean first = errorRecorded.compareAndSet(false, true);
        if (first) {
            this.errorType = type;
            this.errorLevel = level;
        }
        return first;
    }

    /**
     * 将当前请求状态冻结为跨线程安全的不可变审计上下文。
     *
     * 执行流程：读取当前请求用户身份快照 -> 提取用户标识、类型、名称及所属商户快照（平台工作人员或未认证请求商户字段为空） ->
     * 合并网络、终端与实例信息构建不可变 {@link AuditContext}。
     *
     * @return 不可变审计上下文快照
     */
    public AuditContext freezeContext() {
        // 读取 volatile 用户引用到本地变量，保证同一次冻结过程中身份视图一致
        RequestUser user = requestUser;
        // 构建跨线程只读的不可变审计上下文快照
        return AuditContext.builder()
                .requestId(requestId)
                .userId(user == null ? null : user.getUserId())
                .userType(user == null || user.getUserType() == null ? null : user.getUserType().getValue())
                .userName(user == null ? null : user.getUserName())
                .sourceApp(sourceApp)
                .occurTime(occurTime)
                .clientIp(clientIp)
                .ipChain(ipChain)
                .clientType(clientType)
                .userAgent(userAgent)
                .serverInstance(serverInstance)
                .build();
    }

    /**
     * 计算当前请求自进入到当前时刻的处理耗时毫秒数。
     *
     * 执行流程：读取当前单调时钟纳秒值并与起始值做差换算毫秒 -> 与零取较大值防止负值 -> 返回耗时毫秒数。
     *
     * @return 非负请求耗时毫秒数
     */
    public long durationMillis() {
        // 读取当前纳秒时钟计算经过毫秒数，并兜底不小于零
        return Math.max(0L, (System.nanoTime() - startNanos) / 1_000_000L);
    }
}
