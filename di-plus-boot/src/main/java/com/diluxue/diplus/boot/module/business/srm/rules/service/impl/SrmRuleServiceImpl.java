package com.diluxue.diplus.boot.module.business.srm.rules.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.domain.SystemEnvironment;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.enumeration.SystemEnvironmentEnum;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import org.springframework.beans.factory.annotation.Value;
import com.diluxue.diplus.boot.module.system.position.domain.entity.PositionEntity;
import com.diluxue.diplus.boot.module.system.position.service.PositionService;
import com.diluxue.diplus.boot.module.system.role.service.UserRoleService;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.vo.SrmRouteVO;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.dto.SrmRuleQueryDTO;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.dto.SrmRuleAddDTO;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.dto.SrmRuleActionDTO;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.dto.SrmSettingsUpdateDTO;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.dto.SrmSwitchUpdateDTO;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.vo.SrmRuleVO;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.vo.SrmSettingsVO;
import com.diluxue.diplus.boot.module.business.srm.rules.constant.SrmGradeEnum;
import com.diluxue.diplus.boot.module.business.srm.rules.constant.SrmRuleStatusEnum;
import com.diluxue.diplus.boot.module.business.srm.rules.constant.SrmSwitchEnum;
import com.diluxue.diplus.boot.module.business.srm.rules.dao.SrmRuleDao;
import com.diluxue.diplus.boot.module.business.srm.rules.dao.SrmSettingsDao;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.bo.SrmRuleItemBO;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.bo.SrmRuleGradeBO;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.bo.SrmRegradeBO;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.bo.SrmCenterBO;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.bo.SrmSwitchBO;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.entity.SrmSettingsEntity;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.entity.SrmRuleEntity;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.vo.SrmGradeVO;
import com.diluxue.diplus.boot.module.business.srm.rules.service.SrmRuleService;
import com.diluxue.diplus.boot.module.system.department.domain.entity.DepartmentEntity;
import com.diluxue.diplus.boot.module.system.department.service.DepartmentService;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;
import java.util.function.Function;

/**
 * 单公司规则发布与评分。生效时由评分域同步重算，任何写入失败都会撤回版本切换。
 * @author Codex
 * @since 2026/12/29
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class SrmRuleServiceImpl extends ServiceImpl<SrmRuleDao, SrmRuleEntity> implements SrmRuleService, PageRecords.ReferenceSource {
    /** 评分及公司设置的共享资源。 */
    private static final String RESOURCE = "srmRules";
    /** 评分表与审批中心使用固定英文编码。 */
    private static final String DEV = "DEV";
    /** 供应链可以对部分项目进行验证。 */
    private static final String SUPPLY = "SUPPLY";
    /** 开发项目不可移入供应链。 */
    private static final Set<String> DEV_CODES = Set.of("ypjq", "sjjg", "pz", "kfnl");
    /** 六项供应链评分的系统标识。 */
    private static final Set<String> SUPPLY_CODES = Set.of("zl", "jq", "scjg", "cnbz", "xyph", "sclhx");
    /** 权重按百分数传递。 */
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    /** 新组合尚未完成双中心首评时只按初始化分判断暂定等级。 */
    private static final BigDecimal INITIAL = BigDecimal.valueOf(6);
    /** 公司通用兜底规则。 */
    private static final String COMPANY = "COMPANY";
    /** 规范主分类限定范围，其他分类不自动匹配。 */
    private static final Set<String> CATEGORIES = Set.of("面料", "辅料", "加工厂");
    /** 公司审批节点由有权管理员维护，提示不包含人员信息。 */
    private static final String APPROVAL_SETTINGS = "，请联系管理员在「供应商配置 → 组织与周期」中设置";

    private final SrmSettingsDao settings;
    private final PageDesignService design;
    private final FieldAccess access;
    private final ApplicationEventPublisher events;
    private final UserService users;
    private final DepartmentService departments;
    private final SystemEnvironment environment;
    private final PositionService positions;
    private final UserRoleService userRoles;

    /** 默认关闭，仅本地开发服务显式启用。 */
    @Value("${diplus.srm.admin-trial:false}")
    private boolean trialEnabled;

    /** 先限制开发服务与管理端登录，再按本次请求的真实角色确认演练资格。 */
    @Override
    public boolean adminTrial() {
        // 不允许测试服、生产、后台任务和开放平台借用管理员身份。
        if (!trialEnabled || environment.getCurrentEnvironment() != SystemEnvironmentEnum.DEV
                || environment.isProd() || RequestUtil.getInterfaceEntry() != ApiEntryEnum.ADMIN
                || RequestUtil.getOpenAccount() != null) {
            return false;
        }
        // 超级管理员和系统管理员角色共用相同的本人限制。
        var actor = RequestUtil.getRequestUser();
        if (actor == null || actor.getId() == null || actor.getUserType() != UserTypeEnum.ADMIN_USER) {
            return false;
        }
        if (Boolean.TRUE.equals(actor.getAdministratorFlag())) {
            return true;
        }
        // 使用登录态校验后的角色编码，不能用角色名称或请求参数推断。
        var permission = RequestUtil.getUserPermission();
        return permission != null && permission.getRoleList() != null && permission.getRoleList().contains("ADMIN");
    }


    /** 声明评分规则版本主档来源，不读取审批设置和评分明细。 */
    @Override
    public Set<PageModule> referenceModules() {
        // 仅登记本服务原有的动态字段资源。
        return Set.of(PageModule.srmRules);
    }

    /**
     * 复核查询权 -> 使用公司共享主表按请求主键批量取交集，不读取审批设置和评分明细。
     *
     * @param module 评分规则版本来源
     * @param ids 引用入口已校验并去重的本地主键
     * @return 仍存在且可见的评分规则版本主键
     * @throws BusinessException 来源不匹配或缺少查询权限
     */
    @Override
    public List<Long> referenceIds(PageModule module, List<Long> ids) {
        // 与原详情共用查询权，空列表仅核验访问资格。
        if (module != PageModule.srmRules || !permitted(module.queryPermission())) {
            log.error("评分规则 - 无权读取引用, userId: {}", RequestUtil.getRequestUserId());
            throw new BusinessException(UserErrorCode.NO_PERMISSION);
        }
        if (ids.isEmpty()) return List.of();
        // 一次只查询主键，不读取审批设置和评分明细。
        return super.list(Wrappers.lambdaQuery(SrmRuleEntity.class)
                        .select(SrmRuleEntity::getId).in(SrmRuleEntity::getId, ids))
                .stream().map(SrmRuleEntity::getId).toList();
    }

    /** 组装固定筛选 -> 校验表头与动态字段 -> 分页后批量回填。 */
    @Override
    public PageResult<SrmRuleVO> queryPage(SrmRuleQueryDTO query) {
        // 列表不载入多维评分标准，详情与试算才取。
        var wrapper = Wrappers.lambdaQuery(SrmRuleEntity.class)
                .select(SrmRuleEntity::getId, SrmRuleEntity::getVersion, SrmRuleEntity::getName, SrmRuleEntity::getScope,
                        SrmRuleEntity::getEffectiveDate, SrmRuleEntity::getVersionNo, SrmRuleEntity::getDevWeight,
                        SrmRuleEntity::getSupplyWeight, SrmRuleEntity::getMinCoverage, SrmRuleEntity::getStatus,
                        SrmRuleEntity::getReason, SrmRuleEntity::getPublishedTime, SrmRuleEntity::getCreateTime)
                .like(query.getName() != null && !query.getName().isBlank(), SrmRuleEntity::getName, query.getName())
                .eq(query.getScope() != null && !query.getScope().isBlank(), SrmRuleEntity::getScope, query.getScope());
        // 按已登记字段选择实际数据库列。
        PageUtil.applyHeaders(query, wrapper, Map.of("name", SrmRuleEntity::getName, "scope", SrmRuleEntity::getScope,
                "status", SrmRuleEntity::getStatus, "versionNo", SrmRuleEntity::getVersionNo,
                "devWeight", SrmRuleEntity::getDevWeight, "supplyWeight", SrmRuleEntity::getSupplyWeight,
                "minCoverage", SrmRuleEntity::getMinCoverage, "effectiveDate", SrmRuleEntity::getEffectiveDate,
                "createTime", SrmRuleEntity::getCreateTime, "publishedTime", SrmRuleEntity::getPublishedTime));
        // 动态条件在数据库分页前生效。
        wrapper.orderByDesc(SrmRuleEntity::getCreateTime, SrmRuleEntity::getVersionNo);
        design.restrict(wrapper, RESOURCE, query.getExtensionFilter());
        // 复用项目分页上限及返回格式。
        Page<SrmRuleEntity> page = super.page(PageUtil.convert2PageQuery(query), wrapper);
        // 批量读取主记录可见说明列。
        List<SrmRuleVO> rows = BeanUtil.copyList(page.getRecords(), SrmRuleVO.class);
        design.fill(RESOURCE, rows);
        return PageUtil.convert2PageResult(page, rows);
    }

    /** 按主键查完整版本 -> 读取授权动态说明。 */
    @Override
    public SrmRuleVO queryDetail(Long id) {
        // 公司共享版本，仍由字段授权裁剪。
        SrmRuleEntity entity = super.getById(id);
        if (entity == null) {
            throw error("评分规则不存在");
        }
        // 只读输出与持久化实体分离。
        SrmRuleVO row = BeanUtil.copy(entity, SrmRuleVO.class);
        design.fill(RESOURCE, List.of(row));
        return row;
    }

    /** 检查子表授权与计算约束 -> 分配唯一版本序号 -> 主表、动态字段同事务保存。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.SRM_RULES_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "新建评分规则版本")
    public Long create(SrmRuleAddDTO input) {
        // 主表新增与读取独立授权，复制版本前必须能读取对应业务值。
        for (String column : List.of("name", "scope", "effectiveDate", "devWeight", "supplyWeight",
                "minCoverage", "items", "grades")) {
            requireCreation(RESOURCE, column);
        }
        // 新版本须完整创建所有评分项与门槛，不继承任何看不见的历史业务值。
        for (String column : List.of("code", "name", "center", "required", "sort", "description", "weight")) {
            requireCreation("srmRuleItem", column);
        }
        for (String column : List.of("grade", "total", "dev", "supply")) {
            requireCreation("srmRuleGrade", column);
        }
        // 跨项总和和门槛顺序不能只靠单项 Bean Validation。
        String fault = ruleFault(BeanUtil.copy(input, SrmRuleVO.class));
        if (fault != null) {
            throw error(fault);
        }
        // 仅新增版本，历史项目和标准不原地更新。
        SrmRuleEntity row = BeanUtil.copy(input, SrmRuleEntity.class);
        row.setItems(input.getItems().stream().sorted(Comparator.comparing(SrmRuleItemBO::getSort)).toList());
        row.setGrades(ordered(input.getGrades()));
        row.setStatus(SrmRuleStatusEnum.DRAFT.name());
        row.setVersion(0);
        // 锁定上一版本序号。首笔并发由唯一约束最终拦截。
        SrmRuleEntity latest = super.lambdaQuery().select(SrmRuleEntity::getVersionNo)
                .orderByDesc(SrmRuleEntity::getVersionNo).last("LIMIT 1 FOR UPDATE").one();
        row.setVersionNo(latest == null ? 1 : latest.getVersionNo() + 1);
        // 同一事务内先校验主字段，再写动态说明。
        design.validateRequired(RESOURCE, input, null);
        RequestUtil.verifyCurrentSession();
        if (!super.save(row)) {
            throw error("评分版本保存失败");
        }
        design.save(RESOURCE, row.getId(), input.getExtensions(), true);
        log.info("供应商规则 - 创建版本, ruleId: {}", row.getId());
        return row.getId();
    }

    /** 先复核创建权限 -> 再核对原值可见性，避免保存被裁剪的版本。 */
    private void requireCreation(String resource, String column) {
        access.requireEdit(resource + "Create", column);
        if (!access.canView(resource, column)) {
            throw error("新增版本需要所有规则项目及门槛的查看权限");
        }
    }

    /** 取候选规则 -> 只读重算并返回样本。 */
    @Override
    public SrmRuleVO trial(SrmRuleActionDTO input) {
        // 试算不更新任何当前评分或规则。
        return process(input, false, false);
    }

    /** 复核规则和旧版本 -> 同步重算 -> 一起提交或回滚。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.SRM_RULES_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].id", operation = "发布评分规则")
    public SrmRuleVO publish(SrmRuleActionDTO input) {
        // 发布可独立授权，和手工重跑区分。
        return process(input, true, true);
    }

    /** 复核当前有效版本 -> 重跑所有有效组合 -> 增加操作版本防止重复提交。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.SRM_RULES_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].id", operation = "重算生效等级")
    public SrmRuleVO rerun(SrmRuleActionDTO input) {
        // 仅采用当前已生效规则集。
        return process(input, true, false);
    }

    /** 校验锁定版本 -> 写入时先处理状态 -> 触发同步事件 -> 收齐反馈后输出可见样本。 */
    private SrmRuleVO process(SrmRuleActionDTO input, boolean persist, boolean publish) {
        // 试算输入只能用于单独试算，禁止假借发布或重跑提交任意新分。
        access.requireEdit(RESOURCE, "reason");
        if (input.getScores() != null && (persist || !access.canView(RESOURCE, "simulation")
                || !access.canView(RESOURCE, "items") || !access.canView("srmRuleItem", "code"))) {
            throw error("当前操作不允许输入试算分值");
        }
        // 统一锁定顺序，避免同一范围的两次发布交叉生效。
        if (persist) {
            super.lambdaQuery().select(SrmRuleEntity::getId).orderByDesc(SrmRuleEntity::getVersionNo)
                    .last("LIMIT 1 FOR UPDATE").one();
        }
        // 读取当前版本，不信任客户端传回的得分或状态。
        SrmRuleEntity current = super.lambdaQuery().eq(SrmRuleEntity::getId, input.getId())
                .last(persist, "FOR UPDATE").one();
        if (current == null || !input.getVersion().equals(current.getVersion())) {
            throw error("规则已变化，请刷新后重试");
        }
        // 发布、重跑和试算都按完整持久化版本重算。
        SrmRuleVO rule = BeanUtil.copy(current, SrmRuleVO.class);
        String problem = ruleFault(rule);
        if (problem != null) {
            throw error(problem);
        }
        if (persist) {
            // 切换与评分域数据库写入处于同一事务。尚未提交的版本不会向其他请求暴露。
            RequestUtil.verifyCurrentSession();
            switchVersion(current, publish, input.getReason());
            rule = BeanUtil.copy(current, SrmRuleVO.class);
        } else if (input.getScores() != null) {
            // 试算单独提交的样例不引用任何供方资料。
            rule.setSimulation(calculate(rule, input.getScores(), "YES", false, null));
        }
        // 监听者须在返回前同步完成全部有效组合；缺监听不能误报成功。
        SrmRegradeBO event = new SrmRegradeBO(persist && !publish ? null : rule, persist);
        events.publishEvent(event);
        if (!event.isCompleted()) {
            throw error("评分重算未完成，未切换版本");
        }
        // 仅取评分端已裁剪后的统计与差异样本。
        rule.setAffected(event.getAffected());
        rule.setUpgraded(event.getUpgraded());
        rule.setDowngraded(event.getDowngraded());
        rule.setSuspended(event.getSuspended());
        rule.setSamples(event.getSamples());
        log.info("供应商规则 - 完成重算, ruleId: {}", input.getId());
        return rule;
    }

    /** 校验目标状态 -> 归档同范围前版 -> 条件更新当前记录并复核影响行数。 */
    private void switchVersion(SrmRuleEntity current, boolean publish, String reason) {
        // 发布只可操作草稿，重跑只可操作在用规则。
        String expected = publish ? SrmRuleStatusEnum.DRAFT.name() : SrmRuleStatusEnum.ACTIVE.name();
        if (!expected.equals(current.getStatus())) {
            throw error("规则状态已变化或操作不适用");
        }
        if (publish) {
            if (current.getEffectiveDate().isAfter(DateUtil.today())) {
                throw error("尚未到生效日期，请到期后发布");
            }
            // 当前生效范围唯一，旧版归档只动状态，不覆盖评分标准及发布依据。
            SrmRuleEntity old = super.lambdaQuery().select(SrmRuleEntity::getId, SrmRuleEntity::getVersion,
                            SrmRuleEntity::getVersionNo)
                    .eq(SrmRuleEntity::getScope, current.getScope()).eq(SrmRuleEntity::getStatus, SrmRuleStatusEnum.ACTIVE.name())
                    .last("FOR UPDATE").one();
            if (old != null) {
                // 迟到的旧草稿不能覆盖已发布的新版本。回退时复制历史配置另发新版。
                if (old.getVersionNo() >= current.getVersionNo()) {
                    throw error("同范围已有更新版本生效，请复制为新版本并重新试算");
                }
                // 条件带旧状态，锁版本由 MP 自动更新。
                SrmRuleEntity archive = new SrmRuleEntity();
                archive.setVersion(old.getVersion());
                archive.setStatus(SrmRuleStatusEnum.ARCHIVED.name());
                if (!super.lambdaUpdate().eq(SrmRuleEntity::getId, old.getId()).eq(SrmRuleEntity::getStatus,
                        SrmRuleStatusEnum.ACTIVE.name()).update(archive)) {
                    throw error("旧版规则已变化");
                }
            }
        }
        // 仅更新变更列，避免发布者的读取权限影响原始规则明细。
        SrmRuleEntity patch = new SrmRuleEntity();
        patch.setVersion(current.getVersion());
        if (publish) {
            patch.setStatus(SrmRuleStatusEnum.ACTIVE.name());
            patch.setReason(reason);
            patch.setPublishedTime(DateUtil.now());
        }
        if (!super.lambdaUpdate().eq(SrmRuleEntity::getId, current.getId()).eq(SrmRuleEntity::getStatus, expected).update(patch)) {
            throw error("评分版本已变化，请重新试算");
        }
        // 返回新并发版本，便于后续独立发起重跑。
        current.setVersion(patch.getVersion());
        if (publish) {
            current.setPublishedTime(patch.getPublishedTime());
            current.setReason(patch.getReason());
            current.setStatus(patch.getStatus());
        }
    }

    /** 使用公司生效版本 -> 按主分类精确匹配。 */
    @Override
    public SrmRuleVO match(String mainName) {
        // 常规评分不附带假设版本。
        return match(mainName, null);
    }

    /** 确认分类 -> 查询同类别、同角色及公司规则 -> 对同范围模拟替换后依序命中。 */
    @Override
    public SrmRuleVO match(String mainName, SrmRuleVO candidate) {
        if (mainName == null || !CATEGORIES.contains(mainName)) {
            return null;
        }
        // 供货角色取规范主分类，不根据供方名称推测。
        List<String> scopes = List.of(mainName, "加工厂".equals(mainName) ? "FACTORY" : "SUPPLIER", COMPANY);
        // 当前生效唯一约束保证同一范围只会出现一个版本。
        List<SrmRuleEntity> versions = super.lambdaQuery().eq(SrmRuleEntity::getStatus, SrmRuleStatusEnum.ACTIVE.name())
                .in(SrmRuleEntity::getScope, scopes).list();
        for (String scope : scopes) {
            if (candidate != null && scope.equals(candidate.getScope())) {
                return candidate;
            }
            for (SrmRuleEntity version : versions) {
                if (scope.equals(version.getScope())) {
                    return BeanUtil.copy(version, SrmRuleVO.class);
                }
            }
        }
        return null;
    }

    /** 先核身份和开票 -> 核算两中心覆盖 -> 取三项同时达标的最高等级。 */
    @Override
    public SrmGradeVO calculate(SrmRuleVO rule, Map<String, BigDecimal> scores, String invoiceAbility,
                                boolean initialized, String invalidReason) {
        // 身份冲突优先于开票，避免将多解供方误降为 E。
        SrmGradeVO result = new SrmGradeVO();
        if (invalidReason != null && !invalidReason.isBlank()) {
            return outcome(result, null, "PAUSED", invalidReason);
        }
        // 开票待确认不能等同于明确不可开票。
        boolean forced = "NO".equals(invoiceAbility);
        // 开票为否保持强制 E，但仍尽量展示有效原分。规则损坏不能阻止该强制状态。
        String fault = ruleFault(rule);
        if (fault == null && (scores == null || scores.entrySet().stream().anyMatch(entry ->
                entry.getKey() == null || (!DEV_CODES.contains(entry.getKey()) && !SUPPLY_CODES.contains(entry.getKey()))
                        || entry.getValue() != null && (!valid(entry.getValue(), BigDecimal.TEN)
                        || entry.getValue().stripTrailingZeros().scale() > 1)))) {
            fault = "评分项或分值异常，请检查评分明细";
        }
        if (fault == null) {
            // 各中心用已验证的权重归一，缺失与实际零分不同。
            scoreCenter(rule, scores, DEV, result);
            scoreCenter(rule, scores, SUPPLY, result);
            if (result.getDevScore() != null && result.getSupplyScore() != null) {
                // 综合使用已经保留一位的中心分，最终再四舍五入到两位。
                result.setTotalScore(result.getDevScore().multiply(rule.getDevWeight())
                        .add(result.getSupplyScore().multiply(rule.getSupplyWeight())).divide(HUNDRED, 2, RoundingMode.HALF_UP));
            }
        }
        if (forced) {
            return outcome(result, SrmGradeEnum.E.name(), "FORCED", "不可开票，强制 E");
        }
        if (!"YES".equals(invoiceAbility)) {
            // 保留两个中心的真实分项及审批进度，仅暂停综合判断。
            result.setTotalScore(null);
            return outcome(result, null, "PAUSED", "开票能力待确认，请核实档案");
        }
        if (fault != null) {
            return outcome(result, null, "PAUSED", fault);
        }
        // 初始化不得充当人工验证。暂定等级仅取两个中心的默认六分，保留已完成中心的实际得分。
        if (initialized) {
            result.setTotalScore(INITIAL.setScale(2));
            return grade(rule, result, INITIAL, INITIAL, true);
        }
        if (result.getTotalScore() == null) {
            // 缺项时明确哪一中心需要处理。
            String reason = result.getDevScore() == null ? "开发必填项不完整或已评权重为零" :
                    "供应链必填项不完整、已评权重为零或低于门槛";
            return outcome(result, null, "PENDING", "待评分，" + reason);
        }
        return grade(rule, result, result.getDevScore(), result.getSupplyScore(), false);
    }

    /** 校验权重 -> 核对十项编码和中心 -> 检查六级顺序，异常时返回供修复的原因。 */
    private String ruleFault(SrmRuleVO rule) {
        if (rule == null) {
            return "没有匹配的生效规则，请先发布规则";
        }
        // 新建和发布共用数学约束，读取旧版本时亦不猜测缺失权重。
        if (!valid(rule.getDevWeight(), HUNDRED) || !valid(rule.getSupplyWeight(), HUNDRED)
                || !valid(rule.getMinCoverage(), HUNDRED)
                || rule.getDevWeight().add(rule.getSupplyWeight()).compareTo(HUNDRED) != 0) {
            return "中心权重合计须为100%，最低覆盖须在0%至100%之间";
        }
        if (rule.getItems() == null || rule.getItems().size() != DEV_CODES.size() + SUPPLY_CODES.size()) {
            return "请完整配置十个评分项目";
        }
        // 同一项目必须且只能归属一个中心。
        Set<String> seen = new HashSet<>();
        // 按中心分别累计，禁止互相抵消。
        BigDecimal dev = BigDecimal.ZERO;
        BigDecimal supply = BigDecimal.ZERO;
        for (SrmRuleItemBO item : rule.getItems()) {
            if (item == null || item.getCode() == null || !seen.add(item.getCode()) || !valid(item.getWeight(), HUNDRED)
                    || item.getRequired() == null) {
                return "评分项目重复或权重、必填设置无效";
            }
            if (DEV.equals(item.getCenter()) && DEV_CODES.contains(item.getCode()) && item.getRequired()) {
                dev = dev.add(item.getWeight());
            } else if (SUPPLY.equals(item.getCenter()) && SUPPLY_CODES.contains(item.getCode())) {
                supply = supply.add(item.getWeight());
            } else {
                return "评分中心与项目不匹配或开发项目未设必填";
            }
        }
        if (dev.compareTo(HUNDRED) != 0 || supply.compareTo(HUNDRED) != 0) {
            return "开发与供应链各自的项目权重须分别合计100%";
        }
        // 固定六级，先核合法性与唯一性，再按等级顺序比较而非相信客户端排序。
        if (rule.getGrades() == null || rule.getGrades().size() != SrmGradeEnum.values().length) {
            return "请完整配置六档等级门槛";
        }
        seen.clear();
        for (SrmRuleGradeBO row : rule.getGrades()) {
            if (row == null || row.getGrade() == null || !row.getGrade().matches("[SABCDE]") || !seen.add(row.getGrade())
                    || !valid(row.getTotal(), BigDecimal.TEN) || !valid(row.getDev(), BigDecimal.TEN)
                    || !valid(row.getSupply(), BigDecimal.TEN)) {
                return "等级重复或三项下限超出0至10";
            }
        }
        // 相邻两档综合严格递减，中心分可以持平。
        SrmRuleGradeBO higher = null;
        for (SrmRuleGradeBO row : ordered(rule.getGrades())) {
            if (higher != null && (higher.getTotal().compareTo(row.getTotal()) <= 0
                    || higher.getDev().compareTo(row.getDev()) < 0 || higher.getSupply().compareTo(row.getSupply()) < 0)) {
                return "综合下限须严格递减，中心下限不得高于上一档";
            }
            higher = row;
        }
        // 已确认六个等级完整且值非负，最低一档必须接住任何合法得分。
        return higher.getTotal().signum() == 0 && higher.getDev().signum() == 0 && higher.getSupply().signum() == 0
                ? null : "E级三个下限必须固定为零";
    }

    /** 检查非空与非负 -> 上限允许恰好相等。 */
    private boolean valid(BigDecimal value, BigDecimal maximum) {
        // BigDecimal 比较不受尾随零影响。
        return value != null && value.signum() >= 0 && value.compareTo(maximum) <= 0;
    }

    /** 按枚举顺序排序 -> S 优先、E 最后。 */
    private List<SrmRuleGradeBO> ordered(List<SrmRuleGradeBO> rows) {
        // 不改变申请或持久化实体中的原始输入顺序。
        return rows.stream().sorted(Comparator.comparing(row -> SrmGradeEnum.valueOf(row.getGrade()))).toList();
    }

    /** 只取本中心验证项 -> 统计覆盖与加权和 -> 不满足条件时分值留空。 */
    private void scoreCenter(SrmRuleVO rule, Map<String, BigDecimal> scores, String center, SrmGradeVO result) {
        // 分母仅累计实际已评项目，明确评分为零也纳入。
        BigDecimal coverage = BigDecimal.ZERO;
        // 分子在所有项目累计完成前保持完整精度。
        BigDecimal weighted = BigDecimal.ZERO;
        // 必填项缺失时不能以剩余项目合计代替。
        boolean missing = false;
        for (SrmRuleItemBO item : rule.getItems()) {
            if (!center.equals(item.getCenter())) {
                continue;
            }
            // 只有未验证分数才不计入分母。
            BigDecimal value = scores.get(item.getCode());
            if (value == null) {
                missing |= item.getRequired();
            } else {
                coverage = coverage.add(item.getWeight());
                weighted = weighted.add(value.multiply(item.getWeight()));
            }
        }
        // 覆盖率恰好达到下限即可，零覆盖永远不产生分值。
        boolean dev = DEV.equals(center);
        BigDecimal score = !missing && coverage.signum() > 0 && (dev || coverage.compareTo(rule.getMinCoverage()) >= 0)
                ? weighted.divide(coverage, 1, RoundingMode.HALF_UP) : null;
        if (dev) {
            result.setDevCoverage(coverage);
            result.setDevScore(score);
        } else {
            result.setSupplyCoverage(coverage);
            result.setSupplyScore(score);
        }
    }

    /** 从最高等级逐档比较 -> 首次满足三项门槛则解释距上一档的差距。 */
    private SrmGradeVO grade(SrmRuleVO rule, SrmGradeVO result, BigDecimal dev, BigDecimal supply, boolean initial) {
        // 只展示相邻等级尚未达标的维度。
        SrmRuleGradeBO higher = null;
        for (SrmRuleGradeBO row : ordered(rule.getGrades())) {
            if (result.getTotalScore().compareTo(row.getTotal()) >= 0 && dev.compareTo(row.getDev()) >= 0
                    && supply.compareTo(row.getSupply()) >= 0) {
                if (initial) {
                    return outcome(result, row.getGrade(), "INITIAL", "初始化，待双中心首次评分");
                }
                // 综合达标也要指出单中心短板，最高档没有晋级差额。
                String reason = "三项达到 " + row.getGrade() + " 级标准";
                if (higher != null) {
                    // 只保留正差额，不返回负数或零。
                    List<String> gaps = new ArrayList<>();
                    gap(gaps, "综合", higher.getTotal(), result.getTotalScore());
                    gap(gaps, "开发", higher.getDev(), dev);
                    gap(gaps, "供应链", higher.getSupply(), supply);
                    reason = "升 " + higher.getGrade() + " 还差" + String.join("、", gaps);
                }
                return outcome(result, row.getGrade(), "AUTO", reason);
            }
            higher = row;
        }
        return outcome(result, null, "PAUSED", "等级下限异常，请检查规则");
    }

    /** 计算差额 -> 仅记录未达标的维度。 */
    private void gap(List<String> gaps, String label, BigDecimal target, BigDecimal value) {
        if (target.compareTo(value) > 0) {
            // 保留有效小数，避免展示多余尾零。
            gaps.add(label + " " + target.subtract(value).stripTrailingZeros().toPlainString() + " 分");
        }
    }

    /** 写入来源和解释 -> 同步自动及生效等级，不提供人工覆盖。 */
    private SrmGradeVO outcome(SrmGradeVO result, String grade, String source, String reason) {
        // 暂停和待评时两类等级均为空。
        result.setAutoGrade(grade);
        result.setEffectiveGrade(grade);
        result.setSource(source);
        result.setReason(reason);
        return result;
    }

    /** 取最新配置 -> 复核组织和人员可见范围 -> 返回可维护的关联键。 */
    @Override
    public SrmSettingsVO querySettings() {
        // 组织与开关独立更新，共用同一版本防止覆盖彼此的并发修改。
        SrmSettingsEntity current = latest(false);
        SrmSettingsVO row = BeanUtil.copy(current.getCenters(), SrmSettingsVO.class);
        BeanUtil.copyProperties(current.getSwitches(), row);
        row.setId(current.getId());
        row.setVersion(current.getVersion());
        row.setReason(current.getReason());
        // 提示当前请求的可用办理方式，不改变公司的配置。
        row.setAdminTrial(adminTrial());
        // 不返回范围外人员关联键。某一组存在不可见人员时整组不可编辑，避免误删。
        Map<Long, String> names = permitted("system:user:query")
                ? users.visibleNames(staff(current.getCenters())) : Map.of();
        Set<Long> visible = names.keySet();
        if (!visible.isEmpty() && access.canView(RESOURCE, "routes")) {
            row.setRoutes(routes(current.getCenters(), names));
        }
        if (!visible.containsAll(row.getDevScorerIds())) {
            row.setDevScorerIds(null);
        }
        if (!visible.containsAll(row.getSupplyScorerIds())) {
            row.setSupplyScorerIds(null);
        }
        if (row.getDevApproverId() != null && !visible.contains(row.getDevApproverId())) {
            row.setDevApproverId(null);
        }
        if (row.getSupplyApproverId() != null && !visible.contains(row.getSupplyApproverId())) {
            row.setSupplyApproverId(null);
        }
        if (row.getFirstDirectorId() != null && !visible.contains(row.getFirstDirectorId())) {
            row.setFirstDirectorId(null);
        }
        if (row.getSecondDirectorId() != null && !visible.contains(row.getSecondDirectorId())) {
            row.setSecondDirectorId(null);
        }
        if (row.getFinanceId() != null && !visible.contains(row.getFinanceId())) {
            row.setFinanceId(null);
        }
        if (row.getSuccessorId() != null && !visible.contains(row.getSuccessorId())) {
            row.setSuccessorId(null);
        }
        if (!permitted("system:department:query")) {
            row.setDevDepartmentId(null);
            row.setSupplyDepartmentId(null);
        }
        return row;
    }

    /** 按评分员来源授权取可读用户 -> 按中心查指定审批人 -> 只展示有效路由或匿名错误。 */
    private List<SrmRouteVO> routes(SrmCenterBO centers, Map<Long, String> names) {
        // 两个中心的人员可见性单独授权。
        List<SrmRouteVO> result = new ArrayList<>();
        Map<SrmRouteVO, Long> managers = new HashMap<>();
        for (String center : List.of(DEV, SUPPLY)) {
            boolean dev = DEV.equals(center);
            if (!access.canView(RESOURCE, dev ? "devScorerIds" : "supplyScorerIds")) {
                continue;
            }
            // 只匹配可见评分员，避免间接展示其他人员资料。
            List<Long> ids = (dev ? centers.getDevScorerIds() : centers.getSupplyScorerIds())
                    .stream().filter(names::containsKey).toList();
            if (ids.isEmpty()) {
                continue;
            }
            Long root = dev ? centers.getDevDepartmentId() : centers.getSupplyDepartmentId();
            Set<Long> scope = departmentScope(root, dev ? centers.getDevIncludeChildren() : centers.getSupplyIncludeChildren());
            // 评分分支只认中心指定人，不借预览泄漏不可见配置。
            Long manager = dev ? centers.getDevApproverId() : centers.getSupplyApproverId();
            if (!access.canView(RESOURCE, dev ? "devApproverId" : "supplyApproverId")) {
                continue;
            }
            // 缺失部门不能凭旧员工资料继续路由。
            boolean validRoot = root != null && departments.getById(root) != null;
            // 按实际归属复核，离职、调岗与自审在预览时直接提示。
            for (UserEntity scorer : users.lambdaQuery().select(UserEntity::getId, UserEntity::getDepartmentId,
                    UserEntity::getDisabledFlag).in(UserEntity::getId, ids).orderByAsc(UserEntity::getId).list()) {
                SrmRouteVO route = new SrmRouteVO();
                route.setCenter(center);
                route.setScorerId(scorer.getId());
                route.setScorerName(names.get(scorer.getId()));
                if (!Boolean.FALSE.equals(scorer.getDisabledFlag()) || !validRoot || !scope.contains(scorer.getDepartmentId())
                        || manager == null || manager.equals(scorer.getId())) {
                    route.setReason("请核对评分员范围和中心指定审批人，禁止自审");
                } else {
                    managers.put(route, manager);
                }
                result.add(route);
            }
        }
        if (!managers.isEmpty()) {
            // 负责人同样只展示可见且在用的姓名。
            Map<Long, String> readable = users.visibleNames(users.lambdaQuery().select(UserEntity::getId)
                    .in(UserEntity::getId, managers.values()).eq(UserEntity::getDisabledFlag, false)
                    .list().stream().map(UserEntity::getId).toList());
            managers.forEach((route, id) -> {
                if (readable.containsKey(id)) {
                    route.setApproverName(readable.get(id));
                } else {
                    route.setReason("指定审批人不可见或已失效");
                }
            });
        }
        return result;
    }

    /** 系统管理员直通 -> 其余账号查当前会话的关联档案查询权。 */
    private boolean permitted(String code) {
        // 接口操作权和来源档案查询权分开核验。
        var actor = RequestUtil.getRequestUser();
        if (actor != null && Boolean.TRUE.equals(actor.getAdministratorFlag())) {
            return true;
        }
        // 缺会话或未授权一律不可读。
        var permission = RequestUtil.getUserPermission();
        return permission != null && permission.getPermissionList() != null && permission.getPermissionList().contains(code);
    }

    /** 锁定原配置 -> 仅合并可改字段 -> 核验组织及实际审批路径 -> 留存新版本。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateSettings(SrmSettingsUpdateDTO input) {
        // 先核对新建或当前版本标识，再校验差异。
        SrmSettingsEntity current = locked(input.getId(), input.getVersion());
        SrmSettingsUpdateDTO original = BeanUtil.copy(current.getCenters(), SrmSettingsUpdateDTO.class);
        SrmCenterBO next = BeanUtil.copy(access.merge(original, input), SrmCenterBO.class);
        // 清空人员集合视为解除全部评分员。
        if (next.getDevScorerIds() == null) {
            next.setDevScorerIds(List.of());
        }
        if (next.getSupplyScorerIds() == null) {
            next.setSupplyScorerIds(List.of());
        }
        if (next.equals(current.getCenters())) {
            return;
        }
        // 独立修改周期不需要员工资料权。变更某中心时检查该组的新旧人员，不能整组误删隐藏关联。
        checkOrganization(current.getCenters(), next);
        // 有供应链总监岗位时，设计总监可独立配置；备用人员不能替代末级审批。
        if (next.getFirstDirectorId() != null && next.getSecondDirectorId() == null
                || next.getFirstDirectorId() != null && next.getFirstDirectorId().equals(next.getSecondDirectorId())) {
            throw approvalError("设置备用供应链总监时须指定不同的设计总监");
        }
        if ((next.getReviewMode() == null) != (next.getReviewDueDays() == null)
                || next.getReviewMode() != null && (!Set.of("HALF_YEAR", "DAYS_180").contains(next.getReviewMode())
                || next.getReviewDueDays() < 1 || next.getReviewDueDays() > 180)) {
            throw error("周期与截止天数须同时配置，截止天数须为1至180");
        }
        // 配置变更仍须满足已开启业务依赖。
        checkDependencies(next, current.getSwitches());
        append(current, next, current.getSwitches(), input.getReason());
    }

    /** 比较中心与审批字段 -> 复核发生变更的原人员及新人员 -> 验证新路由。 */
    private void checkOrganization(SrmCenterBO old, SrmCenterBO next) {
        // 任一部门、含下级或评分人变化都会影响实际授权。
        boolean dev = !Objects.equals(old.getDevDepartmentId(), next.getDevDepartmentId())
                || !Objects.equals(old.getDevIncludeChildren(), next.getDevIncludeChildren())
                || !old.getDevScorerIds().equals(next.getDevScorerIds())
                || !Objects.equals(old.getDevApproverId(), next.getDevApproverId());
        boolean supply = !Objects.equals(old.getSupplyDepartmentId(), next.getSupplyDepartmentId())
                || !Objects.equals(old.getSupplyIncludeChildren(), next.getSupplyIncludeChildren())
                || !old.getSupplyScorerIds().equals(next.getSupplyScorerIds())
                || !Objects.equals(old.getSupplyApproverId(), next.getSupplyApproverId());
        if ((dev || supply) && !permitted("system:department:query")) {
            throw error("缺少部门查询权限");
        }
        // 只校验变更组的员工资料范围，不要求其他中心的人员可见。
        Set<Long> required = new HashSet<>();
        if (dev) {
            required.addAll(old.getDevScorerIds());
            required.addAll(next.getDevScorerIds());
        }
        if (supply) {
            required.addAll(old.getSupplyScorerIds());
            required.addAll(next.getSupplyScorerIds());
        }
        // 两位总监、财务与接手人分别授权，检查被移除的旧关联。
        List<Long> changed = new ArrayList<>();
        for (var getter : List.<Function<SrmCenterBO, Long>>of(SrmCenterBO::getDevApproverId,
                SrmCenterBO::getSupplyApproverId, SrmCenterBO::getFirstDirectorId,
                SrmCenterBO::getSecondDirectorId, SrmCenterBO::getFinanceId, SrmCenterBO::getSuccessorId)) {
            Long before = getter.apply(old);
            Long after = getter.apply(next);
            if (!Objects.equals(before, after)) {
                if (before != null) {
                    required.add(before);
                }
                if (after != null) {
                    changed.add(after);
                }
            }
        }
        required.addAll(changed);
        if (required.contains(null) || !required.isEmpty() && (!permitted("system:user:query")
                || !users.visibleNames(required).keySet().containsAll(required))) {
            throw error("配置中的人员不存在或超出可见范围");
        }
        // 只对发生变化的新节点核验在用状态，不阻止其他配置独立维护。
        changed.forEach(this::active);
        if (dev) {
            checkCenter(next.getDevDepartmentId(), next.getDevIncludeChildren(), next.getDevScorerIds(), next.getDevApproverId());
        }
        if (supply) {
            checkCenter(next.getSupplyDepartmentId(), next.getSupplyIncludeChildren(), next.getSupplyScorerIds(), next.getSupplyApproverId());
        }
    }

    /** 读取最新版本 -> 合并实际提交的开关 -> 检查依赖后追加。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateSwitches(SrmSwitchUpdateDTO input) {
        // 版本与主键必须同属当前公司最新一行。
        SrmSettingsEntity current = locked(input.getId(), input.getVersion());
        SrmSwitchUpdateDTO original = BeanUtil.copy(current.getSwitches(), SrmSwitchUpdateDTO.class);
        SrmSwitchBO next = BeanUtil.copy(access.merge(original, input), SrmSwitchBO.class);
        if (next.equals(current.getSwitches())) {
            return;
        }
        // 单独启用自动化前复核业务前提。
        checkDependencies(current.getCenters(), next);
        append(current, current.getCenters(), next, input.getReason());
    }

    /** 检查开关组合 -> 缺少前提时阻断保存。 */
    private void checkDependencies(SrmCenterBO centers, SrmSwitchBO flags) {
        if (flags.getReviewBatchKeep() && !flags.getReviewKeep()) {
            throw error("批量保持须先启用保持原评分");
        }
        if ((flags.getReviewScan() || flags.getReviewReminder()) && centers.getReviewMode() == null) {
            throw error("评估补扫与提醒须先配置周期和截止日");
        }
        if ((flags.getBidDraft() || flags.getBidReminder()) && !flags.getBid()) {
            throw error("自动转草稿及询价提醒须先启用内部询价");
        }
    }

    /** 选择最新整版配置 -> 可选加锁 -> 未配置时所有开关关闭且无任何评分授权。 */
    private SrmSettingsEntity latest(boolean lock) {
        // 整版追加，唯一版本号同时作为并发冲突兜底。
        SrmSettingsEntity row = settings.selectOne(Wrappers.lambdaQuery(SrmSettingsEntity.class)
                .orderByDesc(SrmSettingsEntity::getVersion).last(lock ? "LIMIT 1 FOR UPDATE" : "LIMIT 1"));
        if (row != null) {
            return row;
        }
        // 没有生产配置时仅提供空白设置，不写数据库。
        row = new SrmSettingsEntity();
        row.setVersion(0);
        row.setCenters(new SrmCenterBO());
        row.setSwitches(new SrmSwitchBO());
        return row;
    }

    /** 锁定最新记录 -> 严格复核提交时的主键与版本。 */
    private SrmSettingsEntity locked(Long id, Integer version) {
        // 修改授权与操作权限均要具备。
        access.requireEdit(RESOURCE, "reason");
        SrmSettingsEntity current = latest(true);
        if (!Objects.equals(id, current.getId()) || !current.getVersion().equals(version)) {
            throw error("公司设置已变更，请刷新后重试");
        }
        return current;
    }

    /** 构造下一独立版本 -> 二次复核会话 -> 追加配置与审批依据。 */
    private void append(SrmSettingsEntity current, SrmCenterBO centers, SrmSwitchBO switches, String reason) {
        // 只新增整行，保留前版供审计，不对历史版本作更新。
        SrmSettingsEntity row = new SrmSettingsEntity();
        row.setCenters(centers);
        row.setSwitches(switches);
        row.setVersion(Math.incrementExact(current.getVersion()));
        row.setReason(reason);
        RequestUtil.verifyCurrentSession();
        if (settings.insert(row) != 1) {
            throw error("公司配置保存失败");
        }
        log.info("供应商规则 - 调整公司配置, version: {}", row.getVersion());
    }

    /** 汇总部门评分员与审批人员 -> 用于批量核对权限。 */
    private Set<Long> staff(SrmCenterBO centers) {
        // 只保留已配置人员，避免用空键反查人员表。
        Set<Long> ids = new HashSet<>(centers.getDevScorerIds());
        ids.addAll(centers.getSupplyScorerIds());
        Stream.of(centers.getDevApproverId(), centers.getSupplyApproverId(), centers.getFirstDirectorId(), centers.getSecondDirectorId(), centers.getFinanceId(), centers.getSuccessorId())
                .filter(Objects::nonNull).forEach(ids::add);
        if (ids.contains(null)) {
            throw error("评分人不能为空");
        }
        return ids;
    }

    /** 空中心不授权 -> 其余检查有效部门、人员范围及中心指定人。 */
    private void checkCenter(Long departmentId, Boolean children, List<Long> scorers, Long approver) {
        if (departmentId == null && scorers.isEmpty() && approver == null) {
            return;
        }
        if (departmentId == null || departments.getById(departmentId) == null
                || new HashSet<>(scorers).size() != scorers.size()) {
            throw error("请配置有效中心部门，路由预览人员不能重复");
        }
        // 先查一次允许的部门，再逐一核对真实归属及审批人。
        Set<Long> allowed = departmentScope(departmentId, children);
        for (Long scorer : scorers) {
            if (!allowed.contains(active(scorer).getDepartmentId())) {
                throw error("评分人不在所选部门范围");
            }
        }
        // 同一个人可审批两个中心，但不可同时担任该中心评分员。
        if (approver == null || scorers.contains(approver)) {
            throw error("请为该中心指定评分审批人，不能选择本中心评分员");
        }
        // 评分审批人不一定属于评分部门，单独核验账号状态。
        active(approver);
    }

    /** 取得指定部门 -> 配置含下级时展开部门树。 */
    private Set<Long> departmentScope(Long departmentId, Boolean children) {
        // 只有显式允许时才授权子部门。
        Set<Long> result = new HashSet<>();
        result.add(departmentId);
        if (Boolean.TRUE.equals(children)) {
            result.addAll(departments.listDescendantDepartmentIds(departmentId));
        }
        return result;
    }

    /** 实际使用时重读中心授权及人员状态 -> 不允许通过部门归属推定评分权限。 */
    @Override
    public boolean canScore(String center, Long scorerId) {
        if (scorerId == null || (!DEV.equals(center) && !SUPPLY.equals(center))) {
            return false;
        }
        // 仅当前管理员本人能试办两个中心，不扩大其他人员的评分权限。
        if (scorerId.equals(RequestUtil.getRequestUserId()) && adminTrial()) {
            return true;
        }
        // 普通评分人按中心部门范围和在岗状态核验，预览人员不构成白名单。
        return authorized(center, scorerId, latest(false).getCenters());
    }

    /** 在同一配置版本核对评分员授权，防止配置切换时跨版本取人。 */
    private boolean authorized(String center, Long scorerId, SrmCenterBO c) {
        boolean dev = DEV.equals(center);
        Long department = dev ? c.getDevDepartmentId() : c.getSupplyDepartmentId();
        if (department == null || departments.getById(department) == null) {
            return false;
        }
        // 调岗或停用后立即按当前人事资料重算，不沿用预览名单。
        UserEntity user = users.getById(scorerId);
        if (user == null || !Boolean.FALSE.equals(user.getDisabledFlag())) {
            return false;
        }
        // 评分员只可使用所在部门映射的中心；管理员可在两个已配置中心之间选择。
        if (departmentScope(department, dev ? c.getDevIncludeChildren() : c.getSupplyIncludeChildren())
                .contains(user.getDepartmentId()) || Boolean.TRUE.equals(user.getAdministratorFlag())) {
            return true;
        }
        // 审批时查询申请人自己的有效角色，不能继承审批人或回调人的管理员身份。
        return userRoles.getRoleIdList(scorerId).stream().anyMatch(role -> "ADMIN".equals(role.getRoleCode()));
    }

    /** 校验公司配置 -> 接手人失效时不能代办。 */
    @Override
    public boolean isSuccessor(Long userId) {
        if (userId == null || !userId.equals(latest(false).getCenters().getSuccessorId())) {
            return false;
        }
        // 仅当前仍启用的接手人可处理改派。
        UserEntity current = users.getById(userId);
        return current != null && Boolean.FALSE.equals(current.getDisabledFlag());
    }

    /** 复核评分员授权，再按中心指定人预览，人员失效或配置缺失不回退到部门负责人。 */
    @Override
    public Long currentApprover(String center, Long scorerId) {
        // 未识别的中心不进入任一审批分支。
        if (scorerId == null || (!DEV.equals(center) && !SUPPLY.equals(center))) {
            return null;
        }
        // 演练只指派本人，避免向真实审批人发送演练待办。
        if (scorerId.equals(RequestUtil.getRequestUserId()) && adminTrial()) {
            return scorerId;
        }
        // 评分员和审批人必须取同一版本的组织配置。
        SrmCenterBO centers = latest(false).getCenters();
        if (!authorized(center, scorerId, centers)) {
            return null;
        }
        // 不同中心可共用指定人，不能由申请人审批自己的普通申请。
        Long id = DEV.equals(center) ? centers.getDevApproverId() : centers.getSupplyApproverId();
        if (id == null || id.equals(scorerId)) {
            return null;
        }
        // 每次审批前复核在职状态，不吞掉存储异常。
        UserEntity reviewer = users.getById(id);
        return reviewer != null && Boolean.FALSE.equals(reviewer.getDisabledFlag()) ? id : null;
    }

    /** 与预览共用授权与路由逻辑，节点无效时阻断提交。 */
    @Override
    public Long approver(String center, Long scorerId) {
        // 不透露不可见的审批人身份。
        Long reviewer = currentApprover(center, scorerId);
        if (reviewer == null) {
            throw approvalError("请核对该中心的评分授权和指定审批人" + APPROVAL_SETTINGS);
        }
        return reviewer;
    }

    /** 询价审批与开发中心评分共用指定人员，申请人无需具备开发中心评分资格。 */
    @Override
    public Long bidApprover(Long applicantId) {
        // 不以申请人主管替代指定的开发中心副总监。
        return reviewer(latest(false).getCenters().getDevApproverId(), applicantId, "开发中心评分审批人", APPROVAL_SETTINGS);
    }

    /** 仅两个中心明确指定的审批人走本人分支，未配置不授予本人资格。 */
    @Override
    public boolean relationSelf(Long applicantId) {
        if (applicantId == null) {
            return false;
        }
        // 从同一版配置取两位指定人，不能仅凭角色、部门或岗位推断。
        SrmCenterBO centers = latest(false).getCenters();
        if (!applicantId.equals(centers.getDevApproverId()) && !applicantId.equals(centers.getSupplyApproverId())) {
            return false;
        }
        // 离岗后已有的用户标识不能继续命中矩阵。
        UserEntity applicant = users.getById(applicantId);
        return applicant != null && Boolean.FALSE.equals(applicant.getDisabledFlag());
    }

    /** 先匹配指定人，再从组织架构解析其余发起人的直接主管。 */
    @Override
    public Long relationApprover(Long applicantId) {
        // DI Plus 人员档案无独立汇报线，沿用所在部门负责人。
        return relationSelf(applicantId) ? applicantId : manager(applicantId);
    }

    /** 读取申请人当前部门 -> 读取负责人 -> 拦截空节点和自审。 */
    @Override
    public Long manager(Long applicantId) {
        // 不能以配置中心的上级经理替代实际部门负责人。
        Long departmentId = active(applicantId).getDepartmentId();
        DepartmentEntity department = departmentId == null ? null : departments.getById(departmentId);
        if (department == null) {
            throw approvalError("申请人所属部门无效");
        }
        // 合作申请按实际部门路由，不能引导至供应商的总监设置。
        return reviewer(department.getManagerId(), applicantId, "部门负责人", "，请联系管理员核对部门设置");
    }

    /** 查询全部机构的供应链总监岗位，会签后由配置中的设计总监办理。 */
    @Override
    public List<Long> statusDirectors(Long applicantId) {
        // 全公司按同名职务汇总，不能使用发起人可见的通讯录范围裁掉部分会签人。
        var jobs = positions.list(Wrappers.lambdaQuery(PositionEntity.class).select(PositionEntity::getId)
                .eq(PositionEntity::getPositionName, "供应链总监").eq(PositionEntity::getDeleted, 0));
        // 仅未设置该职务的旧公司可按原来的显式人员配置办理。
        if (jobs.isEmpty()) {
            return directors(applicantId);
        }
        // 同一用户只处理一次，人员顺序不随查询计划改变。
        var signers = users.list(Wrappers.lambdaQuery(UserEntity.class).select(UserEntity::getId)
                .in(UserEntity::getPositionId, jobs.stream().map(PositionEntity::getId).toList())
                .eq(UserEntity::getDeleted, 0).eq(UserEntity::getDisabledFlag, false)
                .orderByAsc(UserEntity::getId)).stream().map(UserEntity::getId).distinct().toList();
        if (signers.isEmpty()) {
            throw approvalError("供应链总监岗位没有在岗人员，请先维护岗位人员");
        }
        // 末级审批人独立核验，不能混入会签人员或申请人。
        Long designDirector = reviewer(latest(false).getCenters().getSecondDirectorId(), applicantId, "设计总监", APPROVAL_SETTINGS);
        if (signers.contains(applicantId) || signers.contains(designDirector)) {
            throw approvalError("供应链总监会签人员不能同时担任申请人或设计总监");
        }
        // 最后一项由设计总监独立办理。
        return Stream.concat(signers.stream(), Stream.of(designDirector)).toList();
    }

    /** 读取同版总监配置 -> 区分缺失和重复 -> 按审批顺序核验自审及账号状态。 */
    @Override
    public List<Long> directors(Long applicantId) {
        // 尚未保存过组织配置时两个节点均为空，不能将其视为同一人。
        SrmCenterBO c = latest(false).getCenters();
        if (c.getFirstDirectorId() == null && c.getSecondDirectorId() == null) {
            throw approvalError("尚未配置供应链总监和设计总监" + APPROVAL_SETTINGS);
        }
        // 仅在有实际人员关联时检查节点冲突。
        if (Objects.equals(c.getFirstDirectorId(), c.getSecondDirectorId())) {
            throw approvalError("供应链总监和设计总监不能是同一人" + APPROVAL_SETTINGS);
        }
        // 历史配置缺少单个节点时指出具体角色，保留先后审批顺序。
        return List.of(reviewer(c.getFirstDirectorId(), applicantId, "供应链总监", APPROVAL_SETTINGS),
                reviewer(c.getSecondDirectorId(), applicantId, "设计总监", APPROVAL_SETTINGS));
    }

    /** 查询当前财务节点 -> 复核是否可审批。 */
    @Override
    public Long finance(Long applicantId) {
        // 仅历史在途申请继续复核已指派的财务节点。
        return reviewer(latest(false).getCenters().getFinanceId(), applicantId, "财务审核人", APPROVAL_SETTINGS);
    }

    /** 排除未指定节点 -> 排除无申请人或自审 -> 核验当前人员有效性。 */
    private Long reviewer(Long id, Long applicantId, String role, String hint) {
        if (id == null) {
            throw approvalError("尚未配置" + role + hint);
        }
        if (applicantId == null) {
            throw approvalError("未能确认申请人，请重新登录后再试");
        }
        if (applicantId.equals(id)) {
            throw approvalError("申请人不能同时担任" + role + "，请由其他有权人员发起申请");
        }
        // 只提示失效节点，避免泄露人员姓名和主键。
        return active(id, role + "的账号已停用或不存在" + hint).getId();
    }

    /** 评分或组织维护不对应固定审批角色 -> 沿用通用人员提示。 */
    private UserEntity active(Long id) {
        return active(id, "评分人或审批节点未配置、已失效");
    }

    /** 只查当前在用人员 -> 节点已失效则按调用场景提示。 */
    private UserEntity active(Long id, String failure) {
        // 按账号状态实时拦截离职、删除和空节点。
        UserEntity user = id == null ? null : users.getById(id);
        if (user == null || !Boolean.FALSE.equals(user.getDisabledFlag())) {
            throw approvalError(failure);
        }
        return user;
    }

    /** 已登记开关 -> 读取显式启用状态。 */
    @Override
    public boolean enabled(String key) {
        // 新建公司或未启用时一律关闭。
        return Boolean.TRUE.equals(SrmSwitchEnum.valueOf(key).getReader().apply(latest(false).getSwitches()));
    }

    /** 读取最新配置 -> 未选择的模式保持空值。 */
    @Override
    public String reviewMode() {
        return latest(false).getCenters().getReviewMode();
    }

    /** 读取最新配置 -> 不猜测公司允许的天数。 */
    @Override
    public Integer reviewDueDays() {
        return latest(false).getCenters().getReviewDueDays();
    }

    /** 审批路线配置不完整或人员不适用时，向经办人返回可处理的业务提示。 */
    private BusinessException approvalError(String message) {
        // 不捕获持久化异常，实际系统故障仍交由统一异常处理器。
        log.warn("供应商规则 - 审批路线校验未通过, reason: {}", message);
        return new BusinessException(UserErrorCode.PARAM_ERROR, message);
    }

    /** 记录不含人员或审批原文的业务失败 -> 返回业务异常。 */
    private BusinessException error(String message) {
        // 调用方只传固定业务提示，不拼接敏感数据。
        log.error("供应商规则 - 操作未完成, reason: {}", message);
        return new BusinessException(message);
    }
}
