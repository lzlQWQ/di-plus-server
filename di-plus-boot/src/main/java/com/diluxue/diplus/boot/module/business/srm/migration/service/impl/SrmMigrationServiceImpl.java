package com.diluxue.diplus.boot.module.business.srm.migration.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.JsonUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.material.item.service.MaterialItemService;
import com.diluxue.diplus.boot.module.business.partner.account.domain.entity.PartnerAccountEntity;
import com.diluxue.diplus.boot.module.business.partner.account.service.PartnerAccountService;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.srm.directory.dao.SrmDirectoryNodeDao;
import com.diluxue.diplus.boot.module.business.srm.directory.domain.entity.SrmDirectoryEntity;
import com.diluxue.diplus.boot.module.business.srm.directory.domain.entity.SrmDirectoryNodeEntity;
import com.diluxue.diplus.boot.module.business.srm.directory.service.SrmDirectoryService;
import com.diluxue.diplus.boot.module.business.srm.migration.constant.MigrationObject;
import com.diluxue.diplus.boot.module.business.srm.migration.constant.MigrationResult;
import com.diluxue.diplus.boot.module.business.srm.migration.constant.MigrationSource;
import com.diluxue.diplus.boot.module.business.srm.migration.constant.MigrationState;
import com.diluxue.diplus.boot.module.business.srm.migration.dao.SrmMigrationDao;
import com.diluxue.diplus.boot.module.business.srm.migration.dao.SrmMigrationLineDao;
import com.diluxue.diplus.boot.module.business.srm.migration.domain.bo.SrmMigrationSourceBO;
import com.diluxue.diplus.boot.module.business.srm.migration.domain.dto.SrmMigrationAddDTO;
import com.diluxue.diplus.boot.module.business.srm.migration.domain.dto.SrmMigrationQueryDTO;
import com.diluxue.diplus.boot.module.business.srm.migration.domain.dto.SrmMigrationUpdateDTO;
import com.diluxue.diplus.boot.module.business.srm.migration.domain.entity.SrmMigrationEntity;
import com.diluxue.diplus.boot.module.business.srm.migration.domain.entity.SrmMigrationLineEntity;
import com.diluxue.diplus.boot.module.business.srm.migration.domain.vo.SrmMigrationLineVO;
import com.diluxue.diplus.boot.module.business.srm.migration.domain.vo.SrmMigrationSourceVO;
import com.diluxue.diplus.boot.module.business.srm.migration.domain.vo.SrmMigrationVO;
import com.diluxue.diplus.boot.module.business.srm.migration.service.SrmMigrationService;
import com.diluxue.diplus.boot.module.business.srm.profile.constant.ProfileEnum;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.entity.ProfileEntity;
import com.diluxue.diplus.boot.module.business.srm.profile.service.ProfileService;
import com.diluxue.diplus.boot.module.business.srm.relation.constant.CooperationState;
import com.diluxue.diplus.boot.module.business.srm.relation.constant.RelationStatus;
import com.diluxue.diplus.boot.module.business.srm.relation.dao.RelationChangeDao;
import com.diluxue.diplus.boot.module.business.srm.relation.dao.RelationDao;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.entity.RelationChangeEntity;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.entity.RelationEntity;
import com.diluxue.diplus.boot.module.business.srm.rules.constant.SrmSwitchEnum;
import com.diluxue.diplus.boot.module.business.srm.rules.service.SrmRuleService;
import com.diluxue.diplus.boot.module.business.srm.score.dao.SrmScoreDao;
import com.diluxue.diplus.boot.module.business.srm.score.constant.SrmScoreIndex;
import com.diluxue.diplus.boot.module.business.srm.score.domain.entity.SrmScoreEntity;
import com.diluxue.diplus.boot.module.business.srm.score.service.SrmScoreService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.math.BigDecimal;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 在当前公司业务库登记源记录。业务域各自负责生效校验，迁移表仅保存原值、映射及处理结果。
 * @author Codex
 * @since 2026/12/29
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SrmMigrationServiceImpl extends ServiceImpl<SrmMigrationDao, SrmMigrationEntity>
        implements SrmMigrationService, PageRecords.ReferenceSource {

    /** 迁移批次及明细共用同一记录范围。 */
    private static final String RESOURCE = "srmMigration";
    /** 字段创建权独立于查询及异常处置。 */
    private static final String CREATE = "srmMigrationCreate";
    /** 来源可证的两个中心十项分值，不应用缺项推断。 */
    private static final Set<String> SCORE_KEYS = List.of(SrmScoreIndex.values()).stream()
            .map(SrmScoreIndex::getValue).collect(Collectors.toUnmodifiableSet());
    /** 新规范码的共同长度限制，旧长码原样留存复核。 */
    private static final int CODE_LIMIT = 60;
    /** 操作需有批次查看权。 */
    private static final String QUERY = "srm:migration:query";
    /** 只读旧系统差异的独立权限。 */
    private static final String RECONCILE = "srm:migration:reconcile";
    /** 超出权限与无法定位的源对象共用提示。 */
    private static final String INACCESSIBLE = "记录不存在或不可访问";

    private final SrmMigrationLineDao lines;
    private final FieldAccess fields;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final PageDesignService design;
    private final JsonUtil json;
    private final PartnerArchiveService archives;
    private final PartnerAccountService accounts;
    private final UserService users;
    private final SrmDirectoryService categories;
    private final SrmDirectoryNodeDao nodes;
    private final RelationDao relations;
    private final RelationChangeDao changes;
    private final ProfileService profiles;
    private final SrmScoreService scores;
    private final SrmScoreDao grades;
    private final MaterialItemService materials;
    private final SrmRuleService rules;

    /**
     * 声明可查询扩展值的迁移批次。
     * 执行流程：绑定批次资源 -> 返回不可变集合，不将原始行注册为来源。
     * @return 仅含迁移批次的来源集合
     */
    @Override
    public Set<PageModule> referenceModules() {
        // 主表扩展值以批次键保存，外部来源键及明细行键均不可替代。
        return Set.of(PageModule.srmMigration);
    }

    /**
     * 批量核验迁移批次扩展值的可读范围。
     * 执行流程：校验模块和批次查询权，缺权拒绝 -> 无候选直接返回，否则限定候选批次 ->
     * 缺独立对账权时排除对账批次 -> 叠加批次数据范围并返回可见主键。
     * @param module 当前引用的来源模块
     * @param ids 已校验并去重的本地批次键
     * @return 有权读取的本地批次键
     * @throws BusinessException 模块不符或缺少迁移查询权
     */
    @Override
    public List<Long> referenceIds(PageModule module, List<Long> ids) {
        // 独立对账权不能替代迁移查询权。
        require(module == PageModule.srmMigration && granted(QUERY));
        // 空选择只核验权限，不能退化为查询所有批次。
        if (ids.isEmpty()) return List.of();
        // 沿用批次列表的独立对账控制，不读取历史原文和映射明细。
        var query = Wrappers.lambdaQuery(SrmMigrationEntity.class).select(SrmMigrationEntity::getId)
                .in(SrmMigrationEntity::getId, ids)
                .ne(!granted(RECONCILE), SrmMigrationEntity::getObjectType, MigrationObject.RECONCILE)
                .orderByDesc(SrmMigrationEntity::getCreateTime, SrmMigrationEntity::getId);
        // 与列表、详情一样在数据库收窄本人和部门范围，批量读一次。
        var available = super.list(scopes.query(query, DataScopeTypeEnum.SRM_MIGRATION,
                SrmMigrationEntity::getDepartmentId));
        // 不记录来源编号及实际迁移内容。
        log.info("供应商迁移 - 核验引用范围, count: {}", available.size());
        // 不存在或被范围、对账权限排除的批次不返回动态值。
        return available.stream().map(SrmMigrationEntity::getId).toList();
    }

    /** 校验主动筛选权限 -> 与表头、动态条件及部门范围求交 -> 装配分页。 */
    @Override
    public PageResult<SrmMigrationVO> queryPage(SrmMigrationQueryDTO query) {
        // 仅登记过的表头可以排序，拒绝通用排序列绕过字段白名单。
        query.setSortItemList(null);
        // 未获字段查看权的筛选不能影响总数。
        require(StringUtils.isBlank(query.getBatchNo()) || fields.canView(RESOURCE, "batchNo"));
        require(query.getSourceSystem() == null || fields.canView(RESOURCE, "sourceSystem"));
        require(query.getObjectType() == null || fields.canView(RESOURCE, "objectType"));
        require(query.getState() == null || fields.canView(RESOURCE, "state"));
        // 异常筛选在批次权限和原记录范围内执行，防止通过页总数推断隐藏的失败行数。
        require(!Boolean.TRUE.equals(query.getFailedOnly()) || fields.canView(RESOURCE, "failCount"));
        // 仅有单独对账权限时才能检索旧系统差异。
        var wrapper = design.restrict(query.toWrapper(), RESOURCE, query.getExtensionFilter());
        wrapper.ne(!granted(RECONCILE), SrmMigrationEntity::getObjectType, MigrationObject.RECONCILE);
        // 授权在计数与取页前生效。
        var page = super.page(PageUtil.convert2PageQuery(query), scopes.query(wrapper,
                DataScopeTypeEnum.SRM_MIGRATION, SrmMigrationEntity::getDepartmentId));
        // 分页仅装配批次，不展开原始明细。
        var views = BeanUtil.copyList(page.getRecords(), SrmMigrationVO.class);
        design.fill(RESOURCE, views);
        return PageUtil.convert2PageResult(page, views);
    }

    /** 联合范围定位 -> 读取原始明细 -> 屏蔽敏感内容。 */
    @Override
    public SrmMigrationVO queryDetail(Long id) {
        // 不允许用明细行号绕过主批次。
        return detail(find(id));
    }

    /** 每次以批次 ID 复核数据范围 -> 再复核独立对账权限。 */
    private SrmMigrationEntity find(Long id) {
        // 动作权限与查询权限独立。
        require(granted(QUERY));
        var query = super.lambdaQuery().eq(SrmMigrationEntity::getId, id);
        var batch = scopes.query(query, DataScopeTypeEnum.SRM_MIGRATION, SrmMigrationEntity::getDepartmentId).one();
        check(batch != null, INACCESSIBLE);
        require(batch.getObjectType() != MigrationObject.RECONCILE || granted(RECONCILE));
        return batch;
    }

    /** 已验证父批次 -> 按外部行序返回原始输入顺序。 */
    private List<SrmMigrationLineEntity> rows(Long id) {
        // 行号在批次内唯一，始终与首次提交的原值对应。
        return lines.selectList(Wrappers.lambdaQuery(SrmMigrationLineEntity.class)
                .eq(SrmMigrationLineEntity::getBatchId, id).orderByAsc(SrmMigrationLineEntity::getLineNo));
    }

    /** 复制可见批次 -> 按当前来源权限收敛行值与差异 -> 加载动态字段。 */
    private SrmMigrationVO detail(SrmMigrationEntity batch) {
        // 不直接输出持久化原文。
        var view = BeanUtil.copy(batch, SrmMigrationVO.class);
        design.fill(RESOURCE, List.of(view));
        if (fields.canView(RESOURCE, "lines")) {
            // 来源失权时不暴露目标差异或原值。
            var result = new ArrayList<SrmMigrationLineVO>();
            for (var row : rows(batch.getId())) {
                // 复核来源权限，防止通过导入历史绕过人员、物料授权。
                var line = BeanUtil.copy(row, SrmMigrationLineVO.class);
                if (!visible(RESOURCE, "objectType", "sourceSystem") || !accessible(row)) {
                    line.setDifference(INACCESSIBLE);
                    line.setPendingSync(null);
                    line.setInvoiceAbility(null);
                    result.add(line);
                    continue;
                }
                // 原值由 FieldAccess 逐列过滤，差异不可让无权列通过派生信息泄露。
                if (!readable(row.getSource())) {
                    line.setDifference(null);
                    line.setPendingSync(null);
                    line.setInvoiceAbility(null);
                }
                var source = BeanUtil.copy(row.getSource(), SrmMigrationSourceVO.class);
                // 不展示信用代码全文。
                if (source.getCreditCode() != null) {
                    source.setCreditCode(source.getCreditCode().length() > 4
                            ? "****" + StringUtils.right(source.getCreditCode(), 4) : "****");
                }
                // 人员主键仅供建立映射时定位。
                source.setOwnerId(null);
                if (batch.getObjectType() == MigrationObject.PERSON) source.setTargetId(null);
                // 关联来源的分值与汇总均需单独查看权。
                if (!canReadScore()) source.setScores(null);
                line.setSource(source);
                result.add(line);
            }
            view.setLines(result);
        }
        return view;
    }

    /** 校验来源与模板 -> 同号同内容回放 -> 整批预检后登记原始行和动态字段。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public SrmMigrationVO createPrecheck(SrmMigrationAddDTO input) {
        // 不记录源标识或完整输入。
        log.info("供应商迁移 - 登记预检, userId: {}", RequestUtil.getRequestUserId());
        require(granted(QUERY));
        require(input.getObjectType() != MigrationObject.RECONCILE || granted(RECONCILE));
        // 框架只筛选 JSON 顶层属性，明细导入必须逐列复核，包含显式 false 和零。
        fields.requireEdit(CREATE, "sourceId");
        fields.requireEdit(CREATE, "sourceTime");
        input.getLines().forEach(source -> {
            // DTO 对应同名的独立新增权限，非空输入缺权时整批拒绝。
            checkColumns(BeanUtil.copy(source, SrmMigrationSourceBO.class), true);
        });
        check(input.getObjectType() != MigrationObject.RECONCILE || input.getSourceSystem() == MigrationSource.YIZHI,
                "旧衣智差异须选用旧衣智来源");
        // 只比较本部门授权范围内的旧批次，同号不同内容不可重写。
        var digest = digest(input);
        var byNumber = super.lambdaQuery().eq(SrmMigrationEntity::getBatchNo, input.getBatchNo());
        var existing = scopes.query(byNumber, DataScopeTypeEnum.SRM_MIGRATION, SrmMigrationEntity::getDepartmentId).one();
        if (existing != null) {
            // 预检重放不重复执行，也不撤销已经确认的批次。
            check(existing.getRequestDigest().equals(digest), "批次已登记，请使用新的来源批次号");
            return detail(existing);
        }
        // 历史重放只返回原结果，新建任务才检查本公司开关。
        requireReconciliationEnabled(input.getObjectType());
        // 所有归属及汇总值来自服务端。
        var batch = BeanUtil.copy(input, SrmMigrationEntity.class);
        batch.setRequestDigest(digest);
        batch.setState(MigrationState.CHECKED);
        batch.setVersion(0);
        batch.setDepartmentId(RequestUtil.getRequestUser().getDepartmentId());
        check(batch.getDepartmentId() != null && batch.getDepartmentId() > 0, "请先设置建档部门");
        // 已授权的同号重放沿用原批次。新批次在预检来源前独立核对当前部门的建档权。
        var scope = resolver.resolve(DataScopeTypeEnum.SRM_MIGRATION);
        require(switch (scope.kind()) {
            case ALL, SELF_OR_DEPARTMENTS -> true;
            case SELF -> scope.departmentId() == null || scope.departmentId().equals(batch.getDepartmentId());
            case DEPARTMENTS -> scope.departmentIds().contains(batch.getDepartmentId());
            default -> false;
        });
        // 按输入顺序保留缺项、不可读和重复行。
        var records = new ArrayList<SrmMigrationLineEntity>();
        for (var source : input.getLines()) {
            // 原始行与对账状态分开持久化。
            var row = new SrmMigrationLineEntity();
            row.setLineNo(records.size() + 1);
            row.setObjectType(batch.getObjectType());
            row.setSourceSystem(batch.getSourceSystem());
            row.setSourceId(source.getSourceId());
            row.setSourceTime(source.getSourceTime());
            row.setSource(BeanUtil.copy(source, SrmMigrationSourceBO.class));
            records.add(row);
        }
        // 只写预检原值，不提前写入评分或物料。
        inspect(batch, records, false);
        summarize(batch, records);
        design.validateRequired(RESOURCE, batch, null);
        RequestUtil.verifyCurrentSession();
        try {
            // 仅在批次号首次占用成功时保存明细。
            check(super.save(batch), "登记批次失败");
        } catch (DuplicateKeyException conflict) {
            // 不暴露另一个部门的批次内容。
            throw rejected("批次号已使用，请刷新后核对");
        }
        // 独立校验动态表单并写入已分配批次号。
        design.save(RESOURCE, batch.getId(), input.getExtensions(), true);
        for (var row : records) {
            row.setBatchId(batch.getId());
            check(lines.insert(row) == 1, "来源行登记失败");
        }
        return detail(find(batch.getId()));
    }

    /** 序列化来源请求 -> 计算幂等摘要，算法不可用时不允许重写批次。 */
    private String digest(SrmMigrationAddDTO input) {
        try {
            // 缓存摘要仅用于区分同号重放与不同内容。
            var hash = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(hash.digest(json.toJson(input).getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException failure) {
            log.error("供应商迁移 - 无法生成请求摘要, userId: {}", RequestUtil.getRequestUserId(), failure);
            throw new BusinessException("无法生成请求摘要", failure);
        }
    }

    /** 预检版本复核 -> 确认未发生来源变化 -> 一次性写入成功映射及业务结果。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public SrmMigrationVO createConfirmation(SrmMigrationUpdateDTO input) {
        // 单独路径触发正式导入。
        return process(input, true, false);
    }

    /** 复核旧版本 -> 对未明确跳过的记录重算差异 -> 不产生业务副作用。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public SrmMigrationVO createRecheck(SrmMigrationUpdateDTO input) {
        // 只重跑登记的原始行。
        return process(input, false, false);
    }

    /** 核验行归属和处置权限 -> 记录说明 -> 重算未处理异常。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public SrmMigrationVO createExclusion(SrmMigrationUpdateDTO input) {
        // 异常处置不得改写原始值。
        fields.requireEdit(RESOURCE, "reason");
        check(input.getLineId() != null && StringUtils.isNotBlank(input.getReason()), "请指定异常行并填写跳过原因");
        return process(input, false, true);
    }

    /** 复核版本与权限 -> 按动作重跑或排除 -> 先抢占主表版本再执行同事务行操作。 */
    private SrmMigrationVO process(SrmMigrationUpdateDTO input, boolean confirm, boolean exclude) {
        // 取回当前作用域内的主单。
        log.info("供应商迁移 - 核验批次, id: {}", input.getId());
        var batch = find(input.getId());
        require(visible(RESOURCE, "objectType", "sourceSystem", "state", "result", "lines"));
        if (confirm && batch.getObjectType() == MigrationObject.SCORE) {
            // 受控免审权限不得通过开放平台调用。
            require(RequestUtil.getOpenAccount() == null && RequestUtil.getInterfaceEntry() != ApiEntryEnum.OPEN_API
                    && granted("srm:migration:exempt"));
            fields.requireEdit("srmScoreCreate", "items");
            fields.requireEdit("srmScoreCreate", "score");
        }
        // 确认重放只返回历史结果，不再调用下游。
        if (confirm && batch.getState() == MigrationState.IMPORTED) return detail(batch);
        // 依据持久化对象复核重跑和确认，不能以已预检为由绕过停用。人工跳过异常不发起对账。
        if (!exclude) requireReconciliationEnabled(batch.getObjectType());
        check(batch.getState() == MigrationState.CHECKED && input.getVersion().equals(batch.getVersion()),
                "批次状态或预检版本已变化，请刷新");
        check(!confirm || batch.getFailCount() == 0, "请先处理所有异常并重新预检");
        var records = rows(batch.getId());
        check(records.size() == batch.getTotalCount(), "批次明细不完整，请核查");
        if (exclude) {
            // 只允许明确处理本批次的异常，拒绝伪造行主键与二次改写原因。
            var line = records.stream().filter(r -> r.getId().equals(input.getLineId())).findFirst()
                    .orElseThrow(() -> rejected(INACCESSIBLE));
            require(fields.canView(RESOURCE, "difference") && readable(line.getSource()));
            check(line.getResult() == MigrationResult.FAILED, "仅允许跳过未处理异常");
            line.setResult(MigrationResult.SKIPPED);
            line.setReason(input.getReason().strip());
        }
        // 正式确认要求目标行与既有预检结论完全一致。
        if (!exclude) inspect(batch, records, confirm);
        if (confirm) {
            // 条件更新失败时业务表尚未变更。
            records.stream().filter(r -> r.getResult() == MigrationResult.READY).forEach(r -> {
                r.setResult(MigrationResult.SUCCESS);
                // 对账保留每次比对结果，旧来源版本不变时也允许新批次与当前 DI 数据复核。
                if (r.getObjectType() != MigrationObject.RECONCILE) r.setAccepted(true);
            });
            batch.setState(MigrationState.IMPORTED);
        }
        // 汇总与状态同一版本落库。
        summarize(batch, records);
        var patch = new SrmMigrationEntity();
        patch.setVersion(input.getVersion());
        patch.setState(batch.getState());
        patch.setFailCount(batch.getFailCount());
        patch.setSkipCount(batch.getSkipCount());
        patch.setSuccessCount(batch.getSuccessCount());
        var update = Wrappers.lambdaUpdate(SrmMigrationEntity.class)
                .eq(SrmMigrationEntity::getId, batch.getId()).eq(SrmMigrationEntity::getState, MigrationState.CHECKED);
        RequestUtil.verifyCurrentSession();
        check(super.update(patch, scopes.update(update, DataScopeTypeEnum.SRM_MIGRATION,
                SrmMigrationEntity::getDepartmentId)), "批次处理冲突，请刷新");
        // 不同批次按相同目标顺序处理，减少交叉锁定。
        records.sort(Comparator.comparing(SrmMigrationLineEntity::getResolvedId,
                Comparator.nullsLast(Comparator.naturalOrder())));
        for (var row : records) {
            // 跳过说明只能落在指定行，后续重跑和确认不得覆盖处置人及处置时间。
            if (exclude ? !row.getId().equals(input.getLineId()) : row.getReason() != null) continue;
            // 唯一映射先于下游写入，任意一行失败回滚本次所有动作。
            persist(row);
            if (row.getResult() != MigrationResult.SUCCESS) continue;
            if (row.getObjectType() == MigrationObject.SCORE) {
                // 评分域加锁并复核人工结论与在审状态。
                scores.importApproved(row.getResolvedId(), batch.getId(), row.getSourceId(), row.getSource().getScores());
            } else if (row.getObjectType() == MigrationObject.MATERIAL) {
                // 物料域只补录授权的历史来源字段。
                materialOrigin(row, true);
            }
        }
        return detail(find(batch.getId()));
    }

    /** 只更新本批处理结果 -> 检查行数 -> 唯一键冲突要求重检，不允许重复业务写入。 */
    private void persist(SrmMigrationLineEntity row) {
        // 不改写源输入，重检不保留过时的目标或版本。
        var patch = new SrmMigrationLineEntity();
        patch.setResult(row.getResult());
        patch.setReason(row.getReason());
        patch.setAccepted(row.getAccepted());
        patch.setDifference(row.getDifference());
        patch.setPendingSync(row.getPendingSync());
        patch.setInvoiceAbility(row.getInvoiceAbility());
        var where = Wrappers.lambdaUpdate(SrmMigrationLineEntity.class)
                .eq(SrmMigrationLineEntity::getBatchId, row.getBatchId()).eq(SrmMigrationLineEntity::getId, row.getId())
                .isNull(SrmMigrationLineEntity::getAccepted)
                .set(SrmMigrationLineEntity::getResolvedId, row.getResolvedId())
                .set(SrmMigrationLineEntity::getTargetVersion, row.getTargetVersion());
        try {
            // 批次版本已在本事务内占用。
            check(lines.update(patch, where) == 1, "迁移行已变更");
        } catch (DuplicateKeyException duplicate) {
            throw rejected("来源版本已被其他批次处理，请重跑差异");
        }
    }

    /** 分类统计行结果 -> 已确认时要求所有来源行均有明确结论。 */
    static void summarize(SrmMigrationEntity batch, List<SrmMigrationLineEntity> rows) {
        // 可导入行不计为成功，避免预检误报生效。
        var counts = rows.stream().collect(Collectors.groupingBy(SrmMigrationLineEntity::getResult, Collectors.counting()));
        batch.setTotalCount(rows.size());
        batch.setSuccessCount(counts.getOrDefault(MigrationResult.SUCCESS, 0L).intValue());
        batch.setFailCount(counts.getOrDefault(MigrationResult.FAILED, 0L).intValue());
        batch.setSkipCount(counts.getOrDefault(MigrationResult.SKIPPED, 0L).intValue());
        check(batch.getState() != MigrationState.IMPORTED
                || batch.getSuccessCount() + batch.getSkipCount() == batch.getTotalCount(), "迁移数量不守恒");
    }

    /** 按原值检查重复、缺项、时间点和历史版本 -> 执行对象预检 -> 检查组合完整性与目标冲突。 */
    private void inspect(SrmMigrationEntity batch, List<SrmMigrationLineEntity> records, boolean confirm) {
        // 人工跳过保留原始差异，系统判重在每次预检重新核对。
        var active = records.stream().filter(row -> row.getReason() == null).toList();
        var occurrences = active.stream().map(SrmMigrationLineEntity::getSourceId)
                .filter(Objects::nonNull).collect(Collectors.groupingBy(id -> id, Collectors.counting()));
        // 同一来源以前成功的版本用于判断跨批次重放。
        var history = previous(batch, occurrences.keySet());
        for (var row : active) {
            // 正式确认前比较上次可见结果，禁止迟到的变更静默通过。
            var old = BeanUtil.copy(row, SrmMigrationLineEntity.class);
            var prior = row.getSourceId() == null ? null : history.get(row.getSourceId());
            // 来源登记和正式放行分别授权，重跑与放行需有原始资料的查看权。
            if (batch.getId() != null) require(readable(row.getSource()) && fields.canView(RESOURCE, "lines"));
            row.setResolvedId(null);
            row.setTargetVersion(null);
            row.setPendingSync(false);
            row.setResult(MigrationResult.READY);
            row.setDifference("映射已核对");
            // 受限业务异常保留为逐行结果，未知运行错误仍中止批次。
            var problem = sourceError(row, batch, occurrences, prior);
            if (problem != null) {
                fail(row, problem);
            } else if (prior != null && !accessible(row)) {
                // 历史批次不得成为无权用户探测已导入源记录的入口。
                fail(row, INACCESSIBLE);
            } else if (prior != null && prior.getSourceTime().equals(row.getSourceTime())) {
                // 不能将同一源版本的不同内容认作成功重放。
                if (prior.getSource().equals(row.getSource())) {
                    row.setResult(MigrationResult.SKIPPED);
                    row.setResolvedId(prior.getResolvedId());
                    row.setDifference("同一来源版本已成功导入，本行不重复执行");
                } else {
                    fail(row, "同一来源版本原值冲突，需核实源更新时间");
                }
            } else {
                // 来源授权与状态校验必须在每一次确认时重做。
                checkTarget(row);
                if (prior != null && row.getResult() == MigrationResult.READY
                        && !Objects.equals(prior.getResolvedId(), row.getResolvedId())) {
                    fail(row, "已有来源映射与本次目标不一致，禁止自动合并");
                }
            }
            if (confirm) {
                // 任何差异变化都要求重新预检与人工确认。
                check(row.getResult() == old.getResult() && Objects.equals(row.getResolvedId(), old.getResolvedId())
                        && Objects.equals(row.getTargetVersion(), old.getTargetVersion())
                        && Objects.equals(row.getDifference(), old.getDifference()), "目标或差异已变化，请重跑预检");
            }
        }
        // 在行级复核之后检查组内不变量。
        checkGroups(batch.getObjectType(), active);
        if (batch.getObjectType() == MigrationObject.RELATION) {
            // 只核查通过授权的目标档案，批量读取其完整有效组合，避免单独交付主类遗漏其他分类。
            var owners = active.stream().filter(r -> r.getResult() != MigrationResult.FAILED)
                    .map(r -> r.getSource().getArchiveId()).filter(Objects::nonNull).distinct().toList();
            if (!owners.isEmpty()) {
                var expected = relations.selectList(Wrappers.lambdaQuery(RelationEntity.class)
                        .select(RelationEntity::getArchiveId, RelationEntity::getCategoryId)
                        .in(RelationEntity::getArchiveId, owners).eq(RelationEntity::getEnabled, true));
                verifyCoverage(active, expected);
            }
        }
        check(!confirm || active.stream().noneMatch(r -> r.getResult() == MigrationResult.FAILED), "存在新异常，请重新预检");
    }

    /** 对比已核准的有效分类集合 -> 同档缺失或多出分类时要求整档重核。 */
    static void verifyCoverage(List<SrmMigrationLineEntity> active, List<RelationEntity> expected) {
        // 依档案归集规范类别，禁止使用名称去重。
        var existing = expected.stream().collect(Collectors.groupingBy(RelationEntity::getArchiveId,
                Collectors.mapping(RelationEntity::getCategoryId, Collectors.toSet())));
        var grouped = active.stream().filter(r -> r.getResult() != MigrationResult.FAILED)
                .collect(Collectors.groupingBy(r -> r.getSource().getArchiveId()));
        grouped.forEach((owner, group) -> {
            // 其他档案即使引用同一分类，也不能补足当前档案的缺口。
            var offered = group.stream().map(r -> r.getSource().getCategoryId()).collect(Collectors.toSet());
            if (!offered.equals(existing.get(owner))) {
                group.forEach(r -> fail(r, "来源组合与当前有效分类不完整，请按同一档案全量核对"));
            }
        });
    }

    /** 仅查本公司已成功的对应来源 -> 取最新版本，不暴露其他部门批次或原文。 */
    private Map<String, SrmMigrationLineEntity> previous(SrmMigrationEntity batch, Set<String> ids) {
        // 无源标识时不发起无条件查询。
        if (ids.isEmpty() || batch.getObjectType() == MigrationObject.RECONCILE) return Map.of();
        return lines.selectList(Wrappers.lambdaQuery(SrmMigrationLineEntity.class)
                        .select(SrmMigrationLineEntity::getSourceId, SrmMigrationLineEntity::getSourceTime,
                                SrmMigrationLineEntity::getResolvedId, SrmMigrationLineEntity::getSource)
                        .eq(SrmMigrationLineEntity::getSourceSystem, batch.getSourceSystem())
                        .eq(SrmMigrationLineEntity::getObjectType, batch.getObjectType())
                        .eq(SrmMigrationLineEntity::getAccepted, true).in(SrmMigrationLineEntity::getSourceId, ids))
                .stream().collect(Collectors.toMap(SrmMigrationLineEntity::getSourceId, row -> row,
                        (a, b) -> a.getSourceTime().isAfter(b.getSourceTime()) ? a : b));
    }

    /** 源证据缺失、重复或超出截止点 -> 留存错误，不推测缺失值。 */
    static String sourceError(SrmMigrationLineEntity row, SrmMigrationEntity batch,
                              Map<String, Long> counts, SrmMigrationLineEntity prior) {
        // 不可读记录始终入异常，不以缺失源主键为由直接丢弃。
        if (Boolean.TRUE.equals(row.getSource().getUnreadable())) return "源记录不可读";
        if (StringUtils.isBlank(row.getSourceId()) || row.getSourceTime() == null) return "缺少源编号或更新时间";
        if (!row.getSourceId().equals(row.getSourceId().strip())) return "源编号首尾存在空白";
        if (counts.get(row.getSourceId()) > 1) return "同批源编号重复，请核实明细主键";
        if (row.getSourceTime().isAfter(batch.getCutoffTime())) return "超出增量截止点";
        if (prior != null && row.getSourceTime().isBefore(prior.getSourceTime())) return "旧版本不能覆盖已导入记录";
        return null;
    }

    /** 按档案检查主要分类 -> 对不允许一对多的类型阻断目标冲突。 */
    static void checkGroups(MigrationObject type, List<SrmMigrationLineEntity> rows) {
        if (type == MigrationObject.RELATION) {
            // 同档任何一行不合格都需要重核，避免局部导入使主要关系缺失。
            var groups = rows.stream().filter(r -> r.getSource().getArchiveId() != null)
                    .collect(Collectors.groupingBy(r -> r.getSource().getArchiveId()));
            for (var group : groups.values()) {
                // 同一分类只能出现一次，不能删除唯一主要分类后放行。
                if (group.stream().filter(r -> Boolean.TRUE.equals(r.getSource().getPrimaryFlag())).count() != 1
                        || group.stream().map(r -> r.getSource().getCategoryId()).distinct().count() != group.size()) {
                    group.forEach(r -> fail(r, "同一档案须恰有一条主要分类且组合不重复"));
                }
            }
        }
        // 规范分类允许多个原节点对应同一规范类，历史凭证可多条归档。
        if (type == MigrationObject.CATEGORY || type == MigrationObject.HISTORY) return;
        var targets = new HashSet<Long>();
        var collisions = new HashSet<Long>();
        for (var row : rows) {
            if (row.getResolvedId() != null && !targets.add(row.getResolvedId())) collisions.add(row.getResolvedId());
        }
        // 同一目标的所有来源均需人工确认，不按输入顺序任选其一。
        rows.stream().filter(r -> collisions.contains(r.getResolvedId())).forEach(r -> fail(r, "同批目标重复，需人工核对"));
    }

    /** 无法放行 -> 设置业务异常和固定提示，禁止暴露其他记录的值。 */
    private static void fail(SrmMigrationLineEntity row, String difference) {
        row.setResult(MigrationResult.FAILED);
        row.setDifference(difference);
    }

    /** 复核业务来源权限 -> 按对象匹配，不猜测或创建外域记录。 */
    private void checkTarget(SrmMigrationLineEntity row) {
        // 缺少授权不能形成可放行记录。
        if (!accessible(row)) {
            fail(row, INACCESSIBLE);
            return;
        }
        var source = row.getSource();
        switch (row.getObjectType()) {
            case CATEGORY -> category(row);
            case PERSON -> {
                // 只认可明确账号和系统人员关系，姓名相同不构成证据。
                var person = employee(source.getTargetId());
                if (person == null || !StringUtils.equals(person.getUsername(), source.getCode())
                        || StringUtils.isBlank(source.getCode())) {
                    fail(row, "人员账号或在职部门未核实，待认领");
                } else {
                    row.setResolvedId(person.getId());
                }
            }
            case SUPPLIER, FACTORY -> partner(row);
            case ACCOUNT -> account(row);
            case RELATION, SCORE, RECONCILE -> relation(row);
            case MATERIAL -> material(row);
            case HISTORY -> {
                // 旧单值只归档，不能纳入当前评分或追写交易。
                if (StringUtils.isBlank(source.getEvidence()) || archive(source.getArchiveId()) == null) {
                    fail(row, "历史凭据或档案归属未确认");
                } else {
                    row.setResolvedId(source.getArchiveId());
                    row.setDifference("仅留存历史凭据，不回写原交易或推算分项");
                }
            }
        }
    }

    /** 保留原码 -> 校验规范路径和指向 -> 对停用及缺层记录要求人工复核。 */
    private void category(SrmMigrationLineEntity row) {
        // 编码、完整路径、ID 需同时命中，不按名称拼接。
        var s = row.getSource();
        var target = directory(s.getTargetId());
        if (!validCode(s.getCode())) {
            fail(row, "分类编码缺失、超长或含禁用字符，保留原码待核实");
        } else if (target == null || !Objects.equals(target.getCode(), s.getCode())
                || !Objects.equals(target.getMainName(), s.getMainName())
                || !Objects.equals(target.getFirstName(), s.getFirstName())
                || !Objects.equals(target.getName(), s.getName())) {
            fail(row, "分类缺层、停用或路径不符，需核对规范目录和别名");
        } else {
            row.setResolvedId(target.getId());
            row.setTargetVersion(target.getVersion());
        }
    }

    /** 按固定身份核对档案 -> 外部编号和信用代码辅助查重 -> 独立核实票据。 */
    private void partner(SrmMigrationLineEntity row) {
        // 目标主键由经办人明确选择，不能以名称自动关联。
        var s = row.getSource();
        var expected = row.getObjectType() == MigrationObject.SUPPLIER
                ? PartnerArchiveEnum.SUPPLIER : PartnerArchiveEnum.FACTORY;
        var target = archive(s.getTargetId());
        var ability = invoice(s.getInvoice(), s.getEvidence());
        row.setInvoiceAbility(ability.name());
        if (!validCode(s.getCode())) {
            fail(row, "档案编码缺失、超长或含禁用字符，保留原码待复核");
            return;
        }
        if (target == null || !expected.equalsValue(target.getArchiveType())
                || !Objects.equals(target.getCode(), s.getCode()) || !Objects.equals(target.getName(), s.getName())) {
            fail(row, "档案身份、编码或名称冲突，禁止自动合并");
            return;
        }
        // 辅助证据存在时既要与目标相符，也不能指向其他同身份记录。
        if (StringUtils.isNotBlank(s.getErpId()) && (!s.getErpId().equals(target.getErpId())
                || archives.lambdaQuery().eq(PartnerArchiveEntity::getArchiveType, expected.getValue())
                .eq(PartnerArchiveEntity::getErpId, s.getErpId()).ne(PartnerArchiveEntity::getId, target.getId()).exists())) {
            fail(row, "外部档案标识不一致或存在多解");
            return;
        }
        if (StringUtils.isNotBlank(s.getCreditCode()) && (!s.getCreditCode().equals(target.getCreditCode())
                || archives.lambdaQuery().eq(PartnerArchiveEntity::getArchiveType, expected.getValue())
                .eq(PartnerArchiveEntity::getCreditCode, s.getCreditCode()).ne(PartnerArchiveEntity::getId, target.getId()).exists())) {
            fail(row, "信用代码不一致或重复，需复核");
            return;
        }
        // 以 SRM 扩展档案为当前已核准事实，历史默认零不能直接覆盖。
        var profile = profiles.lambdaQuery().select(ProfileEntity::getInvoiceAbility)
                .eq(ProfileEntity::getArchiveId, target.getId()).one();
        if (ability != ProfileEnum.Ability.UNKNOWN && (profile == null || !ability.name().equals(profile.getInvoiceAbility()))) {
            fail(row, "开票凭据与当前核准能力不一致，待财务复核");
            return;
        }
        row.setResolvedId(target.getId());
        row.setTargetVersion(target.getVersion());
        if (ability == ProfileEnum.Ability.UNKNOWN) row.setDifference("旧开票标志缺少证据，待确认，不触发降级");
    }

    /** 按原账户与往来单位联合定位 -> 核实凭据编号，仅建立映射。 */
    private void account(SrmMigrationLineEntity row) {
        // 不读取银行账号或证照原图。
        var s = row.getSource();
        if (s.getTargetId() == null || s.getArchiveId() == null || StringUtils.isBlank(s.getEvidence())) {
            fail(row, "缺账户、档案或财务复核凭据");
            return;
        }
        var target = accounts.lambdaQuery().select(PartnerAccountEntity::getId, PartnerAccountEntity::getVersion)
                .eq(PartnerAccountEntity::getId, s.getTargetId())
                .eq(PartnerAccountEntity::getArchiveId, s.getArchiveId()).one();
        if (target == null) {
            fail(row, "账户归属不符，需独立核实");
            return;
        }
        row.setResolvedId(target.getId());
        row.setTargetVersion(target.getVersion());
        row.setDifference("账户归属匹配，保留原始财务凭据编号");
    }

    /** 核对档案与分类身份 -> 核对唯一有效关系 -> 按组合、历史分或旧系统差异分别处理。 */
    private void relation(SrmMigrationLineEntity row) {
        // 旧系统供方与工厂不得混合。
        var s = row.getSource();
        var owner = archive(s.getArchiveId());
        var category = directory(s.getCategoryId());
        if (owner == null || category == null || PartnerArchiveEnum.FACTORY.equalsValue(owner.getArchiveType())
                != ProfileEnum.Supply.FACTORY.getDesc().equals(category.getMainName())) {
            fail(row, "档案或分类缺失、停用或身份不匹配");
            return;
        }
        // 原记录只能映射至同档同分类的有效组合。
        var target = relations.selectOne(Wrappers.lambdaQuery(RelationEntity.class)
                .eq(RelationEntity::getArchiveId, s.getArchiveId()).eq(RelationEntity::getCategoryId, s.getCategoryId())
                .eq(RelationEntity::getEnabled, true));
        if (target == null || target.getCooperationState() == null
                || (s.getTargetId() != null && !target.getId().equals(s.getTargetId()))) {
            fail(row, "组合缺失、状态异常或映射不符，请先完成组合审批");
            return;
        }
        row.setResolvedId(target.getId());
        row.setTargetVersion(target.getVersion());
        if (row.getObjectType() == MigrationObject.RECONCILE) {
            // 旧衣智不能按组合表达的情形单独列出，严禁整档联动。
            reconcile(row, target, owner, category);
            return;
        }
        // 组合在审期间不能绕过审批迁入评分。
        if (changes.exists(Wrappers.lambdaQuery(RelationChangeEntity.class)
                .eq(RelationChangeEntity::getArchiveId, owner.getId())
                .eq(RelationChangeEntity::getStatus, RelationStatus.PENDING))) {
            fail(row, "该档案还有在审组合变更");
        } else if (row.getObjectType() == MigrationObject.SCORE) {
            score(row);
        } else if (!Objects.equals(target.getPrimaryFlag(), s.getPrimaryFlag())
                || !target.getCooperationState().name().equals(s.getCooperationState())) {
            fail(row, "主次或合作状态与当前关系不一致，需走组合变更");
        } else if (!Objects.equals(target.getOwnerId(), s.getOwnerId()) || employee(s.getOwnerId()) == null) {
            fail(row, "维护人不一致或已失效，待认领");
        }
    }

    /** 核对十项与审批来源 -> 交评分服务检查人工评分、规则和在审状态。 */
    private void score(SrmMigrationLineEntity row) {
        // 必须能证明评分来自当前明确映射的组合。
        var source = row.getSource();
        if (source.getTargetId() == null || StringUtils.isBlank(source.getEvidence()) || !validScores(source.getScores())) {
            fail(row, "缺少组合、原始审批凭据或合法十项分值，单值请用历史归档");
            return;
        }
        try {
            // 预检不占用评分版本，也不发起审批。
            scores.validateImport(row.getResolvedId(), source.getScores());
            row.setDifference("十项原分与凭据已登记，确认导入须具备评分免审权");
        } catch (BusinessException rejection) {
            // 原审批资料与评分内容不拼到差异提示中。
            fail(row, "评分规则、权限、人工结论或在审状态不满足免审条件");
        }
    }

    /** 以当前主要组合等级作为档案展示值 -> 核对编码、名称、二级分类与状态 -> 只留待同步清单。 */
    private void reconcile(SrmMigrationLineEntity row, RelationEntity target, PartnerArchiveEntity owner,
                           SrmDirectoryEntity category) {
        // 旧系统只支持整档状态时，仍允许展示其他字段差异。
        var s = row.getSource();
        var differences = new ArrayList<String>();
        if (!Objects.equals(owner.getName(), s.getName())) differences.add("档案名称");
        if (!Objects.equals(owner.getCode(), s.getCode()) || !validCode(s.getCode())) differences.add("档案编码或编码规则");
        if (!Objects.equals(category.getName(), s.getCategoryAlias())) differences.add("二级分类");
        // 旧系统的整档等级只与主要组合比对，不能推广到每个分类。
        var primary = relations.selectList(Wrappers.lambdaQuery(RelationEntity.class).select(RelationEntity::getId)
                .eq(RelationEntity::getArchiveId, owner.getId()).eq(RelationEntity::getEnabled, true)
                .eq(RelationEntity::getPrimaryFlag, true));
        if (primary.size() != 1) {
            fail(row, "档案缺少唯一主要分类");
            return;
        }
        var grade = grades.selectOne(Wrappers.lambdaQuery(SrmScoreEntity.class).select(SrmScoreEntity::getEffectiveGrade)
                .eq(SrmScoreEntity::getRelationId, primary.get(0).getId()));
        if (!Objects.equals(grade == null ? null : grade.getEffectiveGrade(), s.getGrade())) differences.add("主要等级");
        // 组合暂停或淘汰不得转成整档停用。
        if (cannotRepresent(target.getCooperationState(), s.getWholeOnly())) {
            differences.add("旧系统仅支持整档状态，无法表达该组合暂停或淘汰，禁止整档停用");
        } else if (!target.getCooperationState().name().equals(s.getCooperationState())) {
            differences.add("合作状态");
        }
        row.setPendingSync(!differences.isEmpty());
        row.setDifference(differences.isEmpty() ? "旧衣智与当前档案一致" : "只读差异：" + String.join("、", differences));
    }

    /** 依当前真实类型与授权定位物料 -> 复核主供、节点映射 -> 调物料域原值预检。 */
    private void material(SrmMigrationLineEntity row) {
        // supplierCode 是供应商料号，不能判定档案身份。
        var s = row.getSource();
        var item = materialItem(s);
        var category = directory(s.getCategoryId());
        if (item == null || item.getCategoryId() == null || category == null
                || !category.getMainName().equals(s.getMainName()) || s.getArchiveId() == null
                || !s.getArchiveId().equals(item.getSupplierId())) {
            fail(row, "物料、主供方、类型或所属分类未能唯一匹配");
            return;
        }
        // 依照目录的一对多映射核实原节点。
        var mapped = nodes.selectOne(Wrappers.lambdaQuery(SrmDirectoryNodeEntity.class)
                .eq(SrmDirectoryNodeEntity::getMaterialCategoryId, item.getCategoryId()));
        if (mapped == null || !mapped.getCategoryId().equals(category.getId())) {
            fail(row, "物料原节点与规范分类不匹配");
            return;
        }
        row.setResolvedId(item.getId());
        row.setTargetVersion(item.getVersion());
        try {
            // 合并、在审及既有来源冲突由物料域判断。
            materialOrigin(row, false);
        } catch (BusinessException rejection) {
            fail(row, "请核对物料导入权限、原系统标识和变更状态");
        }
    }

    /** 标明来源系统避免跨系统编号碰撞 -> 仅物料域能写历史来源字段。 */
    private void materialOrigin(SrmMigrationLineEntity row, boolean save) {
        // 不写历史订单、采购价格、供方或分类。
        materials.importOrigin(row.getResolvedId(), row.getSourceSystem().name() + "/" + row.getSourceId(),
                row.getSource().getPurchaseUnitText(), row.getSource().getCategoryAlias(), save);
    }

    /** 逐列复核本行已提供的源字段 -> 无权列不得通过异常提示或派生结果反推。 */
    private boolean readable(SrmMigrationSourceBO source) {
        return checkColumns(source, false);
    }

    /** 按真实输入列构造授权集合 -> 新增逐列拒绝或判断全部来源是否可见。 */
    private boolean checkColumns(SrmMigrationSourceBO source, boolean create) {
        // 以明确提供的属性为准，显式布尔否和零都属于有效输入。
        var keys = new ArrayList<String>();
        if (source.getSourceId() != null) keys.add("sourceId");
        if (source.getSourceTime() != null) keys.add("sourceTime");
        if (source.getTargetId() != null) keys.add("targetId");
        if (source.getArchiveId() != null) keys.add("archiveId");
        if (source.getCategoryId() != null) keys.add("categoryId");
        if (source.getOwnerId() != null) keys.add("ownerId");
        if (source.getCode() != null) keys.add("code");
        if (source.getName() != null) keys.add("name");
        if (source.getMainName() != null) keys.add("mainName");
        if (source.getFirstName() != null) keys.add("firstName");
        if (source.getPrimaryFlag() != null) keys.add("primaryFlag");
        if (source.getCooperationState() != null) keys.add("cooperationState");
        if (source.getGrade() != null) keys.add("grade");
        if (source.getInvoice() != null) keys.add("invoice");
        if (source.getEvidence() != null) keys.add("evidence");
        if (source.getScores() != null) keys.add("scores");
        if (source.getUnreadable() != null) keys.add("unreadable");
        if (source.getWholeOnly() != null) keys.add("wholeOnly");
        if (source.getErpId() != null) keys.add("erpId");
        if (source.getCreditCode() != null) keys.add("creditCode");
        if (source.getPurchaseUnitText() != null) keys.add("purchaseUnitText");
        if (source.getCategoryAlias() != null) keys.add("categoryAlias");
        if (!create) return keys.stream().allMatch(key -> fields.canView(RESOURCE, key));
        keys.forEach(key -> fields.requireEdit(CREATE, key));
        return true;
    }

    /** 复核当前引用权限 -> 校验有独立范围的人员和物料 -> 复核开放应用的原始路径。 */
    private boolean accessible(SrmMigrationLineEntity row) {
        // 只用原始资料定位，不因历史曾有权就保留访问。
        var source = row.getSource();
        var type = row.getObjectType();
        if (type == MigrationObject.PERSON) {
            // 账户匹配仅对可查人员执行。
            return canReadPeople() && fields.canView("systemUser", "username")
                    && (source.getTargetId() == null || employee(source.getTargetId()) != null);
        }
        if (type == MigrationObject.CATEGORY) return canReadDirectory();
        // 依据已存主档身份，绝不采信给定名称或低权限身份。
        var id = type == MigrationObject.SUPPLIER || type == MigrationObject.FACTORY
                ? source.getTargetId() : source.getArchiveId();
        var target = archive(id);
        if (target == null) return false;
        var role = PartnerArchiveEnum.fromValue(target.getArchiveType());
        if (role == null || !archives.canReference(role) || !fields.canView(role.getFieldResourceCode(), "code")) return false;
        var part = role == PartnerArchiveEnum.SUPPLIER ? "supplier" : "factory";
        RequestUtil.requireOpenRoute("GET /openapi/partner/" + part + "/page");
        if (type == MigrationObject.SUPPLIER || type == MigrationObject.FACTORY) {
            // 原信用代码和外部号也需对应授权。
            RequestUtil.requireOpenRoute("GET /openapi/srm/profile/page");
            return granted("srm:profile:query") && fields.canView("srmProfile", "invoiceAbility")
                    && (source.getCreditCode() == null || fields.canView(role.getFieldResourceCode(), "creditCode"))
                    && (source.getErpId() == null || fields.canView(role.getFieldResourceCode(), "erpId"));
        }
        if (type == MigrationObject.ACCOUNT) {
            // 账户仅用主键，不读取银行资料。
            RequestUtil.requireOpenRoute("GET /openapi/partner/" + part + "/{id}/accounts");
            return granted("partner:" + part + ":accountQuery");
        }
        if (type == MigrationObject.HISTORY) return true;
        if (!canReadDirectory()) return false;
        if (type == MigrationObject.MATERIAL) {
            // 物料主供方必须是供应商身份。
            return role == PartnerArchiveEnum.SUPPLIER && materialItem(source) != null;
        }
        // 组合主次和状态均参与差异。
        RequestUtil.requireOpenRoute("GET /openapi/srm/relation/page");
        if (!granted("srm:relation:query") || !visible("srmRelation", "archiveId", "categoryId",
                "primaryFlag", "cooperationState", "enabled")) return false;
        if (type == MigrationObject.RELATION) {
            return fields.canView("srmRelation", "ownerId") && canReadPeople()
                    && (source.getOwnerId() == null || employee(source.getOwnerId()) != null);
        }
        // 评分历史与等级独立授权。
        RequestUtil.requireOpenRoute("GET /openapi/srm/score/page");
        return type == MigrationObject.SCORE ? canReadScore()
                : granted(RECONCILE) && granted("srm:score:query") && fields.canView("srmScore", "effectiveGrade");
    }

    /** 以面辅料实际字段限制入口 -> 复核来源路由 -> 按档案范围读取主供与原树节点。 */
    private MaterialItemEntity materialItem(SrmMigrationSourceBO source) {
        // 原始类型只是筛选条件，目标档案实际类型必须与之相符。
        if (source.getTargetId() == null) return null;
        var kind = MaterialArchive.of(ProfileEnum.Supply.TRIM.getDesc().equals(source.getMainName()));
        if (!granted(kind.permission + "query") || !visible(kind.resource, "supplierName", "categoryId")) return null;
        RequestUtil.requireOpenRoute(kind.accessory() ? "GET /openapi/material/accessory/page" : "GET /openapi/material/item/page");
        var query = materials.lambdaQuery().select(MaterialItemEntity::getId, MaterialItemEntity::getCategoryId,
                        MaterialItemEntity::getSupplierId, MaterialItemEntity::getVersion)
                .eq(MaterialItemEntity::getId, source.getTargetId()).eq(MaterialItemEntity::getAccessoryFlag, kind.accessory());
        return scopes.query(query, kind.scope, MaterialItemEntity::getDepartmentId).one();
    }

    /** 校验人员查询及可见字段 -> 只有授权员工可用于匹配。 */
    private boolean canReadPeople() {
        // 仅按执行人有权查看的业务关联人员匹配，不向应用开放系统管理路径。
        return granted("system:user:query") && visible("systemUser", "realName", "disabledFlag");
    }

    /** 按可信员工主键与范围查询 -> 只认启用且有组织归属的账号。 */
    private UserEntity employee(Long id) {
        if (id == null) return null;
        // 不用姓名模糊搜索，拒绝离职或失效账号。
        var query = users.lambdaQuery().select(UserEntity::getId, UserEntity::getUsername)
                .eq(UserEntity::getId, id).eq(UserEntity::getDeleted, DeletedEnum.NOT_DELETED.getValue())
                .eq(UserEntity::getDisabledFlag, false).isNotNull(UserEntity::getDepartmentId);
        return scopes.query(query, DataScopeTypeEnum.USER, UserEntity::getDepartmentId, UserEntity::getId).one();
    }

    /** 读取档案核对所需最小列 -> 由调用端核实真实身份与字段授权。 */
    private PartnerArchiveEntity archive(Long id) {
        if (id == null) return null;
        // 不读取账户、联系方式与证照。
        return archives.lambdaQuery().select(PartnerArchiveEntity::getId, PartnerArchiveEntity::getArchiveType,
                        PartnerArchiveEntity::getCode, PartnerArchiveEntity::getName, PartnerArchiveEntity::getCreditCode,
                        PartnerArchiveEntity::getErpId, PartnerArchiveEntity::getVersion)
                .eq(PartnerArchiveEntity::getId, id).one();
    }

    /** 核对目录及完整路径权限 -> 拒绝未授权的原名比对。 */
    private boolean canReadDirectory() {
        RequestUtil.requireOpenRoute("GET /openapi/srm/directory/page");
        return granted("srm:directory:query") && visible("srmDirectory", "mainName", "firstName", "name", "code", "enabled");
    }

    /** 以规范末级主键定位 -> 只接受可选目录。 */
    private SrmDirectoryEntity directory(Long id) {
        if (id == null) return null;
        return categories.lambdaQuery().select(SrmDirectoryEntity::getId, SrmDirectoryEntity::getName,
                        SrmDirectoryEntity::getCode, SrmDirectoryEntity::getMainName, SrmDirectoryEntity::getFirstName,
                        SrmDirectoryEntity::getVersion)
                .eq(SrmDirectoryEntity::getId, id).eq(SrmDirectoryEntity::getEnabled, true).one();
    }

    /** 核对原始评分查看 -> 同时要求组权限与分值权限。 */
    private boolean canReadScore() {
        return granted("srm:score:query") && visible("srmScore", "items", "score");
    }

    /** 区分旧衣智对账与普通迁移 -> 仅对账执行时读取公司开关，不创建外部连接。 */
    private void requireReconciliationEnabled(MigrationObject type) {
        if (type == MigrationObject.RECONCILE) {
            // 未配置视为关闭，允许按原查询权限查看已登记的记录。
            check(rules.enabled(SrmSwitchEnum.RECONCILIATION.getValue()), "本公司未启用对账任务，请先在供应商规则中启用");
        }
    }

    /** 读取当前字段权 -> 任何一个比对字段不可见时整组拒绝。 */
    private boolean visible(String resource, String... keys) {
        return List.of(keys).stream().allMatch(key -> fields.canView(resource, key));
    }

    /** 获取本次会话有效授权 -> 校验独立动作。 */
    private static boolean granted(String permission) {
        var user = RequestUtil.getRequestUser();
        var grants = RequestUtil.getUserPermission();
        return user != null && (Boolean.TRUE.equals(user.getAdministratorFlag())
                || grants != null && grants.getPermissionList() != null && grants.getPermissionList().contains(permission));
    }

    /** 核对原文 -> 首尾空白、特殊字符、长码均保留原值等待处理。 */
    static boolean validCode(String code) {
        return StringUtils.isNotBlank(code) && code.equals(code.strip()) && code.length() <= CODE_LIMIT
                && !StringUtils.containsAny(code, '/', '*', '?', '~');
    }

    /** 原标志有明确凭据时按是或否解释 -> 其余统一待确认。 */
    static ProfileEnum.Ability invoice(String value, String evidence) {
        if (StringUtils.isBlank(evidence)) return ProfileEnum.Ability.UNKNOWN;
        if ("1".equals(value)) return ProfileEnum.Ability.YES;
        if ("0".equals(value)) return ProfileEnum.Ability.NO;
        return ProfileEnum.Ability.UNKNOWN;
    }

    /** 核对固定十项 -> 验证零至十分及一位小数，缺项绝不反推。 */
    static boolean validScores(Map<String, BigDecimal> values) {
        return values != null && values.keySet().equals(SCORE_KEYS)
                && values.values().stream().allMatch(v -> v != null && v.signum() >= 0
                && v.compareTo(BigDecimal.TEN) <= 0 && v.scale() <= 1);
    }

    /** 识别组合级停供 -> 整档目标无法无损表达时仅列差异。 */
    static boolean cannotRepresent(CooperationState state, Boolean wholeOnly) {
        return Boolean.TRUE.equals(wholeOnly)
                && (state == CooperationState.PAUSED || state == CooperationState.ELIMINATED);
    }

    /** 权限不足 -> 返回统一拒绝码而不带敏感原值。 */
    private static void require(boolean allowed) {
        if (!allowed) {
            log.error("供应商迁移 - 访问拒绝, userId: {}", RequestUtil.getRequestUserId());
            throw new BusinessException(UserErrorCode.NO_PERMISSION);
        }
    }

    /** 条件失效 -> 拒绝并回滚当前事务。 */
    private static void check(boolean valid, String message) {
        if (!valid) throw rejected(message);
    }

    /** 记录不含源资料的业务提示 -> 返回参数冲突异常。 */
    private static BusinessException rejected(String message) {
        log.error("供应商迁移 - 拒绝处理, reason: {}", message);
        return new BusinessException(UserErrorCode.PARAM_ERROR, message);
    }
}
