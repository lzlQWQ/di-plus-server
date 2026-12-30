package com.diluxue.diplus.boot.module.business.srm.score.service.impl;

import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.boot.module.business.srm.score.domain.bo.SrmScoreLineBO;
import com.diluxue.diplus.boot.module.business.srm.score.domain.dto.SrmScoreAddDTO;
import com.diluxue.diplus.boot.module.business.srm.score.domain.dto.SrmScoreItemAddDTO;
import com.diluxue.diplus.boot.module.business.srm.score.domain.dto.SrmScoreUpdateDTO;
import com.diluxue.diplus.boot.module.business.srm.score.domain.dto.query.SrmScoreQueryDTO;
import com.diluxue.diplus.boot.module.business.srm.score.domain.entity.SrmScoreApplicationEntity;
import com.diluxue.diplus.boot.module.business.srm.score.domain.entity.SrmScoreAssignmentEntity;
import com.diluxue.diplus.boot.module.business.srm.score.domain.entity.SrmScoreEntity;
import com.diluxue.diplus.boot.module.business.srm.score.domain.entity.SrmScoreHistoryEntity;
import com.diluxue.diplus.boot.module.business.srm.score.domain.entity.SrmScoreItemEntity;
import com.diluxue.diplus.boot.module.business.srm.score.domain.vo.SrmScoreApplicationVO;
import com.diluxue.diplus.boot.module.business.srm.score.domain.vo.SrmScoreItemVO;
import com.diluxue.diplus.boot.module.business.srm.score.domain.vo.SrmScoreVO;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import static com.diluxue.diplus.boot.module.business.srm.score.constant.SrmScoreStatus.*;
import static com.diluxue.diplus.boot.module.business.srm.score.constant.SrmScoreCenter.DEV;
import static com.diluxue.diplus.boot.module.business.srm.score.constant.SrmScoreCenter.SUPPLY;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.srm.relation.constant.CooperationState;
import com.diluxue.diplus.boot.module.business.srm.relation.constant.RelationAction;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.bo.RelationEvent;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.bo.SrmRegradeBO;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.vo.SrmGradeVO;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.vo.SrmRuleVO;
import com.diluxue.diplus.boot.module.business.srm.rules.service.SrmRuleService;
import com.diluxue.diplus.boot.module.business.srm.score.constant.SrmScoreIndex;
import com.diluxue.diplus.boot.module.business.srm.score.constant.SrmScoreKind;
import com.diluxue.diplus.boot.module.business.srm.score.constant.SrmScoreOperation;
import com.diluxue.diplus.boot.module.business.srm.score.constant.SrmScoreStatus;
import com.diluxue.diplus.boot.module.business.srm.score.dao.SrmScoreDao;
import com.diluxue.diplus.boot.module.business.srm.score.dao.SrmScoreApplicationDao;
import com.diluxue.diplus.boot.module.business.srm.score.dao.SrmScoreAssignmentDao;
import com.diluxue.diplus.boot.module.business.srm.score.dao.SrmScoreHistoryDao;
import com.diluxue.diplus.boot.module.business.srm.score.dao.SrmScoreItemDao;
import com.diluxue.diplus.boot.module.business.srm.score.domain.bo.ScoreApproved;
import com.diluxue.diplus.boot.module.business.srm.score.service.SrmScoreService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 双中心评分审批、初始化与版本重算。
 * @author Codex
 * @since 2026/12/29
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SrmScoreServiceImpl implements SrmScoreService, DataChangeLogSnapshotProvider, PageRecords.ReferenceSource {
    /** 评分字段目录与申请动态字段共用标识。 */
    private static final String RESOURCE = "srmScore";
    /** 新增授权不赋予在审修改权。 */
    private static final String CREATE = "srmScoreCreate";
    /** 规则中的初始分，仅首评前使用。 */
    private static final BigDecimal INITIAL = BigDecimal.valueOf(6);
    private final SrmScoreDao scores;
    private final SrmScoreApplicationDao applications;
    private final SrmScoreAssignmentDao assignments;
    private final SrmScoreItemDao items;
    private final SrmScoreHistoryDao history;
    private final SrmRuleService rules;
    private final ApplicationEventPublisher publisher;
    private final UserService users;
    private final DataScopeResolver scopes;
    private final PartnerArchiveService archives;
    private final FieldAccess fields;
    private final PageDesignService design;
    private final BizNoUtil numbers;

    /** 检查业务条件 -> 失败只记录固定提示并撤销本次事务。 */
    private static void check(boolean valid, String reason) {
        if (!valid) {
            // 不输出分数、说明或人员资料。
            log.error("分类评分 - 操作受阻, reason: {}", reason);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, reason);
        }
    }

    /** 读取最新有效身份 -> 超管或来自当前权限清单的操作才放行。 */
    private boolean granted(String permission) {
        // 应用代办沿用交集后的权限。
        var actor = RequestUtil.getRequestUser();
        var grants = RequestUtil.getUserPermission();
        return actor != null && (Boolean.TRUE.equals(actor.getAdministratorFlag())
                || grants != null && grants.getPermissionList() != null && grants.getPermissionList().contains(permission));
    }

    /**
     * 执行流程：核对供方身份 -> 应用校验所属档案路径 -> 再核验收窄后的标签权。
     * @param type 当前评分申请关联的往来档案身份
     * @return 最终字段范围仍允许读取该身份的档案
     * @throws BusinessException 所需来源路径未授权
     */
    private boolean reference(PartnerArchiveEnum type) {
        // 缺少主档查询或名称权限不允许查询其评分。
        if (!archives.canReference(type)) return false;
        // 档案查询的字段白名单也参与本次评分读取。
        RequestUtil.requireOpenRoute(type == PartnerArchiveEnum.FACTORY
                ? "GET /openapi/partner/factory/page" : "GET /openapi/partner/supplier/page");
        // 直接校验单一来源时也须使用该路径生效后的档案权限。
        return RequestUtil.getOpenAccount() == null || archives.canReference(type);
    }

    /**
     * 执行流程：分别核对供应商和加工厂 -> 按最后的白名单复核供应商 -> 生成固定的身份范围条件。
     * @return 可嵌入申请查询的受控条件，供列表、计数和批量读取共用
     * @throws BusinessException 两种身份均无权查看
     */
    private String sourceScope() {
        // 供应商先核验，不能假定后续加工厂路由不影响该身份。
        boolean supplierCandidate = reference(PartnerArchiveEnum.SUPPLIER);
        // 第二个来源可能收窄第一个来源的字段。
        boolean factory = reference(PartnerArchiveEnum.FACTORY);
        // 若供应商姓名已被隐藏，只能使用仍符合条件的加工厂。
        boolean supplier = supplierCandidate && (RequestUtil.getOpenAccount() == null
                || archives.canReference(PartnerArchiveEnum.SUPPLIER));
        // 权限枚举决定固定子句，不拼接用户参数。
        check(supplier || factory, "无供方档案查看权限");
        return supplier && factory ? "a.archive_type IN (1,2)" : supplier ? "a.archive_type=1" : "a.archive_type=2";
    }

    /** 单一来源按身份校验 -> 异常或越权时整单不可访问。 */
    private void requireSource(SrmScoreEntity link) {
        // 身份只能由档案给出。
        check(link.getArchiveType() != null && reference(link.getArchiveType() == PartnerArchiveEnum.FACTORY_VALUE
                ? PartnerArchiveEnum.FACTORY : PartnerArchiveEnum.SUPPLIER), "供货组合不可访问");
    }

    /** 展示筛选或引用 -> 拒绝未授权字段。 */
    private void visible(String key) {
        // 不允许通过筛选反推结果。
        check(fields.canView(RESOURCE, key), "缺少评分字段查看权限");
    }

    /** 仅按真实组合定位 -> 写入前锁同一组合，保持、淘汰和交叉批准在此串行。 */
    private SrmScoreEntity relation(Long id, boolean lock) {
        // 即使评分结果尚未生成，组合锁依然可用。
        var links = scores.relations(List.of(id), null, lock);
        check(links.size() == 1, "组合不存在或已解除");
        return links.getFirst();
    }

    /** 以唯一本期结果为准 -> 在持锁事务中重新读取最新版本。 */
    private SrmScoreEntity current(Long id, boolean lock) {
        // 锁定读避免等锁之前的快照影响交叉审批。
        return scores.selectOne(Wrappers.lambdaQuery(SrmScoreEntity.class)
                .eq(SrmScoreEntity::getRelationId, id).last(lock, "FOR UPDATE"));
    }

    /** 组装固定编码对应分数 -> 保留未评空值与明确的零分。 */
    private static Map<String, BigDecimal> values(SrmScoreEntity result) {
        // 使用含空值的有序映射，不将 null 转零。
        Map<String, BigDecimal> input = new LinkedHashMap<>();
        for (var line : result.getLines()) {
            // 唯一性由固定十项与规则共同验证。
            check(!input.containsKey(line.getCode()), "评分项目重复，请核对历史");
            input.put(line.getCode(), line.getScore());
        }
        return input;
    }

    /** 双中心按版本取值 -> 仅首次初始化等待双评，淘汰时两版本均已递增，不恢复六分。 */
    static boolean provisional(SrmScoreEntity result) {
        // 任一从未生效的中心均处于初始化期。
        return result.getDevVersion() == 0 || result.getSupplyVersion() == 0;
    }

    /** 固定十项建立初始行 -> 全部打上初始或淘汰值，旧分仍在历史中。 */
    static void reset(SrmScoreEntity result, boolean eliminated) {
        // 淘汰同时作废先前两方的人工结论。
        result.setDevManual(false);
        result.setSupplyManual(false);
        result.setDevVersion(eliminated ? result.getDevVersion() + 1 : 0);
        result.setSupplyVersion(eliminated ? result.getSupplyVersion() + 1 : 0);
        result.setDevRemark(null);
        result.setSupplyRemark(null);
        // 无已发布规则时仍需保存全部十项，不能将原始样本当作已生效规则。
        var lines = new ArrayList<SrmScoreLineBO>();
        for (var index : SrmScoreIndex.values()) {
            // 项目归属是规范固定编码的一部分。
            var line = new SrmScoreLineBO();
            line.setCode(index.name());
            line.setName(index.getDesc());
            line.setCenter(switch (index) {
                case ypjq, sjjg, pz, kfnl -> DEV.name();
                default -> SUPPLY.name();
            });
            line.setScore(eliminated ? BigDecimal.ZERO : INITIAL);
            lines.add(line);
        }
        result.setLines(lines);
    }

    /** 取活动规则项 -> 替换标准与权重，保留原评分与说明。 */
    private void standards(SrmScoreEntity result, SrmRuleVO rule) {
        // 无规则只保留录入事实，定级由规则服务解释原因。
        if (rule == null) return;
        var previous = result.getLines().stream().collect(Collectors.toMap(SrmScoreLineBO::getCode, Function.identity()));
        var next = new ArrayList<SrmScoreLineBO>();
        for (var definition : rule.getItems()) {
            // 重新绑定权重前必须能证明原分归属。
            var line = previous.remove(definition.getCode());
            check(line != null && line.getCenter().equals(definition.getCenter()), "规则项目与历史归属不符");
            line.setName(definition.getName());
            line.setDescription(definition.getDescription());
            line.setRequired(definition.getRequired());
            line.setWeight(definition.getWeight());
            next.add(line);
        }
        check(previous.isEmpty(), "历史项目未完整匹配");
        result.setLines(next);
    }

    /** 套用已校验规则 -> 结果条件写入 -> 历史同事务追加独立版本。 */
    private void persist(SrmScoreEntity result, SrmScoreEntity link, SrmRuleVO rule, SrmGradeVO grade, SrmScoreOperation operation) {
        // 生效版本和评分事实一起保存，历史不回刷。
        standards(result, rule);
        result.setRuleId(rule == null ? null : rule.getId());
        result.setDevScore(grade.getDevScore());
        result.setSupplyScore(grade.getSupplyScore());
        result.setDevCoverage(grade.getDevCoverage());
        result.setSupplyCoverage(grade.getSupplyCoverage());
        result.setTotalScore(grade.getTotalScore());
        result.setAutoGrade(grade.getAutoGrade());
        result.setEffectiveGrade(grade.getEffectiveGrade());
        result.setGradeReason(grade.getReason());
        result.setGradeSource(grade.getSource());
        result.setEffectiveTime(DateUtil.now());
        result.setUpdateTime(result.getEffectiveTime());
        result.setOperation(operation.name());
        if (operation != SrmScoreOperation.APPROVED) result.setApplicationId(null);
        // 只允许一个当前结果。写入冲突会使调用方整笔回滚。
        if (result.getId() == null) {
            result.setVersion(1);
            check(scores.insert(result) == 1, "评分初始化失败");
        } else {
            // 乐观条件确保在任何其他更新后不能覆盖。
            int expected = result.getVersion();
            result.setVersion(expected + 1);
            check(scores.update(result, Wrappers.lambdaUpdate(SrmScoreEntity.class)
                    .eq(SrmScoreEntity::getId, result.getId()).eq(SrmScoreEntity::getVersion, expected)) == 1,
                    "评分版本已变化，请重新加载");
        }
        // 记录本次发生时的供方及分类路径，审计字段交给统一填充逻辑。
        var record = BeanUtil.copy(result, SrmScoreHistoryEntity.class);
        record.setId(null);
        record.setCreateBy(null);
        record.setCreateTime(null);
        record.setUpdateBy(null);
        record.setUpdateTime(null);
        record.setArchiveId(link.getArchiveId());
        record.setArchiveName(link.getArchiveName());
        record.setCategoryId(link.getCategoryId());
        record.setCategoryName(link.getCategoryName());
        record.setPrimaryFlag(link.getPrimaryFlag());
        record.setCooperationState(link.getCooperationState());
        check(history.insert(record) == 1, "评分历史写入失败");
    }

    /** 按组合事件筛选 -> 先处理评分，后续评估再办理周期任务。 */
    @Order(10)
    @EventListener
    @Override
    public void relationChanged(RelationEvent event) {
        // 交接、切换主要和解除均不改变评分内容。
        var action = RelationAction.valueOf(event.action());
        if (action != RelationAction.ADD && action != RelationAction.RESTORE && action != RelationAction.STATE) return;
        var link = relation(event.relationId(), true);
        var result = current(event.relationId(), true);
        var operation = SrmScoreOperation.RECALCULATED;
        if (result == null) {
            // 首次建联时初始化，两边仍须真实评分。
            check(action == RelationAction.ADD, "缺失组合评分，请先核实来源");
            result = new SrmScoreEntity();
            result.setRelationId(event.relationId());
            reset(result, false);
            operation = SrmScoreOperation.INIT;
        }
        if (action == RelationAction.STATE && CooperationState.ELIMINATED.name().equals(event.currentState())) {
            // 两中心旧申请全部终止，只操作当前组合。
            reset(result, true);
            operation = SrmScoreOperation.ELIMINATED;
            for (var pending : pending(event.relationId(), true)) {
                // 额度、版本与归零在相同事务内变更。
                finish(pending, CANCELLED, "该组合已淘汰，终止评分");
            }
        }
        // 实时判级不能沿用原开票或旧规则。
        var rule = rules.match(link.getMainName());
        persist(result, link, rule, calculate(result, link, rule), operation);
    }

    /** 只传有效分项及可信开票状态 -> 按双方版本判定初始化。 */
    private SrmGradeVO calculate(SrmScoreEntity result, SrmScoreEntity link, SrmRuleVO rule) {
        // 组合异常优先级高于强制 E。
        return rules.calculate(rule, values(result), link.getInvoiceAbility(), provisional(result), link.getInvalidReason());
    }

    /** 公司规则试算或发布 -> 同一锁序核对所有有效组合 -> 最后一条成功后确认完整。 */
    @EventListener
    @Override
    public void regrade(SrmRegradeBO event) {
        // 任一失败由发布事务整体回滚。
        recompute(null, event);
        event.complete();
    }

    /** 财务状态已变更 -> 重算指定主档全部有效组合。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void regradeArchive(Long archiveId) {
        // 空主档不得误触发全量重算。
        check(archiveId != null, "缺少重算主档");
        recompute(archiveId, null);
    }

    /** 批量读取组合及当前值 -> 每个主类只选一次规则 -> 按需写入，统计按可见范围裁剪。 */
    private void recompute(Long archiveId, SrmRegradeBO event) {
        // 发布或开票生效需要取锁，试算不锁。
        boolean write = event == null || event.isPersist();
        var relations = scores.relations(null, archiveId, write);
        if (relations.isEmpty()) return;
        // 只缓存本事务命中的规则，包括未配置。
        Map<String, SrmRuleVO> matched = new HashMap<>();
        boolean visible = event != null && granted("srm:score:query") && fields.canView(RESOURCE, "effectiveGrade")
                && fields.canView(RESOURCE, "gradeReason") && fields.canView(RESOURCE, "relationId");
        boolean supplier = visible && archives.canReference(PartnerArchiveEnum.SUPPLIER);
        boolean factory = visible && archives.canReference(PartnerArchiveEnum.FACTORY);
        // 分块读取 JSON 行，避免大批组合生成超长 IN 子句。
        final int batchSize = 300;
        for (int start = 0; start < relations.size(); start += batchSize) {
            // 提交仍由外层财务或发布决定，批次不是独立事务。
            var batch = relations.subList(start, Math.min(start + batchSize, relations.size()));
            var records = scores.selectList(Wrappers.lambdaQuery(SrmScoreEntity.class)
                    .in(SrmScoreEntity::getRelationId, batch.stream().map(SrmScoreEntity::getRelationId).toList())
                    .orderByAsc(SrmScoreEntity::getRelationId).last(write, "FOR UPDATE")).stream()
                    .collect(Collectors.toMap(SrmScoreEntity::getRelationId, Function.identity()));
            for (var link : batch) {
                // 有效组合必须具备独立评分，不猜测历史缺分。
                var result = records.get(link.getRelationId());
                check(result != null, "有效组合缺失评分，重算已中止");
                var main = link.getMainName();
                if (!matched.containsKey(main)) {
                    // 试算时选择候选版本，其他情况沿用已发布规则。
                    matched.put(main, main == null ? null : rules.match(main, event == null ? null : event.getRule()));
                }
                var rule = matched.get(main);
                var next = calculate(result, link, rule);
                if (event != null) {
                    // 统计仅涵盖当前用户有权读的供方。
                    boolean permitted = Objects.equals(link.getArchiveType(), PartnerArchiveEnum.SUPPLIER_VALUE) ? supplier
                            : Objects.equals(link.getArchiveType(), PartnerArchiveEnum.FACTORY_VALUE) && factory;
                    // 只对实际命中候选规则的范围统计影响，重跑时仍显示全部有权组合。
                    boolean affected = event.getRule() == null || rule != null && event.getRule().getId().equals(rule.getId());
                    event.accept(link.getRelationId(), result.getEffectiveGrade(), next, permitted && affected);
                }
                if (write) persist(result, link, rule, next, SrmScoreOperation.RECALCULATED);
            }
        }
    }

    /** 当前组合在审记录 -> 按中心固定次序锁定。 */
    private List<SrmScoreApplicationEntity> pending(Long relationId, boolean lock) {
        // 由条件唯一索引限制同中心在审数量。
        return applications.selectList(Wrappers.lambdaQuery(SrmScoreApplicationEntity.class)
                .eq(SrmScoreApplicationEntity::getRelationId, relationId)
                .eq(SrmScoreApplicationEntity::getStatus, PENDING.name())
                .orderByAsc(SrmScoreApplicationEntity::getCenter).last(lock, "FOR UPDATE"));
    }

    /** 校验组合有效性、分项精度与在审占用 -> 只接收具备完整十项原分的迁移。 */
    private SrmScoreEntity importTarget(SrmScoreEntity link, Map<String, BigDecimal> input, boolean lock) {
        // 迁移入口另行校验独立免审权、批次与外部证据。
        fields.requireEdit(CREATE, "items");
        fields.requireEdit(CREATE, "score");
        requireSource(link);
        available(link);
        var result = current(link.getRelationId(), lock);
        check(result != null && result.getDevVersion() == 0 && result.getSupplyVersion() == 0
                && pending(link.getRelationId(), lock).isEmpty(), "不得覆盖历史人工评分、淘汰记录或在审记录");
        check(input != null && input.size() == SrmScoreIndex.values().length, "迁移需提供完整十项");
        for (var code : SrmScoreIndex.values()) {
            // 导入不经过普通 DTO，显式检查每个分项。
            var score = input.get(code.name());
            check(score != null && score.scale() <= 1 && score.signum() >= 0 && score.compareTo(BigDecimal.TEN) <= 0,
                    "迁移分项需为零至十分，最多一位小数");
        }
        return result;
    }

    /** 读取现状 -> 复核免审导入前提，不写入。 */
    @Override
    public void validateImport(Long relationId, Map<String, BigDecimal> input) {
        // 导入真正执行时会再次取锁复查。
        importTarget(relation(relationId, false), input, false);
    }

    /** 加锁重验 -> 保存证据与独立评分历史 -> 按最新规则判级。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void importApproved(Long relationId, Long batchId, String sourceId, Map<String, BigDecimal> input) {
        // 原始证据必须能在迁移批次定位。
        check(batchId != null && StringUtils.isNotBlank(sourceId), "缺少评分导入依据");
        var link = relation(relationId, true);
        var result = importTarget(link, input, true);
        result.getLines().forEach(line -> line.setScore(input.get(line.getCode())));
        result.setBatchId(batchId);
        result.setSourceId(sourceId);
        result.setDevManual(true);
        result.setSupplyManual(true);
        result.setDevVersion(1);
        result.setSupplyVersion(1);
        // 迁入事实不生成虚假申请单。
        var rule = rules.match(link.getMainName());
        RequestUtil.verifyCurrentSession();
        persist(result, link, rule, calculate(result, link, rule), SrmScoreOperation.IMPORTED);
        // 历史导入不补造申请，通知当前评估结清已证明的两个中心。
        publisher.publishEvent(new ScoreApproved(relationId, DEV.name(), null, result.getDevVersion()));
        publisher.publishEvent(new ScoreApproved(relationId, SUPPLY.name(), null, result.getSupplyVersion()));
    }

    /** 先过滤身份及组合状态 -> 表头授权过滤排序 -> 批量补实时路径和人员。 */
    @Override
    public PageResult<SrmScoreVO> queryPage(SrmScoreQueryDTO input) {
        // 业务表头白名单不接受自由排序。
        input.setSortItemList(null);
        var query = Wrappers.lambdaQuery(SrmScoreEntity.class);
        String base = "SELECT 1 FROM partner_srm_relation r JOIN partner_archive a ON a.id=r.archive_id AND a.deleted=0 "
                + "JOIN partner_srm_category c ON c.id=r.category_id WHERE r.enabled=1 AND r.id=partner_srm_score.relation_id AND "
                + sourceScope();
        query.exists(base);
        if (input.getRelationId() != null) {
            visible("relationId");
            query.eq(SrmScoreEntity::getRelationId, input.getRelationId());
        }
        if (input.getArchiveId() != null) {
            visible("archiveId");
            query.exists(base + " AND r.archive_id={0}", input.getArchiveId());
        }
        if (StringUtils.isNotBlank(input.getKeyword())) {
            visible("archiveName");
            query.exists(base + " AND LOCATE({0},a.name)>0", input.getKeyword());
        }
        if (StringUtils.isNotBlank(input.getCategoryName())) {
            visible("categoryName");
            query.exists(base + " AND LOCATE({0},CONCAT_WS(' / ',c.main_name,c.first_name,c.name))>0", input.getCategoryName());
        }
        if (input.getPrimaryFlag() != null) {
            visible("primaryFlag");
            query.exists(base + " AND r.primary_flag={0}", input.getPrimaryFlag());
        }
        if (input.getCooperationState() != null) {
            visible("cooperationState");
            query.exists(base + " AND r.cooperation_state={0}", input.getCooperationState());
        }
        if (input.getOwnerId() != null) {
            visible("ownerName");
            check(users.visibleNames(List.of(input.getOwnerId())).containsKey(input.getOwnerId()), "无权查看该人员");
            query.exists(base + " AND r.owner_id={0}", input.getOwnerId());
        }
        if (input.getEffectiveGrade() != null) {
            visible("effectiveGrade");
            query.eq(SrmScoreEntity::getEffectiveGrade, input.getEffectiveGrade());
        }
        if (input.getCenter() != null) {
            // 此筛选用于查未完成人工首评的中心，周期任务在评估模块查。
            boolean dev = DEV.name().equals(input.getCenter());
            visible(dev ? "devManual" : "supplyManual");
            query.eq(dev ? SrmScoreEntity::getDevManual : SrmScoreEntity::getSupplyManual, false);
        }
        // 标准表头同时复核查看权和字段白名单。
        Map<String, SFunction<SrmScoreEntity, ?>> columns = Map.of(
                "devScore", SrmScoreEntity::getDevScore, "supplyScore", SrmScoreEntity::getSupplyScore,
                "totalScore", SrmScoreEntity::getTotalScore, "effectiveGrade", SrmScoreEntity::getEffectiveGrade,
                "gradeSource", SrmScoreEntity::getGradeSource, "effectiveTime", SrmScoreEntity::getEffectiveTime);
        checkHeaders(input, columns);
        PageUtil.applyHeaders(input, query, columns).orderByDesc(SrmScoreEntity::getId);
        var page = scores.selectPage(PageUtil.convert2PageQuery(input), query);
        return PageUtil.convert2PageResult(page, views(page.getRecords()));
    }

    /** 按已取得的评分结果批量定位组合 -> 附加已授权中心、在审标记及姓名。 */
    private List<SrmScoreVO> views(List<SrmScoreEntity> results) {
        if (results.isEmpty()) return List.of();
        // 一次取完整页的组合和未结中心，避免展开逐行重读。
        var ids = results.stream().map(SrmScoreEntity::getRelationId).toList();
        var links = scores.relations(ids, null, false).stream()
                .collect(Collectors.toMap(SrmScoreEntity::getRelationId, Function.identity()));
        var names = users.visibleNames(links.values().stream().map(SrmScoreEntity::getOwnerId)
                .filter(Objects::nonNull).distinct().toList());
        var actor = RequestUtil.getRequestUserId();
        // 每页复用一次原始申请范围，指派的待办只影响查询，不开放评分申请。
        var scope = scopes.resolve(DataScopeTypeEnum.SRM_SCORE);
        // 本人部门具备建单权后才匹配授权中心。
        var allowed = granted("srm:score:submit") && fields.canEdit(CREATE, "score")
                && canApply(scope, RequestUtil.getRequestUser().getDepartmentId())
                ? Stream.of(DEV.name(), SUPPLY.name()).filter(center -> rules.canScore(center, actor)).toList()
                : List.<String>of();
        var busy = applications.selectList(applicationScope(scope, null).in(SrmScoreApplicationEntity::getRelationId, ids)
                .eq(SrmScoreApplicationEntity::getStatus, PENDING.name())).stream()
                .collect(Collectors.groupingBy(SrmScoreApplicationEntity::getRelationId,
                        Collectors.mapping(SrmScoreApplicationEntity::getCenter, Collectors.toList())));
        var output = new ArrayList<SrmScoreVO>();
        for (var result : results) {
            // 实时资料与生效时分值分开投影。
            var link = links.get(result.getRelationId());
            check(link != null, "组合已解除，请刷新列表");
            var view = BeanUtil.copy(result, SrmScoreVO.class);
            view.setArchiveId(link.getArchiveId());
            view.setArchiveName(link.getArchiveName());
            view.setCategoryId(link.getCategoryId());
            view.setCategoryName(link.getCategoryName());
            view.setPrimaryFlag(link.getPrimaryFlag());
            view.setCooperationState(link.getCooperationState());
            if (link.getOwnerId() != null) view.setOwnerName(names.get(link.getOwnerId()));
            view.setItems(BeanUtil.copyList(result.getLines(), SrmScoreItemVO.class));
            view.setAllowedCenters(blocked(link) || result.getRuleId() == null ? List.of() : allowed);
            if (fields.canView(RESOURCE, "center") && fields.canView(RESOURCE, "status")) {
                view.setPendingCenters(busy.getOrDefault(result.getRelationId(), List.of()));
            }
            output.add(view);
        }
        return output;
    }

    /** 读取当前组合 -> 来源授权校验后与分页共用投影。 */
    @Override
    public SrmScoreVO queryDetail(Long id) {
        // 单独访问也不可绕过来源检查。
        requireSource(relation(id, false));
        var result = current(id, false);
        check(result != null, "尚无评分结果");
        return views(List.of(result)).getFirst();
    }

    /** 按历史版本关联来源 -> 读取发生时路径、分项及定级依据，已解除组合可凭历史授权追查。 */
    @Override
    public List<SrmScoreVO> queryHistory(Long id) {
        // 历史不依赖当前组合启用状态。
        var rows = history.selectList(Wrappers.lambdaQuery(SrmScoreHistoryEntity.class)
                .eq(SrmScoreHistoryEntity::getRelationId, id)
                .exists("SELECT 1 FROM partner_archive a WHERE a.id=partner_srm_score_history.archive_id AND a.deleted=0 AND "
                        + sourceScope()).orderByDesc(SrmScoreHistoryEntity::getVersion));
        return rows.stream().map(row -> {
            // 不使用今天的规则回算历史。
            var view = BeanUtil.copy(row, SrmScoreVO.class);
            view.setItems(BeanUtil.copyList(row.getLines(), SrmScoreItemVO.class));
            return view;
        }).toList();
    }

    /**
     * 步骤一 -> 固定本地分类评分申请来源 -> 步骤二 -> 交给动态字段入口登记。
     * @return 当前服务独占的来源集合
     */
    @Override
    public Set<PageModule> referenceModules() {
        // 仅登记保存扩展值时使用的资源。
        return Set.of(PageModule.srmScore);
    }

    /**
     * 步骤一 -> 核对来源和评分查询权 -> 步骤二 -> 无键时仅核对供方身份授权，
     * 有键时按原申请范围、可见身份及待审批指派一次查询 -> 步骤三 -> 只返回申请主键。
     *
     * @param module 已注册的分类评分来源
     * @param ids 已校验的本地申请主键，不能使用组合、结果或明细键
     * @return 当前可见的申请主键子集
     * @throws BusinessException 来源错误、身份缺失或无权读取任何供方档案时拒绝
     */
    @Override
    @Transactional(readOnly = true)
    public List<Long> referenceIds(PageModule module, List<Long> ids) {
        // 额外复核业务操作，禁止用其他来源的同号记录取得评分资料。
        check(module == PageModule.srmScore && RequestUtil.getRequestUserId() != null
                && granted("srm:score:query"), "无权引用分类评分申请");
        // 只记录本批规模，不记录申请、供方或分值。
        log.info("分类评分 - 核对引用范围, count: {}", ids.size());
        if (ids.isEmpty()) {
            // 即使只显示列名也沿用原供方字段及开放应用授权，无需查询任何申请。
            sourceScope();
            return List.of();
        }
        // 复用列表的非重放范围，历史审批人不会因曾经受派而永久获得读取权。
        var query = applicationScope().select(SrmScoreApplicationEntity::getId)
                .in(SrmScoreApplicationEntity::getId, ids).orderByDesc(SrmScoreApplicationEntity::getId);
        // 扩展值由统一入口裁剪，仅传递本地申请表实际命中的主键。
        return applications.selectList(query).stream().map(SrmScoreApplicationEntity::getId).toList();
    }

    /** 业务档案权限 -> 申请部门或创建人范围与本人指派节点取并集。 */
    private LambdaQueryWrapper<SrmScoreApplicationEntity> applicationScope() {
        // 普通申请查询取当前身份的业务范围。
        return applicationScope(scopes.resolve(DataScopeTypeEnum.SRM_SCORE), null);
    }

    /** 按供方主体过滤 -> 合并当前身份的申请范围和仍有效的指派审批。 */
    private LambdaQueryWrapper<SrmScoreApplicationEntity> applicationScope(ResolvedDataScope scope, SrmScoreStatus replay) {
        // 所有明细继承申请范围。额外指派只向仍有审批操作的人开放。
        var query = Wrappers.lambdaQuery(SrmScoreApplicationEntity.class)
                .exists("SELECT 1 FROM partner_archive a WHERE a.id=partner_srm_score_application.archive_id "
                        + "AND a.deleted=0 AND " + sourceScope());
        return query.and(group -> {
            // 缺省拒绝，避免空范围误放行。
            group.apply("1=0");
            switch (scope.kind()) {
                case ALL -> group.or().apply("1=1");
                case SELF -> group.or().eq(SrmScoreApplicationEntity::getCreateBy, scope.userId());
                case DEPARTMENTS, SELF_OR_DEPARTMENTS -> {
                    if (scope.departmentIds() != null && !scope.departmentIds().isEmpty()) {
                        group.or().in(SrmScoreApplicationEntity::getDepartmentId, scope.departmentIds());
                    }
                    if (scope.kind().name().equals("SELF_OR_DEPARTMENTS")) {
                        group.or().eq(SrmScoreApplicationEntity::getCreateBy, scope.userId());
                    }
                }
                case NONE -> { }
            }
            if (granted("srm:score:approve")) {
                // 只有审批写入口能核验本人同结果重放，列表及详情只额外包含未结任务。
                includeApproval(group, scope.userId(), replay);
            }
        });
    }

    /** 合并当前受派节点 -> 仅审批重放时匹配本人已办结的同一结论，撤回和淘汰不属于本人审批。 */
    static void includeApproval(LambdaQueryWrapper<SrmScoreApplicationEntity> group, Long actor, SrmScoreStatus replay) {
        // 历史保留审批人用于审计，不能以此永久取得跨部门查看权。
        group.or().eq(SrmScoreApplicationEntity::getApproverId, actor)
                .eq(SrmScoreApplicationEntity::getStatus, PENDING.name());
        if (replay == APPROVED || replay == REJECTED || replay == RETURNED) {
            // 由调用方限定单据主键，处理人和申请中指定的审批人必须同时为本人。
            group.or().eq(SrmScoreApplicationEntity::getApproverId, actor)
                    .eq(SrmScoreApplicationEntity::getDecisionBy, actor)
                    .eq(SrmScoreApplicationEntity::getStatus, replay.name());
        }
    }

    /** 预先收敛申请范围和扩展条件 -> 分页 -> 批量解析授权姓名。 */
    @Override
    public PageResult<SrmScoreApplicationVO> queryApplications(SrmScoreQueryDTO input) {
        // 明细只在抽屉加载，列表只附主表扩展。
        input.setSortItemList(null);
        var query = design.restrict(applicationScope(), RESOURCE, input.getExtensionFilter());
        if (input.getArchiveId() != null) {
            visible("archiveId");
            query.eq(SrmScoreApplicationEntity::getArchiveId, input.getArchiveId());
        }
        if (input.getRelationId() != null) {
            visible("relationId");
            query.eq(SrmScoreApplicationEntity::getRelationId, input.getRelationId());
        }
        if (input.getCenter() != null) {
            visible("center");
            query.eq(SrmScoreApplicationEntity::getCenter, input.getCenter());
        }
        if (input.getStatus() != null) {
            visible("status");
            query.eq(SrmScoreApplicationEntity::getStatus, input.getStatus());
        }
        if (Boolean.TRUE.equals(input.getMine())) {
            query.eq(SrmScoreApplicationEntity::getApproverId, RequestUtil.getRequestUserId());
        }
        // 白名单仅包含实际持久化的申请表字段。
        Map<String, SFunction<SrmScoreApplicationEntity, ?>> columns = Map.of(
                "applicationNo", SrmScoreApplicationEntity::getApplicationNo, "center", SrmScoreApplicationEntity::getCenter,
                "status", SrmScoreApplicationEntity::getStatus, "createTime", SrmScoreApplicationEntity::getCreateTime,
                "decisionTime", SrmScoreApplicationEntity::getDecisionTime);
        checkHeaders(input, columns);
        PageUtil.applyHeaders(input, query, columns).orderByDesc(SrmScoreApplicationEntity::getId);
        var page = applications.selectPage(PageUtil.convert2PageQuery(input), query);
        var output = applicationViews(page.getRecords());
        design.fill(RESOURCE, output);
        return PageUtil.convert2PageResult(page, output);
    }

    /** 复用查询模型时按实际入口验证 -> 避免将另一个入口的表头解析为未知列。 */
    private void checkHeaders(SrmScoreQueryDTO input, Map<String, ?> columns) {
        // PageUtil 二次验证字段可见性和排序方向。
        if (input.getHeaderSort() != null) {
            check(input.getHeaderSort().getField() != null && columns.containsKey(input.getHeaderSort().getField()), "当前表头不支持排序");
        }
        if (input.getHeaderFilters() != null) {
            check(input.getHeaderFilters().stream().allMatch(filter -> filter != null && filter.getField() != null
                    && columns.containsKey(filter.getField())), "当前表头不支持筛选");
        }
    }

    /**
     * 核验节点归属 -> 申请人与审批人不同时只允许指定人办理，同人时还必须是本人开发演练。
     * @param row 持久化申请或试算生成的同结构申请
     * @param actor 当前实际操作者
     * @param trial 服务端核验的开发管理员演练资格
     * @return 仅允许本人办理指派给自己的节点，具体操作权和当前路由由调用方另行核验
     */
    static boolean assigned(SrmScoreApplicationEntity row, Long actor, boolean trial) {
        // 即使开启演练也不能代替他人处理其受派节点。
        return actor.equals(row.getApproverId()) && (!actor.equals(row.getCreateBy()) || trial);
    }

    /** 申请投影 -> 按员工范围批量回填姓名，前端按钮仅做提示。 */
    private List<SrmScoreApplicationVO> applicationViews(List<SrmScoreApplicationEntity> rows) {
        // 真实审批与撤回仍需在写入时锁定复查。
        var names = users.visibleNames(rows.stream().flatMap(row -> Stream.of(row.getCreateBy(), row.getApproverId()))
                .filter(Objects::nonNull).distinct().toList());
        var actor = RequestUtil.getRequestUserId();
        // 按请求取一次演练资格，避免批量读取每份申请时重复查角色。
        boolean trial = rules.adminTrial();
        return rows.stream().map(row -> {
            // 只提供获准姓名，不回传人员主键。
            var view = BeanUtil.copy(row, SrmScoreApplicationVO.class);
            view.setApplicantName(names.get(row.getCreateBy()));
            view.setApproverName(names.get(row.getApproverId()));
            boolean pending = PENDING.name().equals(row.getStatus());
            // 列表与详情使用同一节点身份约束，演练资格失效立即隐藏自审入口。
            view.setCanApprove(pending && assigned(row, actor, trial) && granted("srm:score:approve"));
            view.setCanWithdraw(pending && actor.equals(row.getCreateBy()) && granted("srm:score:withdraw"));
            return view;
        }).toList();
    }

    /** 核对停用或异常 -> 暂停淘汰及主档异常禁止提交或批准。 */
    private static boolean blocked(SrmScoreEntity link) {
        // 开票待核实仅影响等级，不抹除或阻止真实分项采集。
        return link.getInvalidReason() != null || CooperationState.PAUSED.name().equals(link.getCooperationState())
                || CooperationState.ELIMINATED.name().equals(link.getCooperationState());
    }

    /** 读取当前限制 -> 直接拒绝异常组合评分。 */
    private static void available(SrmScoreEntity link) {
        // 操作授权不能覆盖业务状态。
        check(!blocked(link), "组合暂停、淘汰或资料异常，无法评分");
    }

    /** 取当前中心版本 -> 按授权中心映射，禁止客户端指定目标列。 */
    static int version(SrmScoreEntity result, boolean dev) {
        return dev ? result.getDevVersion() : result.getSupplyVersion();
    }

    /** 对照本中心全部项目 -> 校验未验证项、说明、重复编码和越界提交 -> 输出按规则顺序的行。 */
    static List<SrmScoreItemVO> compare(SrmScoreEntity result, SrmScoreAddDTO input, boolean manual) {
        // 使用输入编码匹配服务端固定项目，顺序不参与授权。
        Map<String, SrmScoreItemAddDTO> incoming = new HashMap<>();
        for (var row : input.getItems()) {
            check(incoming.put(row.getCode(), row) == null, "不能重复提交评分项");
        }
        var output = new ArrayList<SrmScoreItemVO>();
        for (var existing : result.getLines()) {
            // 另一中心分项绝不接收客户端数据。
            if (!input.getCenter().equals(existing.getCenter())) continue;
            var supplied = incoming.remove(existing.getCode());
            check(supplied != null, "请提交本中心完整项目，未验证项留空");
            var value = supplied.getScore();
            check(value != null || !Boolean.TRUE.equals(existing.getRequired()), "必评项目不能留空");
            var old = existing.getScore();
            boolean changed = old == null ? value != null : value == null || old.compareTo(value) != 0;
            check(!manual || !changed || StringUtils.isNotBlank(supplied.getReason()), "变更分值须逐项填写说明");
            // 申请项固化申请时规则，原值无法由调用者覆盖。
            var item = BeanUtil.copy(existing, SrmScoreItemVO.class);
            item.setOldScore(old);
            item.setScore(value);
            item.setReason(supplied.getReason());
            item.setRowExtensions(supplied.getRowExtensions());
            output.add(item);
        }
        check(incoming.isEmpty() && !output.isEmpty(), "包含未授权中心或未知项目");
        return output;
    }

    /** 用最新对方分项与本单拟改值试算 -> 无效或缺项不计入分母。 */
    private SrmGradeVO estimate(SrmScoreEntity result, SrmScoreEntity link, SrmRuleVO rule, List<SrmScoreItemVO> details) {
        // 试算不修改当前结果，已审批后才决定是否替换初始化等级。
        var input = values(result);
        details.forEach(item -> input.put(item.getCode(), item.getScore()));
        return rules.calculate(rule, input, link.getInvoiceAbility(), false, link.getInvalidReason());
    }

    /** 核对申请人所属部门 -> 本人或授权部门可建单，其余范围拒绝。 */
    static boolean canApply(ResolvedDataScope scope, Long department) {
        // 新单的创建人始终为本人，纯部门授权必须覆盖本次归属部门。
        return department != null && department > 0 && switch (scope.kind()) {
            case ALL, SELF_OR_DEPARTMENTS -> true;
            case SELF -> scope.departmentId() == null || scope.departmentId().equals(department);
            case DEPARTMENTS -> scope.departmentIds().contains(department);
            default -> false;
        };
    }

    /** 核对申请范围、当前版本、实际组织和评分输入 -> 预览不落库，送审原子保存主从及动态字段。 */
    private SrmScoreApplicationVO submit(SrmScoreAddDTO input, boolean write) {
        // 预览和送审都只使用当前有效身份，禁止凭审批任务或中心配置越范围新增。
        var department = RequestUtil.getRequestUser().getDepartmentId();
        if (!canApply(scopes.resolve(DataScopeTypeEnum.SRM_SCORE), department)) {
            log.error("分类评分 - 申请超出数据范围, department: {}", department);
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "无本人部门的评分申请权限");
        }
        // 申请始终以组合为锁定主体，公共审批接口不接受结论字段。
        var link = relation(input.getRelationId(), write);
        requireSource(link);
        available(link);
        for (var key : List.of("items", "score", "center", "relationId")) fields.requireEdit(CREATE, key);
        // 明细嵌套输入不依赖根 DTO 的自动裁剪。
        if (input.getItems().stream().anyMatch(item -> item.getReason() != null)) fields.requireEdit(CREATE, "reason");
        if (input.getRemark() != null) fields.requireEdit(CREATE, "remark");
        for (var key : List.of("items", "code", "score", "center", "ruleId")) visible(key);
        var result = current(input.getRelationId(), write);
        check(result != null && input.getVersion().equals(result.getVersion()), "当前评分已变更，请刷新重试");
        var rule = rules.match(link.getMainName());
        check(rule != null && input.getRuleId().equals(result.getRuleId()) && input.getRuleId().equals(rule.getId()),
                "评分规则未发布或发生变更，请重新打开");
        check(pending(input.getRelationId(), write).stream().noneMatch(row -> row.getCenter().equals(input.getCenter())),
                "该中心已有在审申请");
        // 只以登录身份和申请中心进入对应评分分支，前台不能指定审批人。
        var actor = RequestUtil.getRequestUserId();
        // 中心指定人员失效时禁止改走申请人所在部门，开发管理员本人演练由规则服务指派本人。
        var approver = rules.approver(input.getCenter(), actor);
        // 非演练即使误配了本人也不得发起自审。
        check(approver != null && (!actor.equals(approver) || rules.adminTrial()), "本中心指定审批人无效或与申请人相同");
        var departmentName = scores.departmentName(department);
        check(departmentName != null, "申请人所属部门无效");
        boolean dev = DEV.name().equals(input.getCenter());
        boolean manual = dev ? result.getDevManual() : result.getSupplyManual();
        standards(result, rule);
        var details = compare(result, input, manual);
        var grade = estimate(result, link, rule, details);
        check((dev ? grade.getDevScore() : grade.getSupplyScore()) != null, "请核对必填项和已评权重下限");
        // 保留初次预估以及两个中心的来源版本，审批时不修改这组依据。
        var row = new SrmScoreApplicationEntity();
        row.setRelationId(input.getRelationId());
        row.setArchiveId(link.getArchiveId());
        row.setArchiveName(link.getArchiveName());
        row.setCategoryName(link.getCategoryName());
        row.setRuleId(rule.getId());
        row.setCenter(input.getCenter());
        row.setApplicationType((manual ? SrmScoreKind.REVIEW : SrmScoreKind.FIRST).name());
        row.setCenterVersion(version(result, dev));
        row.setOtherVersion(version(result, !dev));
        row.setScoreVersion(result.getVersion());
        row.setDepartmentId(department);
        row.setDepartmentName(departmentName);
        row.setCreateBy(actor);
        row.setCreateTime(DateUtil.now());
        row.setApproverId(approver);
        row.setStatus(PENDING.name());
        row.setRemark(input.getRemark());
        row.setDevScore(grade.getDevScore());
        row.setSupplyScore(grade.getSupplyScore());
        row.setTotalScore(grade.getTotalScore());
        row.setEffectiveGrade(grade.getEffectiveGrade());
        row.setVersion(1);
        if (write) {
            // 普通预览不消耗单号，提交前再复核会话及公司规则。
            RequestUtil.verifyCurrentSession();
            row.setApplicationNo(numbers.generateOrderNo(BizOrderTypeEnum.SRM_SCORE));
            design.validateRequired(RESOURCE, row, null);
            check(applications.insert(row) == 1, "申请保存失败");
            design.save(RESOURCE, row.getId(), input.getExtensions(), true);
            for (var detail : details) {
                // 分项 ID 均由数据库映射层分配，忽略外部行键。
                var item = BeanUtil.copy(detail, SrmScoreItemEntity.class);
                item.setApplicationId(row.getId());
                check(items.insert(item) == 1, "评分明细保存失败");
                detail.setId(item.getId());
            }
            design.saveRows(RESOURCE, row.getId(), "items", details, Collections.nCopies(details.size(), null),
                    details.stream().map(SrmScoreItemVO::getId).toList(), true);
        }
        // 名称沿用人员范围与姓名权裁剪。
        var response = applicationViews(List.of(row)).getFirst();
        response.setItems(details);
        return response;
    }

    /** 校验提交数据 -> 只显示试算，不生成申请单。 */
    @Override
    public SrmScoreApplicationVO previewApplication(SrmScoreAddDTO input) {
        // 与送审共用业务前置条件。
        return submit(input, false);
    }

    /** 锁本组合 -> 重新试算 -> 落申请及独立分项，失败全部撤销。 */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.SRM_SCORE_VALUE, action = DataChangeLogActionEnum.INSERT,
            targetDataId = "#result", operation = "发起分类评分申请")
    public String createApplication(SrmScoreAddDTO input) {
        // 防重由组合锁、在审唯一索引及来源版本共同负责。
        log.info("分类评分 - 发起评分, relationId: {}", input.getRelationId());
        return submit(input, true).getId().toString();
    }

    /** 先按本人指派和部门范围查申请 -> 事务内可复查主表锁。 */
    private SrmScoreApplicationEntity find(Long id, boolean lock, SrmScoreStatus replay) {
        // 应用和管理页面都不能越权读取明细。
        var query = applicationScope(scopes.resolve(DataScopeTypeEnum.SRM_SCORE), replay);
        // 只按当前主键查询，写入前重读并锁定状态。
        var row = applications.selectOne(query.eq(SrmScoreApplicationEntity::getId, id).last(lock, "FOR UPDATE"));
        check(row != null, "记录不存在或不可访问");
        return row;
    }

    /** 仅在父申请授权已通过时读取 -> 申请明细与其他中心完全隔离。 */
    private List<SrmScoreItemVO> details(Long id) {
        // 真实主键也是动态字段行键。
        return BeanUtil.copyList(items.selectList(Wrappers.lambdaQuery(SrmScoreItemEntity.class)
                .eq(SrmScoreItemEntity::getApplicationId, id).orderByAsc(SrmScoreItemEntity::getId)), SrmScoreItemVO.class);
    }

    /**
     * 仅按当前路由缩小在审申请的可办范围。
     * 核对受派资格与当前审批人 -> 退回、驳回要求意见可写 -> 批准另外核对组合资格。
     * 路由失效时关闭这三项操作，撤回与改派仍由各自的条件控制。
     *
     * @param view 已按待审状态、实际指派及审批权限投影的申请
     * @param link 当前供货组合
     * @param assignedId 申请上保存的审批人
     * @param currentId 依照当前配置得到的审批人，路由失效时为空
     * @param opinionWritable 当前账号可填写办理意见
     */
    static void restrictDecision(SrmScoreApplicationVO view, SrmScoreEntity link, Long assignedId, Long currentId, boolean opinionWritable) {
        // 原节点与当前路由均须有效，不能因有权查看申请或撤回就获得审批操作。
        boolean routed = Boolean.TRUE.equals(view.getCanApprove()) && currentId != null && currentId.equals(assignedId);
        // 退回及驳回仅终结本次申请，不更新分值和等级。
        view.setCanReturnOrReject(routed && opinionWritable);
        // 批准会改变评分，沿用原有组合停用、暂停、淘汰和档案异常限制。
        view.setCanApprove(routed && !blocked(link));
    }

    /**
     * 查询评分申请及当前节点的处理能力。
     * 校验记录范围并读取明细 -> 已结案只返回历史 -> 在审单补充试算、复核审批路由和各项操作权后返回。
     *
     * @param id 评分申请主键
     * @return 已按原审核、撤回和改派授权分别核对的申请详情
     * @throws BusinessException 记录不可见或供货组合不存在时拒绝读取
     */
    @Override
    public SrmScoreApplicationVO queryApplication(Long id) {
        // 仅记录申请主键，避免把分项和办理意见写入日志。
        log.info("分类评分 - 查看评分申请, id: {}", id);
        // 先应用记录范围，再按当前身份生成节点的基本操作权。
        var row = find(id, false, null);
        var view = applicationViews(List.of(row)).getFirst();
        // 申请主表和明细分别使用原有动态字段权限。
        design.fill(RESOURCE, List.of(view));
        var lines = details(id);
        design.fillRows(RESOURCE, id, "items", lines, SrmScoreItemVO::getId);
        view.setItems(lines);
        // 已结案的申请保留历史试算，不再参与审批。
        if (PENDING.name().equals(row.getStatus())) {
            // 另一中心变化需明确告知审批人，旧版本确认不得通过。
            var link = relation(row.getRelationId(), false);
            var result = current(row.getRelationId(), false);
            var rule = rules.match(link.getMainName());
            var estimate = estimate(result, link, rule, lines);
            view.setCurrentDevScore(estimate.getDevScore());
            view.setCurrentSupplyScore(estimate.getSupplyScore());
            view.setCurrentTotalScore(estimate.getTotalScore());
            view.setCurrentGrade(estimate.getEffectiveGrade());
            view.setCurrentOtherVersion(version(result, !DEV.name().equals(row.getCenter())));
            view.setCurrentVersion(result.getVersion());
            view.setNeedConfirm(!row.getScoreVersion().equals(result.getVersion()));
            // 使用与审批写入相同的当前路由，不沿用离职人员或已失效的自审指派。
            var next = rules.currentApprover(row.getCenter(), row.getCreateBy());
            // 退回和驳回复用审批操作权及意见字段，只有批准要求组合仍可生效。
            restrictDecision(view, link, row.getApproverId(), next, fields.canEdit(RESOURCE, "opinion"));
            // 改派仍需独立权限和接管主管资格。
            var actor = RequestUtil.getRequestUserId();
            view.setCanReassign(granted("srm:score:reassign") && reroutable(row, actor, next) && rules.isSuccessor(actor));
        }
        return view;
    }

    /** 核对来源版本 -> 条件终结审批，写入操作者、处理意见和时间。 */
    private void finish(SrmScoreApplicationEntity row, SrmScoreStatus status, String opinion) {
        // 只有本人、已指派审批人或本组合淘汰事务才可改变申请。
        var update = Wrappers.lambdaUpdate(SrmScoreApplicationEntity.class)
                .eq(SrmScoreApplicationEntity::getId, row.getId())
                .eq(SrmScoreApplicationEntity::getRelationId, row.getRelationId())
                .eq(SrmScoreApplicationEntity::getVersion, row.getVersion())
                .eq(SrmScoreApplicationEntity::getStatus, PENDING.name())
                .set(SrmScoreApplicationEntity::getVersion, row.getVersion() + 1)
                .set(SrmScoreApplicationEntity::getStatus, status.name())
                .set(SrmScoreApplicationEntity::getDecisionTime, DateUtil.now())
                .set(SrmScoreApplicationEntity::getDecisionBy, RequestUtil.getRequestUserId())
                .set(SrmScoreApplicationEntity::getOpinion, opinion)
                .set(SrmScoreApplicationEntity::getUpdateBy, RequestUtil.getRequestUserId())
                .set(SrmScoreApplicationEntity::getUpdateTime, DateUtil.now());
        if (status == WITHDRAWN) {
            update.eq(SrmScoreApplicationEntity::getCreateBy, RequestUtil.getRequestUserId());
        } else if (status != CANCELLED) {
            update.eq(SrmScoreApplicationEntity::getApproverId, RequestUtil.getRequestUserId());
        }
        check(applications.update(null, update) == 1, "评分申请已处理，请刷新");
    }

    /** 判断本中心原版本和规则是否仍匹配 -> 另一中心变化留给最新试算确认。 */
    static boolean stale(SrmScoreApplicationEntity row, SrmScoreEntity result, SrmRuleVO rule) {
        // 当前规则与生效版本都必须等于原单版本。
        return rule == null || !row.getRuleId().equals(rule.getId()) || !row.getRuleId().equals(result.getRuleId())
                || row.getCenterVersion() != version(result, DEV.name().equals(row.getCenter()));
    }

    /** 检查申请项归属 -> 只替换一个中心 -> 另一中心原值、备注和版本不变。 */
    static void apply(SrmScoreEntity result, SrmScoreApplicationEntity row, List<SrmScoreItemVO> changes) {
        // 从已持久化申请明细读取，审批人不能直接输入新分。
        var index = changes.stream().collect(Collectors.toMap(SrmScoreItemVO::getCode, Function.identity()));
        for (var line : result.getLines()) {
            if (!row.getCenter().equals(line.getCenter())) continue;
            var incoming = index.remove(line.getCode());
            check(incoming != null && row.getCenter().equals(incoming.getCenter()), "申请明细与中心不匹配");
            line.setOldScore(line.getScore());
            line.setScore(incoming.getScore());
            line.setReason(incoming.getReason());
        }
        check(index.isEmpty() && !changes.isEmpty(), "申请明细异常");
        // 一次生效只推进获批中心版本。
        if (DEV.name().equals(row.getCenter())) {
            result.setDevVersion(result.getDevVersion() + 1);
            // 未附新评价（包括无备注填写权）沿用原有评价。
            if (row.getRemark() != null) result.setDevRemark(row.getRemark());
            result.setDevManual(true);
        } else {
            result.setSupplyVersion(result.getSupplyVersion() + 1);
            // 另一中心或未提交的备注不允许被空值覆盖。
            if (row.getRemark() != null) result.setSupplyRemark(row.getRemark());
            result.setSupplyManual(true);
        }
        result.setApplicationId(row.getId());
    }

    /** 先锁组合再锁申请 -> 核验中心指定人或本人演练 -> 本中心失效退回，对方变化要求确认 -> 生效或无副作用结案。 */
    private String decide(SrmScoreUpdateDTO input, SrmScoreStatus target) {
        // 先查有权记录确定组合，锁序与淘汰保持一致。
        var before = find(input.getId(), false, target);
        var link = relation(before.getRelationId(), true);
        var row = find(input.getId(), true, target);
        var actor = RequestUtil.getRequestUserId();
        boolean withdraw = target == WITHDRAWN;
        fields.requireEdit(RESOURCE, "opinion");
        // 演练只放行自己的审批节点，撤回必须由原申请人发起。
        check(withdraw ? actor.equals(row.getCreateBy()) : assigned(row, actor, rules.adminTrial()), "只能办理本人节点");
        // 撤回无需依赖已失效的组织配置，审批必须重新核对当前路由。
        if (!withdraw) {
            check(actor.equals(rules.approver(row.getCenter(), row.getCreateBy())), "审批路由已变化，请重新发起");
        }
        RequestUtil.verifyCurrentSession();
        if (!PENDING.name().equals(row.getStatus())) {
            // 同一审批结果重放不生成新的事件与历史。
            check(target.name().equals(row.getStatus()) && actor.equals(row.getDecisionBy()), "该申请已经结案");
            return row.getStatus();
        }
        check(input.getVersion().equals(row.getVersion()), "申请版本已变化");
        if (target != APPROVED) {
            finish(row, target, input.getOpinion());
            return target.name();
        }
        // 审批必须能看见双方试算和真实申请项。
        for (var key : List.of("items", "code", "score", "oldScore", "devScore", "supplyScore", "totalScore",
                "effectiveGrade", "ruleId", "center")) visible(key);
        available(link);
        var result = current(row.getRelationId(), true);
        var rule = rules.match(link.getMainName());
        if (stale(row, result, rule)) {
            // 本中心来源或规则变化不得通过二次确认绕过。
            finish(row, RETURNED, "本中心原值或评分规则已变更，请重新提交");
            return RETURNED.name();
        }
        check(result.getVersion().equals(input.getConfirmVersion()), "当前试算已变化，请刷新申请并确认最新结果");
        // 准备本中心改分，按最新对方版本重算，生效和评估事件均由当前事务保护。
        apply(result, row, details(row.getId()));
        var grade = calculate(result, link, rule);
        check((DEV.name().equals(row.getCenter()) ? grade.getDevScore() : grade.getSupplyScore()) != null,
                "申请分项不符合当前规则");
        RequestUtil.verifyCurrentSession();
        finish(row, APPROVED, input.getOpinion());
        persist(result, link, rule, grade, SrmScoreOperation.APPROVED);
        publisher.publishEvent(new ScoreApproved(row.getRelationId(), row.getCenter(), row.getId(),
                version(result, DEV.name().equals(row.getCenter()))));
        return APPROVED.name();
    }

    /** 只允许三个审批动作 -> 审批归属与数据版本在同一事务中核验。 */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.SRM_SCORE_VALUE, action = DataChangeLogActionEnum.UPDATE,
            targetDataId = "#args[0].id", operation = "办理评分审批")
    public String executeApproval(SrmScoreUpdateDTO input) {
        // 退回和驳回不影响当前结果。
        log.info("分类评分 - 审批, id: {}", input.getId());
        check(input.getDecision() != null, "请选择审批结果");
        return decide(input, SrmScoreStatus.valueOf(input.getDecision()));
    }

    /** 申请人发起撤回 -> 仅终止本单，不改变生效等级。 */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.SRM_SCORE_VALUE, action = DataChangeLogActionEnum.UPDATE,
            targetDataId = "#args[0].id", operation = "撤回评分申请")
    public String withdrawApplication(SrmScoreUpdateDTO input) {
        // 撤回入口固定动作，不从输入反射审批状态。
        return decide(input, WITHDRAWN);
    }

    /** 检查失效节点 -> 阻止自审、申请人改派本人单据及沿用原节点。 */
    static boolean reroutable(SrmScoreApplicationEntity row, Long actor, Long next) {
        // 演练由本人办理或撤回，不能把演练单改派给实际中心审批人。
        return PENDING.name().equals(row.getStatus()) && !Objects.equals(row.getCreateBy(), row.getApproverId())
                && next != null && !next.equals(row.getApproverId())
                && !next.equals(row.getCreateBy()) && !actor.equals(row.getCreateBy());
    }

    /** 锁定原节点 -> 重新解析接管权限和中心指定人 -> 条件改派并留存不可覆盖的依据。 */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.SRM_SCORE_VALUE, action = DataChangeLogActionEnum.UPDATE,
            targetDataId = "#args[0].id", operation = "改派失效评分审批节点")
    public void reassignApplication(SrmScoreUpdateDTO input) {
        // 仅使用原申请部门、创建人范围，不从主管身份派生全公司访问权。
        var before = find(input.getId(), false, null);
        relation(before.getRelationId(), true);
        var row = find(input.getId(), true, null);
        var actor = RequestUtil.getRequestUserId();
        fields.requireEdit(RESOURCE, "opinion");
        check(granted("srm:score:reassign") && rules.isSuccessor(actor), "仅已授权的接管主管可以改派");
        check(input.getVersion().equals(row.getVersion()), "评分申请已更新，请刷新");
        // 没有新的中心指定人时拒绝跳过该节点。
        var next = rules.currentApprover(row.getCenter(), row.getCreateBy());
        check(reroutable(row, actor, next), "当前节点仍有效、中心指定审批人无效或存在自审");
        var change = new SrmScoreAssignmentEntity();
        change.setApplicationId(row.getId());
        change.setPreviousApproverId(row.getApproverId());
        change.setApproverId(next);
        change.setOpinion(input.getOpinion());
        change.setVersion(row.getVersion() + 1);
        RequestUtil.verifyCurrentSession();
        // 改派不改变申请结论，旧版本审批不能覆盖新路由。
        check(applications.update(null, Wrappers.lambdaUpdate(SrmScoreApplicationEntity.class)
                .eq(SrmScoreApplicationEntity::getId, row.getId())
                .eq(SrmScoreApplicationEntity::getStatus, PENDING.name())
                .eq(SrmScoreApplicationEntity::getApproverId, row.getApproverId())
                .eq(SrmScoreApplicationEntity::getVersion, row.getVersion())
                .set(SrmScoreApplicationEntity::getApproverId, next)
                .set(SrmScoreApplicationEntity::getVersion, change.getVersion())
                .set(SrmScoreApplicationEntity::getUpdateBy, actor)
                .set(SrmScoreApplicationEntity::getUpdateTime, DateUtil.now())) == 1, "审批节点已变更");
        check(assignments.insert(change) == 1, "评分改派依据保存失败");
    }

    /** 校验业务标识 -> 限定到评分申请。 */
    @Override
    public boolean supports(int businessType) {
        return businessType == DataChangeLogBusinessTypeEnum.SRM_SCORE_VALUE;
    }

    /** 以可信目标定位申请 -> 交由系统审计裁剪，评分分项留在独立版本中。 */
    @Override
    public Object snapshot(Long targetDataId) {
        // 不触发业务动作或二次重算。
        return applications.selectById(targetDataId);
    }
}
