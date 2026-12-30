package com.diluxue.diplus.boot.module.business.srm.review.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.message.constant.BusinessMessageBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.message.constant.BusinessMessageChannelEnum;
import com.diluxue.diplus.base.module.support.message.domain.dto.BusinessMessageSendDTO;
import com.diluxue.diplus.base.module.support.message.service.BusinessMessageService;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.srm.relation.constant.CooperationState;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.bo.RelationEvent;
import com.diluxue.diplus.boot.module.business.srm.relation.service.RelationService;
import com.diluxue.diplus.boot.module.business.srm.score.constant.SrmScoreCenter;
import com.diluxue.diplus.boot.module.business.srm.review.constant.ReviewEnums.Kind;
import com.diluxue.diplus.boot.module.business.srm.review.constant.ReviewEnums.Mode;
import com.diluxue.diplus.boot.module.business.srm.review.constant.ReviewEnums.Status;
import com.diluxue.diplus.boot.module.business.srm.review.dao.SrmReviewDao;
import com.diluxue.diplus.boot.module.business.srm.review.dao.SrmReviewResultDao;
import com.diluxue.diplus.boot.module.business.srm.review.domain.dto.SrmReviewRetryDTO;
import com.diluxue.diplus.boot.module.business.srm.review.domain.dto.SrmReviewUpdateDTO;
import com.diluxue.diplus.boot.module.business.srm.review.domain.dto.query.SrmReviewQueryDTO;
import com.diluxue.diplus.boot.module.business.srm.review.domain.entity.SrmReviewEntity;
import com.diluxue.diplus.boot.module.business.srm.review.domain.entity.SrmReviewResultEntity;
import com.diluxue.diplus.boot.module.business.srm.review.domain.vo.SrmReviewVO;
import com.diluxue.diplus.boot.module.business.srm.rules.constant.SrmSwitchEnum;
import com.diluxue.diplus.boot.module.business.srm.rules.service.SrmRuleService;
import com.diluxue.diplus.boot.module.business.srm.score.domain.bo.ScoreApproved;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import jakarta.validation.Validator;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 每个正式合作起次独立办理。评分事件与评估完成同事务，站内信另行认领。
 * @author Codex
 * @since 2026/12/29
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class SrmReviewService implements DataChangeLogSnapshotProvider, PageRecords.ReferenceSource {

    /** 评估任务字段与公司页面设计资源。 */
    private static final String RESOURCE = "srmReview";
    /** 满天数模式以转正式当日为基准，每满 180 天进入下一期。 */
    private static final int INTERVAL_DAYS = 180;
    private final SrmReviewDao tasks;
    private final SrmReviewResultDao results;
    private final SrmRuleService rules;
    private final FieldAccess fields;
    private final PageDesignService design;
    private final UserService users;
    private final BusinessMessageService messages;
    private final PlatformTransactionManager manager;
    private final Validator validator;
    private final ObjectProvider<SrmReviewService> proxy;
    @Autowired
    private ObjectProvider<RelationService> relations;

    /** 检查当前用户 -> 判断实际权限列表，未绑定身份一律拒绝。 */
    private boolean granted(String key) {
        // 使用经过鉴权的实际执行人及合并权限。
        var user = RequestUtil.getRequestUser();
        var permission = RequestUtil.getUserPermission();
        return user != null && (Boolean.TRUE.equals(user.getAdministratorFlag()) || permission != null
                && permission.getPermissionList() != null && permission.getPermissionList().contains(key));
    }

    /** 统一校验业务约束 -> 失败时只记录固定错误，绝不记录保持说明。 */
    private static void check(boolean valid, String message) {
        if (!valid) {
            // 固定错误可指导用户纠正冲突。
            log.error("供应商评估 - 业务校验失败, 原因: {}", message);
            throw new BusinessException(message);
        }
    }

    /** 获取当前实际授权中心 -> 使用空列表表示没有中心办理权。 */
    private List<String> centers() {
        // 统一按授权中心核实，开发管理员本人演练由规则服务识别。
        return Arrays.stream(SrmScoreCenter.values()).map(SrmScoreCenter::name)
                .filter(center -> rules.canScore(center, RequestUtil.getRequestUserId())).toList();
    }

    /**
     * 步骤一 -> 固定本地供应商评估任务来源 -> 步骤二 -> 交给动态字段入口登记。
     * @return 当前服务独占的来源集合
     */
    @Override
    public Set<PageModule> referenceModules() {
        // 仅登记保存扩展值时使用的资源。
        return Set.of(PageModule.srmReview);
    }

    /**
     * 步骤一 -> 验证来源、身份与查询权限 -> 步骤二 -> 空键直接结束，有键按原待办范围批查
     * -> 步骤三 -> 只返回主任务键，扩展字段由统一入口裁剪。
     *
     * @param module 已注册的评估待办来源
     * @param ids 已校验的本地评估任务主键
     * @return 本人、授权中心或异常办理范围内可见的任务键子集
     * @throws BusinessException 来源错误、身份缺失或无待办查看权时拒绝
     */
    @Override
    @Transactional(readOnly = true)
    public List<Long> referenceIds(PageModule module, List<Long> ids) {
        // 仅查询任务本身，不关联输出供应商、分类名称或保持凭据。
        check(module == PageModule.srmReview && RequestUtil.getRequestUserId() != null
                && granted("srm:review:query"), "无权引用供应商评估任务");
        // 空列表只核对入口权限，不加载中心配置或任务表。
        log.info("供应商评估 - 核对引用范围, count: {}", ids.size());
        if (ids.isEmpty()) {
            return List.of();
        }
        // 中心资格按本次请求计算，原范围同时保留接收人、维护人和未结异常限制。
        var query = scope(centers()).select(SrmReviewEntity::getId).in(SrmReviewEntity::getId, ids)
                .orderByDesc(SrmReviewEntity::getCreateTime, SrmReviewEntity::getId);
        // 只返回按任务主键命中的行，不以组合或供方键推断评估任务。
        return tasks.selectList(query).stream().map(SrmReviewEntity::getId).toList();
    }

    /** 复核查看操作 -> 取维护、提醒、中心办理及异常任务的并集。 */
    private LambdaQueryWrapper<SrmReviewEntity> scope(List<String> centers) {
        // 查询本人范围需要有效身份，空值不能等同无人认领。
        Long userId = RequestUtil.getRequestUserId();
        check(userId != null && granted("srm:review:query"), "无权查看评估任务");
        // 异常处理人员只额外查看当前没有接收人或提醒失败的待办。
        return Wrappers.lambdaQuery(SrmReviewEntity.class)
                .exists("SELECT 1 FROM partner_archive a WHERE a.id=partner_srm_review.archive_id AND a.deleted=0")
                .and(q -> {
            // 常规任务按员工或授权中心确定。
            q.eq(SrmReviewEntity::getOwnerId, userId).or().eq(SrmReviewEntity::getReceiverId, userId);
            if (!centers.isEmpty()) {
                // 允许阅办本人获授权中心的记录。
                q.or().in(SrmReviewEntity::getCenter, centers);
            }
            if (granted("srm:review:exceptions")) {
                // 待认领与发送失败记录只在未结期间开放。
                q.or(x -> x.eq(SrmReviewEntity::getStatus, Status.PENDING.name())
                        .and(y -> y.isNull(SrmReviewEntity::getReceiverId).or().eq(SrmReviewEntity::getNoticeFailed, true)));
            }
        });
    }

    /** 按档案身份 -> 核对主档名称权限，避免跨身份回显。 */
    private boolean archiveVisible(Integer type) {
        // 档案身份来自数据库。
        var archive = PartnerArchiveEnum.fromValue(type);
        return archive != null && granted(archive.getQueryPermission())
                && fields.canView(archive.getFieldResourceCode(), "name");
    }

    /** 验证目录查询权 -> 所有路径段均可见时才可显示与检索。 */
    private boolean categoryVisible() {
        // 一级或主类撤权也禁止使用完整路径。
        return granted("srm:directory:query") && fields.canView("srmDirectory", "mainName")
                && fields.canView("srmDirectory", "firstName") && fields.canView("srmDirectory", "name");
    }

    /** 确定是否触发来源字段 -> 表头检索与排序都需复核。 */
    private boolean header(SrmReviewQueryDTO input, String field) {
        // 表头名称另有 PageUtil 白名单核验。
        return input.getHeaderSort() != null && field.equals(input.getHeaderSort().getField())
                || input.getHeaderFilters() != null && input.getHeaderFilters().stream().anyMatch(f -> field.equals(f.getField()));
    }

    /** 逐项核验授权 -> 同范围完成筛选、计数和分页 -> 按页加载完成凭据。 */
    @Transactional(readOnly = true)
    public PageResult<SrmReviewVO> queryPage(SrmReviewQueryDTO input) {
        // 禁止旧排序协议越过表头白名单。
        log.info("供应商评估 - 查询待办, pageNum: {}", input.getPageNum());
        check(input.getPageNum() > 0 && input.getPageSize() > 0, "请检查评估分页参数");
        input.setSortItemList(null);
        // 当前部门和授权人取交集，保留在同一请求内复用。
        var allowed = centers();
        var q = scope(allowed);
        // 无权筛选不能借用返回总数探测原值。
        check((input.getRelationId() == null || fields.canView(RESOURCE, "relationId"))
                && (input.getArchiveId() == null || fields.canView(RESOURCE, "archiveId"))
                && (input.getKind() == null || fields.canView(RESOURCE, "kind"))
                && (input.getCenter() == null || fields.canView(RESOURCE, "center"))
                && (input.getStatus() == null || fields.canView(RESOURCE, "status"))
                && (input.getUnclaimed() == null || fields.canView(RESOURCE, "unclaimed") && fields.canView(RESOURCE, "status"))
                && (input.getNoticeFailed() == null || fields.canView(RESOURCE, "noticeFailed"))
                && (input.getOverdue() == null || overdueVisible())
                && (!header(input, "categoryPath") || categoryVisible()), "请检查评估筛选字段授权");
        if (header(input, "archiveName") || input.getArchiveId() != null) {
            // 筛选或排序前剔除不可见身份，避免泄漏名称特征。
            var types = Arrays.stream(PartnerArchiveEnum.values()).map(PartnerArchiveEnum::getValue)
                    .filter(this::archiveVisible).toList();
            check(!types.isEmpty(), "请检查供方查询与名称授权");
            q.in(SrmReviewEntity::getArchiveType, types);
        }
        // 只使用绑定参数和预先确定的实体字段。
        q.eq(input.getRelationId() != null, SrmReviewEntity::getRelationId, input.getRelationId())
                .eq(input.getArchiveId() != null, SrmReviewEntity::getArchiveId, input.getArchiveId())
                .eq(input.getKind() != null, SrmReviewEntity::getKind, input.getKind())
                .eq(input.getCenter() != null, SrmReviewEntity::getCenter, input.getCenter())
                .eq(input.getStatus() != null, SrmReviewEntity::getStatus, input.getStatus())
                .eq(input.getNoticeFailed() != null, SrmReviewEntity::getNoticeFailed, input.getNoticeFailed());
        if (Boolean.TRUE.equals(input.getUnclaimed())) {
            // 与异常中心一致，只有待评分且无人接收的任务才需要认领。
            q.eq(SrmReviewEntity::getStatus, Status.PENDING.name()).isNull(SrmReviewEntity::getReceiverId);
        } else if (Boolean.FALSE.equals(input.getUnclaimed())) {
            // 反向筛选保留所有已结案、冻结及已有接收人的任务。
            q.and(x -> x.ne(SrmReviewEntity::getStatus, Status.PENDING.name()).or().isNotNull(SrmReviewEntity::getReceiverId));
        }
        if (Boolean.TRUE.equals(input.getOverdue())) {
            // 截止当日尚未逾期。
            q.eq(SrmReviewEntity::getStatus, Status.PENDING.name()).lt(SrmReviewEntity::getDueDate, DateUtil.today());
        } else if (Boolean.FALSE.equals(input.getOverdue())) {
            // 关闭、无截止日和未到期均不属于逾期。
            q.and(x -> x.ne(SrmReviewEntity::getStatus, Status.PENDING.name()).or()
                    .isNull(SrmReviewEntity::getDueDate).or().ge(SrmReviewEntity::getDueDate, DateUtil.today()));
        }
        // 动态筛选必须在分页前执行。
        design.restrict(q, RESOURCE, input.getExtensionFilter());
        PageUtil.applyHeaders(input, q, Map.of(
                "archiveName", SrmReviewEntity::getArchiveName, "categoryPath", SrmReviewEntity::getCategoryPath,
                "formalRound", SrmReviewEntity::getFormalRound, "kind", SrmReviewEntity::getKind,
                "center", SrmReviewEntity::getCenter, "status", SrmReviewEntity::getStatus,
                "periodStart", SrmReviewEntity::getPeriodStart, "dueDate", SrmReviewEntity::getDueDate,
                "createTime", SrmReviewEntity::getCreateTime), Map.of(
                "center", "CASE center WHEN 'DEV' THEN '开发中心' WHEN 'SUPPLY' THEN '供应链中心' END",
                "kind", "CASE kind WHEN 'FIRST' THEN '首次评分' WHEN 'PERIOD' THEN '周期复评' END",
                "status", "CASE status WHEN 'PENDING' THEN '待评分' WHEN 'APPROVED' THEN '已批准' "
                        + "WHEN 'KEPT' THEN '已保持' WHEN 'FROZEN' THEN '已冻结' WHEN 'CANCELLED' THEN '已取消' END"))
                .orderByDesc(SrmReviewEntity::getCreateTime, SrmReviewEntity::getId);
        // 稳定倒序分页后才构建可见任务数据。
        var page = tasks.selectPage(PageUtil.convert2PageQuery(input), q);
        return PageUtil.convert2PageResult(page, views(page.getRecords(), allowed));
    }

    /** 按任务范围定位 -> 投影详情，越界与缺失使用同一提示。 */
    @Transactional(readOnly = true)
    public SrmReviewVO queryDetail(Long id) {
        // 详情复用列表的数据和字段边界。
        log.info("供应商评估 - 查看任务, id: {}", id);
        var allowed = centers();
        var row = tasks.selectOne(scope(allowed).eq(SrmReviewEntity::getId, id));
        check(row != null, "任务不存在或不可访问");
        return views(List.of(row), allowed).get(0);
    }

    /** 核对派生字段与两个组成项 -> 缺少任一项不显示逾期。 */
    private boolean overdueVisible() {
        // 防止反推隐藏的状态和截止日期。
        return fields.canView(RESOURCE, "overdue") && fields.canView(RESOURCE, "status") && fields.canView(RESOURCE, "dueDate");
    }

    /** 批量查人员和进度 -> 复核来源 -> 计算允许动作 -> 填充有权扩展字段。 */
    private List<SrmReviewVO> views(List<SrmReviewEntity> rows, List<String> allowed) {
        if (rows.isEmpty()) {
            // 空页不产生无约束查询。
            return List.of();
        }
        // 根据已授权的记录主键批量查进度与凭据。
        var ids = rows.stream().map(SrmReviewEntity::getId).toList();
        var progress = tasks.progress(ids).stream().collect(Collectors.toMap(SrmReviewEntity::getId, Function.identity()));
        var done = results.selectList(Wrappers.lambdaQuery(SrmReviewResultEntity.class)
                .in(SrmReviewResultEntity::getReviewId, ids)).stream()
                .collect(Collectors.toMap(SrmReviewResultEntity::getReviewId, Function.identity()));
        // 姓名使用员工数据范围且不暴露人员主键。
        var names = users.visibleNames(rows.stream().flatMap(r -> Stream.of(r.getOwnerId(), r.getReceiverId()))
                .filter(Objects::nonNull).distinct().toList());
        // 公司开关和操作权限在本页内独立计算一次。
        boolean keep = fields.canEdit(RESOURCE, "reason") && granted("srm:review:keep")
                && rules.enabled(SrmSwitchEnum.REVIEW_KEEP.name());
        // 每页复用一次开发管理员资格，仅影响维护人身份，不改变字段、中心或任务状态。
        boolean trial = keep && rules.adminTrial();
        boolean score = granted("srm:score:query") && granted("srm:score:submit") && fields.canView(RESOURCE, "relationId");
        boolean showPath = categoryVisible();
        boolean showDue = overdueVisible();
        // 待认领由任务状态派生，不通过该标志透露无权查看的状态。
        boolean showStatus = fields.canView(RESOURCE, "status");
        // 评分操作还要求查看在审状态和中心。
        boolean showState = showStatus && fields.canView(RESOURCE, "inApproval")
                && fields.canView(RESOURCE, "center");
        // 受控 VO 不携带业务流程内部标志与用户主键。
        List<SrmReviewVO> views = new ArrayList<>();
        for (var row : rows) {
            // 保留任务发起时信息，关联名称另核来源权限。
            var view = BeanUtil.copy(row, SrmReviewVO.class);
            if (!archiveVisible(row.getArchiveType())) {
                view.setArchiveName(null);
                view.setArchiveId(null);
            }
            if (!showPath) {
                view.setCategoryPath(null);
            }
            // 同一任务所属和通知对象可不同。
            view.setOwnerName(row.getOwnerId() == null ? null : names.get(row.getOwnerId()));
            view.setReceiverName(row.getReceiverId() == null ? null : names.get(row.getReceiverId()));
            // 不把无人接收的历史凭据计入待办。
            view.setUnclaimed(showStatus ? unclaimed(row) : null);
            view.setOverdue(showDue ? overdue(row, DateUtil.today()) : null);
            // 在审不可保持，授权中心和实际维护人分别校验。
            var state = progress.get(row.getId());
            view.setInApproval(state.getInApproval());
            view.setFinished(showStatus ? state.getFinished() : null);
            view.setPeerPending(showStatus && fields.canView(RESOURCE, "center") ? state.getPeerPending() : null);
            boolean active = showState && Status.PENDING.equalsValue(row.getStatus())
                    && allowed.contains(row.getCenter()) && Boolean.FALSE.equals(state.getInApproval());
            view.setCanScore(active && score);
            // 周期保持仍需人工原分，开发演练由实际经办人记名办理。
            view.setCanKeep(active && keep && fields.canView(RESOURCE, "kind") && Kind.PERIOD.equalsValue(row.getKind())
                    && (trial || Objects.equals(row.getOwnerId(), RequestUtil.getRequestUserId()))
                    && Boolean.TRUE.equals(state.getHistoryValid()));
            // 完成记录替换建单时版本号，保持原分不生成评分单。
            var proof = done.get(row.getId());
            if (proof != null) {
                view.setReason(proof.getReason());
                view.setApplicationId(granted("srm:score:query") && fields.canView("srmScore", "applicationId")
                        ? proof.getApplicationId() : null);
                view.setCompletedTime(proof.getCompletedTime());
                view.setScoreVersion(proof.getScoreVersion());
            }
            views.add(view);
        }
        // 仅批量读取本页的可见扩展值。
        design.fill(RESOURCE, views);
        return views;
    }

    /** 识别评估审计编码 -> 其他业务由各自提供器读取。 */
    @Override
    public boolean supports(int businessType) {
        return businessType == DataChangeLogBusinessTypeEnum.SRM_REVIEW_VALUE;
    }

    /** 按键取得任务状态 -> 不读取人员资料、保持理由或其他敏感值。 */
    @Override
    public Object snapshot(Long targetDataId) {
        // 只记录确认前后的状态与版本。
        return tasks.selectOne(Wrappers.lambdaQuery(SrmReviewEntity.class)
                .select(SrmReviewEntity::getId, SrmReviewEntity::getStatus, SrmReviewEntity::getVersion)
                .eq(SrmReviewEntity::getId, targetDataId));
    }

    /** 验证独立动作与说明授权 -> 逐行调用代理事务 -> 返回成功或固定失败原因。 */
    public List<SrmReviewVO.Result> keep(List<SrmReviewUpdateDTO> items, boolean batch) {
        // 动作级权限不依赖单条表单的请求过滤器，批量也须重新检查。
        log.info("供应商评估 - 确认保持, 行数: {}", items.size());
        check(granted("srm:review:query") && granted(batch ? "srm:review:batchKeep" : "srm:review:keep"),
                "没有本次保持权限");
        fields.requireEdit(RESOURCE, "reason");
        // 按用户选择的顺序回报，单条失败不撤销其他已成功的任务。
        List<SrmReviewVO.Result> output = new ArrayList<>();
        for (var item : items) {
            try {
                // 批量行有独立校验与事务边界，单条由控制器先行校验。
                if (batch && !validator.validate(item).isEmpty()) {
                    output.add(new SrmReviewVO.Result(item.getId(), false, "请检查任务、版本及保持依据"));
                    continue;
                }
                // 通过事务代理触发逐行审计。
                proxy.getObject().keepOne(item, batch);
                output.add(new SrmReviewVO.Result(item.getId(), true, "已保持原评分"));
            } catch (BusinessException ex) {
                // 不回显原值或提交内容。
                log.info("供应商评估 - 保持未完成, id: {}", item.getId());
                output.add(new SrmReviewVO.Result(item.getId(), false, ex.getMessage()));
            } catch (RuntimeException ex) {
                // 事务异常逐行反馈，不将数据库细节交给调用方。
                log.error("供应商评估 - 保持事务失败, id: {}", item.getId(), ex);
                output.add(new SrmReviewVO.Result(item.getId(), false, "办理结果未明，请刷新后核对"));
            }
        }
        return output;
    }

    /** 按授权定位 -> 锁组合和任务 -> 复核原分版本与在审冲突 -> 记保持凭据并检查新周期。 */
    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.SRM_REVIEW_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].id", operation = "保持本中心原评分")
    public void keepOne(SrmReviewUpdateDTO input, boolean batch) {
        // 查询顺序与评分申请一致，先锁组合再锁任务，防止在审与保持并发通过。
        var allowed = centers();
        var key = tasks.selectOne(scope(allowed).select(SrmReviewEntity::getRelationId)
                .eq(SrmReviewEntity::getId, input.getId()));
        check(key != null, "任务不存在或不可访问");
        var source = locked(key.getRelationId());
        var task = tasks.selectOne(scope(allowed).eq(SrmReviewEntity::getId, input.getId()).last("FOR UPDATE"));
        // 在锁内按当前配置与员工身份复核，不接受提交人传入的目标中心。
        Long user = RequestUtil.getRequestUserId();
        // 先拒绝交接中的旧任务。开发管理员可以演练保持，不改任务所属，也不冒用原维护人。
        check(task != null && Objects.equals(task.getOwnerId(), source.getOwnerId()), "任务维护人已变化，请刷新后重试");
        // 在锁内重新验证中心，普通账号仍须本人维护。
        check(allowed.contains(task.getCenter()) && (user.equals(task.getOwnerId()) || rules.adminTrial())
                && rules.canScore(task.getCenter(), user), "仅本组合当前维护人可保持已授权中心的原分");
        check(fields.canView(RESOURCE, "center") && fields.canView(RESOURCE, "kind")
                && fields.canView(RESOURCE, "status") && fields.canView(RESOURCE, "inApproval"), "请检查中心及任务字段授权");
        fields.requireEdit(RESOURCE, "reason");
        check(rules.enabled((batch ? SrmSwitchEnum.REVIEW_BATCH_KEEP : SrmSwitchEnum.REVIEW_KEEP).name()),
                "公司尚未开放本次保持操作");
        if (Status.KEPT.equalsValue(task.getStatus()) && input.getVersion() == task.getVersion() - 1) {
            // 原请求重放只对同一经办人、对应旧版本返回既有结果。
            var proof = results.selectOne(Wrappers.lambdaQuery(SrmReviewResultEntity.class)
                    .eq(SrmReviewResultEntity::getReviewId, task.getId()));
            check(proof != null && user.equals(proof.getCompletedBy()) && input.getReason().equals(proof.getReason()),
                    "任务已处理，请刷新");
            return;
        }
        // 只允许已完成首评且本中心无在审单的本期任务。
        var progress = tasks.progress(List.of(task.getId())).get(0);
        validateKeep(task, source, input.getVersion(), Boolean.TRUE.equals(progress.getInApproval()));
        // 主字段与扩展值跟随状态更新整体回滚。
        RequestUtil.verifyCurrentSession();
        design.validateRequired(RESOURCE, input, new SrmReviewUpdateDTO());
        design.save(RESOURCE, task.getId(), input.getExtensions(), false);
        complete(task, null, input.getReason());
        // 一次操作最多关闭原任务，跨期补办后按新期生成待评。
        reconcile(source, true);
    }

    /** 验证未结周期 -> 核实组合起次、在审和本中心人工评分版本，任一冲突拒绝。 */
    static void validateKeep(SrmReviewEntity task, SrmReviewEntity source, Integer version, boolean pending) {
        // 任务版本仅在业务变更时推进，站内信状态不影响保持。
        check(Status.PENDING.equalsValue(task.getStatus()) && version.equals(task.getVersion()), "任务已变更，请刷新");
        check(Kind.PERIOD.equalsValue(task.getKind()), "首次评估不得保持原评分");
        check(Boolean.TRUE.equals(source.getEnabled()) && CooperationState.FORMAL.name().equals(source.getCooperationState())
                && task.getFormalRound().equals(source.getFormalRound()), "组合状态或合作起次已变更");
        check(!pending, "本中心有评分申请在审");
        // 已验证的零分仍为合法原分，初始化六分无人工依据不可保持。
        var center = SrmScoreCenter.valueOf(task.getCenter());
        boolean valid = Boolean.TRUE.equals(center == SrmScoreCenter.DEV ? source.getDevValid() : source.getSupplyValid());
        check(manual(source, center) && valid && task.getScoreVersion() != null
                && task.getScoreVersion().equals(version(source, center)), "本中心无历史人工评分或原分版本已变化");
    }

    /** 评分事务中仅订阅批准事件 -> 对应未结任务完成 -> 补查下一评估期。 */
    @EventListener
    @Transactional(rollbackFor = Exception.class)
    public void onScore(ScoreApproved event) {
        // 旧申请的重复通知不能关闭新一期，版本匹配是必要条件。
        var source = locked(event.relationId());
        var center = SrmScoreCenter.valueOf(event.center());
        if (!Boolean.TRUE.equals(source.getEnabled()) || !CooperationState.FORMAL.name().equals(source.getCooperationState())
                || !event.centerVersion().equals(version(source, center)) || !manual(source, center)) {
            return;
        }
        // 未结束任务优先，无在途任务时判断是否需要生成本期任务。
        var task = tasks.selectOne(Wrappers.lambdaQuery(SrmReviewEntity.class)
                .eq(SrmReviewEntity::getRelationId, event.relationId()).eq(SrmReviewEntity::getCenter, event.center())
                .eq(SrmReviewEntity::getFormalRound, source.getFormalRound()).eq(SrmReviewEntity::getStatus, Status.PENDING.name())
                .last("FOR UPDATE"));
        if (task != null && (task.getScoreVersion() == null || event.centerVersion() > task.getScoreVersion())) {
            // 只关当前中心这一张任务，另一中心不跟随完成。
            complete(task, event, null);
        }
        // 已完成一方不会触发第二张首评。
        reconcile(source, true);
    }

    /** 收到组合生效事件 -> 先读取评分模块已处理的人工标志 -> 再生成或迁移待办。 */
    @Order(20)
    @EventListener
    @Transactional(rollbackFor = Exception.class)
    public void onRelation(RelationEvent event) {
        // 仅以数据库最新状态为准，重复事件不回退已完成任务。
        log.info("供应商评估 - 同步组合, relationId: {}", event.relationId());
        reconcile(locked(event.relationId()), true);
    }

    /** 锁定供货组合 -> 联查有效人员、分类路径和两个中心的当前依据。 */
    private SrmReviewEntity locked(Long relationId) {
        // 锁与评分模块共用，不采用额外的分布式锁。
        check(tasks.lockRelation(relationId) != null, "供货组合不存在");
        var source = tasks.source(relationId);
        check(source != null, "供货组合的档案或目录缺失");
        return source;
    }

    /** 条件关闭未结任务 -> 写入一个不可覆盖的中心结果，失败整笔回滚。 */
    private void complete(SrmReviewEntity task, ScoreApproved approved, String reason) {
        // 写入时按任务键、原状态、版本和当前维护人再次约束。
        var update = Wrappers.lambdaUpdate(SrmReviewEntity.class)
                .eq(SrmReviewEntity::getId, task.getId()).eq(SrmReviewEntity::getStatus, Status.PENDING.name())
                .eq(approved == null && task.getOwnerId() != null, SrmReviewEntity::getOwnerId, task.getOwnerId())
                .isNull(approved == null && task.getOwnerId() == null, SrmReviewEntity::getOwnerId);
        // 乐观锁插件自动校验并递增版本。
        var patch = new SrmReviewEntity();
        patch.setVersion(task.getVersion());
        patch.setStatus((approved == null ? Status.KEPT : Status.APPROVED).name());
        check(tasks.update(patch, update) == 1, "评估任务已变更，请刷新");
        // 保持仅记录原版本与说明，绝不伪造申请。
        var proof = new SrmReviewResultEntity();
        proof.setReviewId(task.getId());
        proof.setCompletedBy(RequestUtil.getRequestUserId());
        proof.setCompletedTime(DateUtil.now());
        proof.setScoreVersion(approved == null ? task.getScoreVersion() : approved.centerVersion());
        proof.setApplicationId(approved == null ? null : approved.applicationId());
        proof.setReason(reason);
        check(results.insert(proof) == 1, "无法保存评估完成记录");
    }

    /** 核验手工标志 -> 读取对应中心的真实审批版本，规则缺失不抹去已证明的历史。 */
    static boolean manual(SrmReviewEntity source, SrmScoreCenter center) {
        // 初始化与淘汰不代表已验证。受控迁入的十项原值即使暂时无法定级也有独立版本。
        return Boolean.TRUE.equals(center == SrmScoreCenter.DEV ? source.getDevManual() : source.getSupplyManual())
                && version(source, center) != null && version(source, center) > 0;
    }

    /** 区分中心 -> 返回本中心获批版本，不使用综合重算版本。 */
    private static Integer version(SrmReviewEntity source, SrmScoreCenter center) {
        // 另一中心审批不造成保持冲突。
        return center == SrmScoreCenter.DEV ? source.getDevVersion() : source.getSupplyVersion();
    }

    /** 未配置不建周期任务 -> 自然半年按北京时间分界，否则只用满 180 天周期。 */
    static LocalDate period(String mode, LocalDate formal, LocalDate today) {
        if (mode == null || formal.isAfter(today)) {
            return null;
        }
        // 取得当前期的唯一起日，跨多期只补当前期。
        LocalDate start = switch (Mode.valueOf(mode)) {
            case HALF_YEAR -> LocalDate.of(today.getYear(), today.getMonthValue() < 7 ? 1 : 7, 1);
            case DAYS_180 -> formal.plusDays(ChronoUnit.DAYS.between(formal, today) / INTERVAL_DAYS * INTERVAL_DAYS);
        };
        // 转正式所在期由首评负责。
        return start.isAfter(formal) ? start : null;
    }

    /** 仅未结且未冻结的无接收人任务可以认领。 */
    static boolean unclaimed(SrmReviewEntity row) {
        // 关闭时保留原接收人快照，快照为空不再表示有待办。
        return Status.PENDING.equalsValue(row.getStatus()) && row.getReceiverId() == null;
    }

    /** 识别未结任务 -> 按截止日期判断，空配置不擅自设置逾期日。 */
    static boolean overdue(SrmReviewEntity row, LocalDate today) {
        // 自然日结束后才转逾期。
        return Status.PENDING.equalsValue(row.getStatus()) && row.getDueDate() != null && row.getDueDate().isBefore(today);
    }

    /** 淘汰或跨起次时终止 -> 暂停及非正式时冻结 -> 同起次恢复时续办。 */
    static Status target(SrmReviewEntity source, SrmReviewEntity task) {
        if (CooperationState.ELIMINATED.name().equals(source.getCooperationState())
                || !Objects.equals(source.getFormalRound(), task.getFormalRound())) {
            return Status.CANCELLED;
        }
        // 保留冻结前的版本和截止日，恢复不算结案。
        return Boolean.TRUE.equals(source.getEnabled()) && CooperationState.FORMAL.name().equals(source.getCooperationState())
                ? Status.PENDING : Status.FROZEN;
    }

    /** 复核未结任务 -> 维护人或提醒对象变更时移交 -> 首评优先 -> 评估当前周期。 */
    private List<SrmReviewEntity> reconcile(SrmReviewEntity source, boolean sendAfterCommit) {
        // 用锁定读获取其他中心最新提交，不能沿用审批开始时的一致性读版本。
        var open = tasks.selectList(Wrappers.lambdaQuery(SrmReviewEntity.class)
                .eq(SrmReviewEntity::getRelationId, source.getRelationId())
                .in(SrmReviewEntity::getStatus, Status.PENDING.name(), Status.FROZEN.name())
                .orderByAsc(SrmReviewEntity::getId).last("FOR UPDATE"));
        // 未设置时不臆定截止日期，已有明确日期不因重新发布而追改。
        Integer days = rules.reviewDueDays();
        List<SrmReviewEntity> pending = new ArrayList<>();
        for (var task : open) {
            // 旧起次任务仅终止，不迁移已结凭据。
            var status = target(source, task);
            var due = task.getDueDate() == null && days != null ? task.getPeriodStart().plusDays(days) : task.getDueDate();
            boolean transferred = !Objects.equals(task.getReceiverId(), source.getReceiverId());
            if (transferred || !Objects.equals(task.getOwnerId(), source.getOwnerId())
                    || !status.equalsValue(task.getStatus()) || !Objects.equals(due, task.getDueDate())) {
                // 条件包括原状态和版本，人员失效需显式置空。
                var update = Wrappers.lambdaUpdate(SrmReviewEntity.class)
                        .eq(SrmReviewEntity::getId, task.getId()).eq(SrmReviewEntity::getStatus, task.getStatus())
                        .set(SrmReviewEntity::getOwnerId, source.getOwnerId())
                        .set(SrmReviewEntity::getReceiverId, source.getReceiverId());
                var patch = new SrmReviewEntity();
                patch.setVersion(task.getVersion());
                patch.setStatus(status.name());
                patch.setDueDate(due);
                if (transferred) {
                    // 新接收人只看自己的送达进度。
                    patch.setNoticeStage(0);
                    patch.setNoticeFailed(false);
                }
                check(tasks.update(patch, update) == 1, "任务已变更，请重新检查");
                // 消息只能按已提交的新版本认领。
                task.setVersion(patch.getVersion());
                task.setStatus(patch.getStatus());
                task.setDueDate(due);
                task.setReceiverId(source.getReceiverId());
                task.setOwnerId(source.getOwnerId());
                if (transferred) {
                    task.setNoticeStage(0);
                }
            }
            if (status == Status.PENDING) {
                pending.add(task);
            }
        }
        if (pending.isEmpty() && Boolean.TRUE.equals(source.getEnabled())
                && CooperationState.FORMAL.name().equals(source.getCooperationState())) {
            // 首次或周期均不与另一张未结任务并行。
            createDue(source, pending, days);
        }
        if (sendAfterCommit && !pending.isEmpty() && rules.enabled(SrmSwitchEnum.REVIEW_REMINDER.name())) {
            // 评分和组合事件只负责产生待发记录，提交后另启事务。
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                /** 主事务成功 -> 领取未发任务，通知失败留在原任务等待补发。 */
                @Override
                public void afterCommit() {
                    // 不在业务事务内投递消息。
                    pending.forEach(SrmReviewService.this::deliver);
                }
            });
        }
        return pending;
    }

    /** 按起次判断首评缺口 -> 已有双中心原分则判断周期 -> 已生成不重复写入。 */
    private void createDue(SrmReviewEntity source, List<SrmReviewEntity> pending, Integer days) {
        // 旧记录没有明确起次时不能拿当前日期替代。
        check(source.getFormalRound() != null && source.getFormalRound() > 0 && source.getFormalTime() != null,
                "正式合作起次或日期缺失，请核对供货组合");
        LocalDate formal = source.getFormalTime().toLocalDate();
        boolean first = !manual(source, SrmScoreCenter.DEV) || !manual(source, SrmScoreCenter.SUPPLY);
        LocalDate start = first ? formal : period(rules.reviewMode(), formal, DateUtil.today());
        if (start == null) {
            return;
        }
        // 同期已生成的任务即使已办结也不能再建；计时模式变更不得生成倒序历史。
        var existing = tasks.selectList(Wrappers.lambdaQuery(SrmReviewEntity.class).select(SrmReviewEntity::getId)
                .eq(SrmReviewEntity::getRelationId, source.getRelationId())
                .eq(SrmReviewEntity::getFormalRound, source.getFormalRound())
                .ge(SrmReviewEntity::getPeriodStart, start).last("LIMIT 1 FOR UPDATE"));
        if (!existing.isEmpty()) {
            return;
        }
        for (var center : SrmScoreCenter.values()) {
            if (first && manual(source, center)) {
                // 首评前已有真实单中心评分的，只派给另一方。
                continue;
            }
            // 保留建单时供方名称和路径，不写入未授权评分内容。
            var row = new SrmReviewEntity();
            row.setRelationId(source.getRelationId());
            row.setArchiveId(source.getArchiveId());
            row.setArchiveType(source.getArchiveType());
            row.setArchiveName(source.getArchiveName());
            row.setCategoryPath(source.getCategoryPath());
            row.setFormalRound(source.getFormalRound());
            row.setOwnerId(source.getOwnerId());
            row.setReceiverId(source.getReceiverId());
            row.setPeriodStart(start);
            row.setDueDate(days == null ? null : start.plusDays(days));
            row.setKind((first ? Kind.FIRST : Kind.PERIOD).name());
            row.setCenter(center.name());
            row.setScoreVersion(version(source, center));
            row.setStatus(Status.PENDING.name());
            row.setNoticeStage(0);
            row.setNoticeFailed(false);
            row.setVersion(0);
            // 新建与动态字段必要校验同事务。
            check(tasks.insert(row) == 1, "评估任务生成失败");
            design.save(RESOURCE, row.getId(), Map.of(), true);
            pending.add(row);
        }
    }

    /** 独立提交一个组合或一条提醒 -> 任一失败不撤销已完成的其他组合。 */
    private TransactionTemplate isolated() {
        // 使用现有事务管理器，通知执行时即使前一个事务资源尚未清理，也必须使用独立事务。
        var transaction = new TransactionTemplate(manager);
        transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        transaction.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        return transaction;
    }

    /** 每日北京时间补扫 -> 未明确启用时跳过，人工补扫另行授权。 */
    @Scheduled(cron = "0 10 0 * * *", zone = DateUtil.TIME_ZONE_ID)
    public void daily() {
        // 公司开关默认关闭，不向第三方系统发送。
        if (rules.enabled(SrmSwitchEnum.REVIEW_SCAN.name())) {
            scan();
        }
    }

    /** 游标分批 -> 逐组合独立补扫 -> 独立补发并返回汇总结果。 */
    public SrmReviewVO.Scan scan() {
        // 自动化不合并未获授权的提醒动作。
        boolean remind = rules.enabled(SrmSwitchEnum.REVIEW_REMINDER.name());
        // 每批取后续组合，不随任务插入而跳页。
        long cursor = 0L;
        // 按组统计成功、失败，提醒投递单独统计条数。
        int processed = 0;
        int failed = 0;
        int sent = 0;
        var transaction = isolated();
        while (true) {
            // 人工操作的执行身份失效时停止后续扫描。
            RequestUtil.verifyCurrentSession();
            var ids = tasks.candidates(cursor);
            if (ids.isEmpty()) {
                break;
            }
            for (Long relationId : ids) {
                cursor = relationId;
                // 失败回执会晚于原事务回滚，记录发起时间以免覆盖后来已解决的组合。
                var attemptTime = DateUtil.now();
                try {
                    // 同页组合逐个提交，等锁期间可能撤销手工补扫授权。
                    var pending = transaction.execute(status -> {
                        // 锁定组合及当前评分，拒绝沿用分页前的会话状态写入。
                        var source = locked(relationId);
                        // 定时补扫未绑定请求回调，人工请求在写入前核实身份。
                        RequestUtil.verifyCurrentSession();
                        // 待办与成功状态原子提交；通知阶段另由任务本身标记。
                        var rows = reconcile(source, false);
                        // 同一组合只保留最新一次补扫结论。
                        tasks.recordScan(relationId, false, attemptTime, RequestUtil.getRequestUserId());
                        return rows;
                    });
                    processed++;
                    if (remind) {
                        for (var row : pending) {
                            // 发送返回 0 表示已发送、无接收人或任务失效。
                            int count = deliver(row);
                            if (count < 0) {
                                failed++;
                            } else {
                                sent += count;
                            }
                        }
                    }
                } catch (RuntimeException ex) {
                    // 会话已失效时终止人工请求，不能记成业务异常并继续补扫。
                    RequestUtil.verifyCurrentSession();
                    // 不因个别异常阻止其他组合的例行补扫。
                    log.error("供应商评估 - 补扫失败, relationId: {}", relationId, ex);
                    try {
                        // 已回滚的任务可能尚无主键，按组合记录异常，绝不登记原始错误或消息。
                        transaction.executeWithoutResult(status ->
                                tasks.recordScan(relationId, true, attemptTime, RequestUtil.getRequestUserId()));
                    } catch (RuntimeException recording) {
                        // 数据库故障仍计入失败汇总，日志可通过组合键定位。
                        log.error("供应商评估 - 补扫异常登记失败, relationId: {}", relationId, recording);
                    }
                    failed++;
                }
            }
        }
        log.info("供应商评估 - 补扫完成, processed: {}", processed);
        return new SrmReviewVO.Scan(processed, failed, sent);
    }

    /** 校验当前执行人与原补扫权限 -> 额外核验异常中心及应用来源权限。 */
    private void requireRetry() {
        // 仅允许已有补扫能力且另获异常处理权的账号，不能通过新入口提权。
        check(RequestUtil.getRequestUserId() != null && granted("srm:incident:query") && granted("srm:incident:retry")
                && granted("srm:review:query") && granted("srm:review:exceptions") && granted("srm:review:scan"),
                "请检查供应商异常处理和评估补扫权限");
        // 开放应用必须能查看对应来源任务，重试授权不能转化为全量补扫权。
        RequestUtil.requireOpenRoute("GET /openapi/srm/review/page");
    }

    /**
     * 复核组合来源及版本 -> 加锁后再次校验并认领未解决的异常 -> 原子补扫 ->
     * 按独立提醒开关投递，失败留在提醒队列。业务冲突和补扫错误不关闭异常。
     * @param input 供货组合主键与版本
     * @return 成功补扫的组合数和另行投递的失败、成功条数
     */
    public SrmReviewVO.Scan retryScan(SrmReviewRetryDTO input) {
        // 先验证原业务授权，再读取可见档案，不使用任务授权代替组合授权。
        requireRetry();
        // 限制外部调用者必须有异常源和原组合的查看权。
        RequestUtil.requireOpenRoute("GET /openapi/srm/review/incidents/page");
        RequestUtil.requireOpenRoute("GET /openapi/srm/relation/page");
        // 组合身份授权来自原组合服务，失败和不存在用同一个拒绝路径。
        var sourceService = relations.getObject();
        // 进入锁之前拒绝已失权或版本过期的记录。
        check(input.getVersion().equals(sourceService.queryDetail(input.getId()).getVersion()), "组合已变化，请刷新");
        // 先锁组合，再锁异常标记，顺序与日常补扫一致。
        var pending = isolated().execute(tx -> {
            // 锁后重读有效来源，不把客户端的组合状态带入评估逻辑。
            var source = locked(input.getId());
            // 复查等待锁期间的组合和主档权限。
            check(input.getVersion().equals(sourceService.queryDetail(input.getId()).getVersion()), "组合已变化，请刷新");
            // 更新前复核身份，避免离职、撤权后仍继续执行。
            RequestUtil.verifyCurrentSession();
            // 未命中失败标记时禁止把此入口用作任意组合的补扫。
            check(tasks.claimScan(input.getId(), RequestUtil.getRequestUserId(), DateUtil.now()) == 1,
                    "该组合没有待处理的补扫异常，请刷新");
            // 失败时回滚认领及新建的所有任务。
            return reconcile(source, false);
        });
        // 提醒总数与补扫组合数分别计算，未开启提醒时只补任务。
        int sent = 0;
        // 提醒失败在原任务上继续跟踪，不能给出全部成功的回执。
        int failed = 0;
        if (rules.enabled(SrmSwitchEnum.REVIEW_REMINDER.name())) {
            for (var task : pending) {
                // 已发送、任务状态变化或无接收人时不计成功。
                int count = deliver(task);
                if (count < 0) {
                    failed++;
                } else {
                    sent += count;
                }
            }
        }
        // 定向补扫始终只处理一组，不记录消息内容。
        log.info("供应商评估 - 异常组合补扫完成, relationId: {}", input.getId());
        return new SrmReviewVO.Scan(1, failed, sent);
    }

    /**
     * 复核提醒异常范围 -> 锁组合、任务和当前有效接收人 -> 必要时更新分派 ->
     * 同事务认领并发送当前阶段的站内提醒，失败恢复原异常；不变更评分和其他中心。
     * @param input 评估任务主键与版本
     * @return 实际成功补发一条的回执，失权、不可送达、已发送或版本冲突均拒绝
     */
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.SRM_REVIEW_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].id", operation = "重试供应商评估提醒")
    public SrmReviewVO.Scan retryNotice(SrmReviewRetryDTO input) {
        // 重试必须有权查看目标异常的判别字段，不能利用提示探测其他任务。
        requireRetry();
        check(fields.canView(RESOURCE, "status") && fields.canView(RESOURCE, "unclaimed")
                && fields.canView(RESOURCE, "noticeFailed"), "请检查评估异常字段权限");
        // 只查已授权任务所属组合，保持与原评估业务相同的加锁顺序。
        var allowed = centers();
        // 未命中时不披露任务是否存在。
        var key = tasks.selectOne(scope(allowed).select(SrmReviewEntity::getRelationId)
                .eq(SrmReviewEntity::getId, input.getId()));
        check(key != null, "任务不存在或不可访问");
        // 从组合和原档案确定真实接收人，不允许提交任意收件人。
        var source = locked(key.getRelationId());
        // 锁内复核任务归属、状态和当前版本，已处理的记录不能重复发送。
        var task = tasks.selectOne(scope(allowed).eq(SrmReviewEntity::getId, input.getId())
                .eq(SrmReviewEntity::getRelationId, source.getRelationId()).last("FOR UPDATE"));
        check(task != null && input.getVersion().equals(task.getVersion()) && Status.PENDING.equalsValue(task.getStatus())
                && target(source, task) == Status.PENDING
                && (task.getReceiverId() == null || Boolean.TRUE.equals(task.getNoticeFailed())),
                "任务已变化或无待处理的提醒异常，请刷新");
        // 停用提醒不得通过手工重试绕过。
        check(rules.enabled(SrmSwitchEnum.REVIEW_REMINDER.name()), "公司尚未开启评估提醒");
        check(source.getReceiverId() != null, "没有有效接收人，请先核实引入人和供货组合维护人");
        // 演练不得向其他员工投递，也不能误将他人提醒标记为已送达。
        check(source.getReceiverId().equals(RequestUtil.getRequestUserId()) || !rules.adminTrial(),
                "开发演练仅允许补发给本人的提醒");
        // 等锁后再次复查身份与授权。
        RequestUtil.verifyCurrentSession();
        if (!Objects.equals(source.getReceiverId(), task.getReceiverId())) {
            // 仅变更所选任务的提醒对象；原有维护人交接仍走原流程。
            var patch = new SrmReviewEntity();
            patch.setReceiverId(source.getReceiverId());
            patch.setNoticeStage(0);
            patch.setVersion(task.getVersion());
            // 业务版本由乐观锁插件递增，旧版本或不再待评时整次回滚。
            check(tasks.update(patch, Wrappers.lambdaUpdate(SrmReviewEntity.class)
                    .eq(SrmReviewEntity::getId, task.getId()).eq(SrmReviewEntity::getStatus, Status.PENDING.name())) == 1,
                    "评估任务已变化，请刷新");
            // 原子认领使用更新后的接收人、阶段和新版本。
            task.setReceiverId(patch.getReceiverId());
            task.setNoticeStage(0);
            task.setVersion(patch.getVersion());
        }
        // 仅认领成功且站内信实际写入才返回成功，任何失败都保留原异常。
        check(sendNotice(task, overdue(task, DateUtil.today()) ? 2 : 1) == 1, "提醒已发送或任务已变化，请刷新");
        log.info("供应商评估 - 异常提醒补发完成, id: {}", input.getId());
        return new SrmReviewVO.Scan(1, 0, 1);
    }

    /** 在调用方事务中原子认领 -> 阶段已送达则跳过，否则写入无敏感正文的站内信。 */
    private int sendNotice(SrmReviewEntity row, int stage) {
        // 双节点竞争时由版本、状态、接收人和阶段共同保证只有一条消息。
        if (tasks.markNotice(row, stage, false) != 1) {
            return 0;
        }
        // 站内信仅导航到受保护页面，阅读消息不改变任务状态。
        var message = new BusinessMessageSendDTO();
        message.setBusinessType(BusinessMessageBusinessTypeEnum.GENERAL.getValue());
        message.setMessageChannel(BusinessMessageChannelEnum.MAIL.getValue());
        message.setReceiverUserType(UserTypeEnum.ADMIN_USER.getValue());
        message.setReceiverUserId(row.getReceiverId());
        message.setDataId(row.getId());
        message.setTitle(stage == 2 ? "供应商评估已逾期" : "供应商评估待办");
        message.setContent("请进入「供应商管理 → 供应商待办」查看，按当前授权办理。");
        // 消息写入失败时原子回滚认领，不得直接报告送达。
        messages.sendMessage(message);
        return 1;
    }

    /** 跳过无对象与重复通知 -> 原子认领后写站内信 -> 失败另记待重试标记。 */
    private int deliver(SrmReviewEntity row) {
        // 初次与逾期每个接收对象各一次，漏发到逾期时只推送逾期提醒。
        int stage = overdue(row, DateUtil.today()) ? 2 : 1;
        if (row.getReceiverId() == null || row.getNoticeStage() >= stage) {
            return 0;
        }
        // 评分、交接和补扫均走此入口。开发演练跳过他人的提醒，保留接收人及未发状态。
        if (!row.getReceiverId().equals(RequestUtil.getRequestUserId()) && rules.adminTrial()) {
            return 0;
        }
        try {
            // 任务和接收人变更、其他节点已发送时不能重复投递。
            return isolated().execute(status -> sendNotice(row, stage));
        } catch (RuntimeException ex) {
            // 原子领用和消息回滚后再登记失败，下次补扫按原业务版本重新领取。
            log.error("供应商评估 - 站内通知失败, id: {}", row.getId(), ex);
            try {
                isolated().executeWithoutResult(status -> tasks.markNotice(row, stage, true));
            } catch (RuntimeException recording) {
                // 数据库故障仍保留未送达阶段，不会被当作已投递。
                log.error("供应商评估 - 通知状态登记失败, id: {}", row.getId(), recording);
            }
            return -1;
        }
    }
}
