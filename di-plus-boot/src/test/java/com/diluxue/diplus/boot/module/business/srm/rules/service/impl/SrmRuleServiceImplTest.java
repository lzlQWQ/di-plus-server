package com.diluxue.diplus.boot.module.business.srm.rules.service.impl;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.srm.rules.dao.SrmSettingsDao;
import com.diluxue.diplus.boot.module.business.srm.rules.constant.SrmSwitchEnum;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.bo.SrmCenterBO;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.bo.SrmSwitchBO;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.entity.SrmSettingsEntity;
import com.diluxue.diplus.boot.module.system.department.domain.entity.DepartmentEntity;
import com.diluxue.diplus.boot.module.system.department.service.DepartmentService;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.bo.SrmRegradeBO;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.bo.SrmRuleGradeBO;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.bo.SrmRuleItemBO;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.dto.SrmRuleActionDTO;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.dto.SrmRuleAddDTO;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.dto.SrmSettingsUpdateDTO;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.dto.SrmSwitchUpdateDTO;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.vo.SrmGradeVO;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.vo.SrmRuleVO;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.vo.SrmSettingsVO;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.SystemEnvironment;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.enumeration.SystemEnvironmentEnum;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.util.RequestUtil;
import org.springframework.test.util.ReflectionTestUtils;
import com.diluxue.diplus.boot.module.system.position.domain.entity.PositionEntity;
import com.diluxue.diplus.boot.module.system.position.service.PositionService;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.diluxue.diplus.boot.module.system.role.service.UserRoleService;
import com.diluxue.diplus.boot.module.system.role.domain.vo.RoleVO;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 固定评审样例、临界值与不完整状态的独立计算回归，不连接数据库。
 * @author Codex
 * @since 2026/12/29
 */
class SrmRuleServiceImplTest {
    /** 分值计算不依赖容器或当前用户。 */
    private final SrmRuleServiceImpl service = new SrmRuleServiceImpl(null, null, null, null, null, null, null, null, null);

    /** 组装评审稿十项建议比例 -> 生成六档测试门槛。 */
    private SrmRuleVO example() {
        // 仅测试使用60%，生产不预设公司下限。
        SrmRuleVO rule = new SrmRuleVO();
        rule.setDevWeight(BigDecimal.valueOf(50));
        rule.setSupplyWeight(BigDecimal.valueOf(50));
        rule.setMinCoverage(BigDecimal.valueOf(60));
        // 项目顺序及整数百分比均来自评审稿。
        String[] codes = {"ypjq", "sjjg", "pz", "kfnl", "zl", "jq", "scjg", "cnbz", "xyph", "sclhx"};
        int[] weights = {30, 15, 35, 20, 33, 27, 15, 10, 8, 7};
        List<SrmRuleItemBO> items = new ArrayList<>();
        for (int i = 0; i < codes.length; i++) {
            // 前四项开发必填，供应链其余项目可留空。
            SrmRuleItemBO item = new SrmRuleItemBO();
            item.setCode(codes[i]);
            item.setRequired(i < 4);
            item.setCenter(i < 4 ? "DEV" : "SUPPLY");
            item.setWeight(BigDecimal.valueOf(weights[i]));
            items.add(item);
        }
        rule.setItems(items);
        // 角色、顺序以外的内容不参与测试。
        List<SrmRuleGradeBO> levels = new ArrayList<>();
        for (String grade : List.of("S", "A", "B", "C", "D", "E")) {
            // E 固定为三个零。
            int total = "E".equals(grade) ? 0 : 9 - levels.size();
            SrmRuleGradeBO row = new SrmRuleGradeBO();
            row.setGrade(grade);
            row.setTotal(BigDecimal.valueOf(total));
            row.setDev(BigDecimal.valueOf(Math.max(0, total - 1)));
            row.setSupply(BigDecimal.valueOf(Math.max(0, total - 0.5)));
            levels.add(row);
        }
        rule.setGrades(levels);
        return rule;
    }

    /** 开发9、8、9、8 -> 供应链只给质量8和交期7。 */
    private Map<String, BigDecimal> sample() {
        // 可变副本用于区分缺项、零值和异常值。
        return new HashMap<>(Map.of("ypjq", BigDecimal.valueOf(9), "sjjg", BigDecimal.valueOf(8),
                "pz", BigDecimal.valueOf(9), "kfnl", BigDecimal.valueOf(8),
                "zl", BigDecimal.valueOf(8), "jq", BigDecimal.valueOf(7)));
    }

    /** 先四舍五入两个中心分 -> 再得综合8.15和A级。 */
    @Test
    void roundsCentersBeforeCombining() {
        // 覆盖刚好等于门槛可定级。
        var result = service.calculate(example(), sample(), "YES", false, null);
        assertEquals(new BigDecimal("8.7"), result.getDevScore());
        assertEquals(new BigDecimal("7.6"), result.getSupplyScore());
        assertEquals(new BigDecimal("8.15"), result.getTotalScore());
        assertEquals(BigDecimal.valueOf(60), result.getSupplyCoverage());
        assertEquals("A", result.getEffectiveGrade());
    }

    /** 提高覆盖门槛 -> 供应链分和综合分必须留空。 */
    @Test
    void insufficientCoveragePreservesIndependentCenter() {
        var rule = example();
        rule.setMinCoverage(new BigDecimal("60.01"));
        var result = service.calculate(rule, sample(), "YES", false, null);
        assertNotNull(result.getDevScore());
        assertNull(result.getSupplyScore());
        assertNull(result.getTotalScore());
        assertNull(result.getEffectiveGrade());
    }

    /** 删除供应链项目 -> 零覆盖不计分 -> 实际零分进入分母。 */
    @Test
    void zeroIsVerifiedButMissingIsNot() {
        var rule = example();
        rule.setMinCoverage(BigDecimal.ZERO);
        var scores = sample();
        scores.remove("zl");
        scores.put("jq", null);
        assertNull(service.calculate(rule, scores, "YES", false, null).getSupplyScore());
        scores.put("jq", BigDecimal.ZERO);
        var result = service.calculate(rule, scores, "YES", false, null);
        assertEquals(new BigDecimal("0.0"), result.getSupplyScore());
        assertEquals(BigDecimal.valueOf(27), result.getSupplyCoverage());
        assertEquals("E", result.getEffectiveGrade());
        scores.remove("ypjq");
        assertNull(service.calculate(rule, scores, "YES", false, null).getDevScore());
    }

    /** 综合达到 A -> 供应链低于7.5 -> 降为B并解释短板。 */
    @Test
    void allThreeThresholdsAreNecessary() {
        var scores = sample();
        scores.replaceAll((key, old) -> List.of("zl", "jq").contains(key) ? new BigDecimal("7.4") : BigDecimal.valueOf(9));
        var result = service.calculate(example(), scores, "YES", false, null);
        assertEquals(new BigDecimal("8.20"), result.getTotalScore());
        assertEquals("B", result.getEffectiveGrade());
        assertEquals("升 A 还差供应链 0.1 分", result.getReason());
    }

    /** 身份异常优先 -> 确认不开票强制E -> 未知不评级 -> 首评前暂定。 */
    @Test
    void precedenceAndInitialization() {
        assertNull(service.calculate(example(), sample(), "NO", true, "重复关联").getAutoGrade());
        assertEquals("E", service.calculate(null, sample(), "NO", false, null).getEffectiveGrade());
        assertEquals(new BigDecimal("8.15"), service.calculate(example(), sample(), "NO", false, null).getTotalScore());
        var unknown = service.calculate(example(), sample(), "UNKNOWN", true, null);
        assertNull(unknown.getEffectiveGrade());
        assertNull(unknown.getTotalScore());
        assertNotNull(unknown.getSupplyScore());
        assertNull(service.calculate(null, sample(), "YES", true, null).getEffectiveGrade());
        var initial = service.calculate(example(), Map.of(), "YES", true, null);
        assertEquals("C", initial.getEffectiveGrade());
        assertEquals("INITIAL", initial.getSource());
        assertNull(initial.getDevScore());
    }

    /** 异常项目、超界及错误权重 -> 不得有任何等级。 */
    @Test
    void rejectsInvalidScoringAndRuleVersions() {
        for (String bad : List.of("-0.1", "10.1", "1.01")) {
            var scores = sample();
            scores.put("zl", new BigDecimal(bad));
            assertEquals("PAUSED", service.calculate(example(), scores, "YES", false, null).getSource());
        }
        var rule = example();
        rule.getItems().getFirst().setCode("sjjg");
        assertNull(service.calculate(rule, sample(), "YES", false, null).getEffectiveGrade());
        rule = example();
        rule.getGrades().getLast().setSupply(BigDecimal.ONE);
        assertNull(service.calculate(rule, sample(), "YES", false, null).getEffectiveGrade());
        rule = example();
        rule.getGrades().getFirst().setTotal(BigDecimal.valueOf(8));
        assertNull(service.calculate(rule, sample(), "YES", false, null).getEffectiveGrade());
        rule = example();
        rule.setDevWeight(BigDecimal.ONE);
        assertNull(service.calculate(rule, sample(), "YES", false, null).getEffectiveGrade());
        rule = example();
        rule.getItems().getLast().setWeight(BigDecimal.ZERO);
        assertNull(service.calculate(rule, sample(), "YES", false, null).getEffectiveGrade());
    }

    /** 传入一行越权和两行可见差异 -> 仅计授权组合。 */
    @Test
    void regradeDoesNotCountHiddenRelations() {
        var event = new SrmRegradeBO(example(), false);
        SrmGradeVO result = service.calculate(example(), sample(), "YES", false, null);
        event.accept(1L, "B", result, false);
        event.accept(2L, "C", result, true);
        event.accept(3L, "S", result, true);
        event.complete();
        assertEquals(2, event.getAffected());
        assertEquals(1, event.getDowngraded());
        assertEquals(1, event.getUpgraded());
        assertEquals(2L, event.getSamples().getFirst().getRelationId());
        assertTrue(event.isCompleted());
    }

    /** 载入主子授权契约 -> 核验不存在别名冲突及重复授权。 */
    @Test
    void registersAllFieldBindings() {
        FieldAccess access = new FieldAccess(SrmRuleVO.class, SrmSettingsVO.class, SrmRuleItemBO.class,
                SrmRuleVO.Creation.class, SrmRuleItemBO.Creation.class, SrmRuleGradeBO.Creation.class,
                SrmRuleGradeBO.class, SrmRuleAddDTO.class, SrmRuleActionDTO.class,
                SrmSettingsUpdateDTO.class, SrmSwitchUpdateDTO.class);
        assertNotNull(access.definition("srmRules", "routes"));
        assertTrue(access.definition("srmRules", "devApproverId").editable());
        assertTrue(access.definition("srmRules", "supplyApproverId").editable());
        assertNotNull(access.definition("srmRuleItem", "weight"));
        assertNotNull(access.definition("srmRuleGrade", "supply"));
        assertTrue(access.definition("srmRuleGradeCreate", "supply").editable());
        assertEquals(false, access.definition("srmRuleGrade", "supply").editable());
    }

    /** 首次访问空库 -> 无自动化、无周期、无任意中心评分默认授权。 */
    @Test
    void absentConfigurationDoesNotGrantAccess() {
        // 不需要连接数据库，桩对象返回空的最新版本。
        var config = mock(SrmSettingsDao.class);
        var service = new SrmRuleServiceImpl(config, null, null, null, null, null, null, null, null);
        for (var flag : SrmSwitchEnum.values()) {
            assertFalse(service.enabled(flag.name()));
        }
        assertNull(service.reviewMode());
        assertNull(service.reviewDueDays());
        assertFalse(service.isSuccessor(9L));
        assertFalse(service.canScore("DEV", 9L));
        assertNull(service.currentApprover("SUPPLY", 9L));
        // 空配置下，准入和财审都必须返回可处理的审批配置错误。
        var directors = assertThrows(BusinessException.class, () -> service.directors(9L));
        assertEquals(UserErrorCode.PARAM_ERROR, directors.getErrorCode());
        assertTrue(directors.getMessage().startsWith("尚未配置供应链总监和设计总监"));
        assertTrue(directors.getMessage().contains("供应商配置 → 组织与周期"));
        // 独立资料变更缺少财务审核人时指出具体角色。
        var finance = assertThrows(BusinessException.class, () -> service.finance(9L));
        assertEquals(UserErrorCode.PARAM_ERROR, finance.getErrorCode());
        assertTrue(finance.getMessage().startsWith("尚未配置财务审核人"));
        assertTrue(finance.getMessage().contains("供应商配置 → 组织与周期"));
    }

    /** 仅读财务节点 -> 核对缺少单个总监及重复总监 -> 核对有效路由、自审和失效节点。 */
    @Test
    void identifiesInvalidReviewersWithoutExposingTheirIds() {
        // 使用同一版组织设置覆盖不完整的历史数据和修正后的完整配置。
        var config = mock(SrmSettingsDao.class);
        // 用户状态可在配置保存后发生变化。
        var users = mock(UserService.class);
        // 单测只读取设置及人员，无需表单权限或审批动作。
        var service = new SrmRuleServiceImpl(config, null, null, null, users, null, null, null, null);
        // 每次读取均检查当前配置。
        var row = new SrmSettingsEntity();
        // 首先只配置财务，确保资料变更不依赖总监。
        var centers = new SrmCenterBO();
        row.setCenters(centers);
        when(config.selectOne(any())).thenReturn(row);
        // 为三个角色提供可独立停用的账号。
        for (Long id : List.of(11L, 12L, 13L)) {
            // 返回与配置一致的有效用户主键。
            var person = new UserEntity();
            person.setId(id);
            person.setDisabledFlag(false);
            when(users.getById(id)).thenReturn(person);
        }
        centers.setFinanceId(13L);
        assertEquals(13L, service.finance(9L));
        // 只有设计总监或两人重复时，分别返回可识别的业务提示。
        centers.setSecondDirectorId(12L);
        assertTrue(assertThrows(BusinessException.class, () -> service.directors(9L)).getMessage().startsWith("尚未配置供应链总监"));
        centers.setFirstDirectorId(12L);
        assertTrue(assertThrows(BusinessException.class, () -> service.directors(9L)).getMessage().contains("不能是同一人"));
        // 补齐之前缺少设计总监，补齐后保持审批顺序。
        centers.setSecondDirectorId(null);
        assertTrue(assertThrows(BusinessException.class, () -> service.directors(9L)).getMessage().startsWith("尚未配置设计总监"));
        centers.setSecondDirectorId(11L);
        assertEquals(List.of(12L, 11L), service.directors(9L));
        // 自审不能通过切换申请类型绕过。
        assertTrue(assertThrows(BusinessException.class, () -> service.directors(12L)).getMessage().contains("申请人不能同时担任供应链总监"));
        assertTrue(assertThrows(BusinessException.class, () -> service.directors(11L)).getMessage().contains("申请人不能同时担任设计总监"));
        assertTrue(assertThrows(BusinessException.class, () -> service.finance(13L)).getMessage().contains("申请人不能同时担任财务审核人"));
        // 已停用和不存在的账号仅展示节点名称，不展示人员主键。
        users.getById(11L).setDisabledFlag(true);
        assertTrue(assertThrows(BusinessException.class, () -> service.directors(9L)).getMessage().startsWith("设计总监的账号已停用"));
        centers.setFinanceId(13579L);
        // 缺失账号不能直接作为业务响应返回。
        String missing = assertThrows(BusinessException.class, () -> service.finance(9L)).getMessage();
        assertTrue(missing.startsWith("财务审核人的账号已停用或不存在"));
        assertFalse(missing.contains("13579"));
    }

    /** 开发含下级 -> 中心指定人审批 -> 自审及停用后节点立即失效。 */
    @Test
    void enforcesActualDepartmentAndActiveUsers() {
        // 只给开发中心及指定人员授权。
        var config = mock(SrmSettingsDao.class);
        var users = mock(UserService.class);
        var departments = mock(DepartmentService.class);
        var roles = mock(UserRoleService.class);
        var service = new SrmRuleServiceImpl(config, null, null, null, users, departments, null, null, roles);
        var row = new SrmSettingsEntity();
        row.setSwitches(new SrmSwitchBO());
        var centers = new SrmCenterBO();
        centers.setDevDepartmentId(1L);
        centers.setDevIncludeChildren(true);
        centers.setDevScorerIds(List.of(9L));
        centers.setDevApproverId(8L);
        centers.setSuccessorId(8L);
        row.setCenters(centers);
        when(config.selectOne(any())).thenReturn(row);
        // 评分人在部门2，负责人为8号。
        var user = new UserEntity();
        user.setId(9L);
        user.setDepartmentId(2L);
        user.setDisabledFlag(false);
        var approver = new UserEntity();
        approver.setId(8L);
        approver.setDisabledFlag(false);
        when(users.getById(9L)).thenReturn(user);
        when(users.getById(8L)).thenReturn(approver);
        var actual = new DepartmentEntity();
        actual.setManagerId(8L);
        when(departments.getById(1L)).thenReturn(new DepartmentEntity());
        when(departments.getById(2L)).thenReturn(actual);
        when(departments.listDescendantDepartmentIds(1L)).thenReturn(List.of(2L));
        // 仅开发中心可评分，预览与实际送审路由一致。
        assertEquals(8L, service.currentApprover("DEV", 9L));
        assertEquals(8L, service.approver("DEV", 9L));
        assertFalse(service.canScore("SUPPLY", 9L));
        // 询价人员不需要持有评分权，审批人仍需排除自审。
        assertEquals(8L, service.bidApprover(21L));
        assertEquals(8L, service.relationApprover(8L));
        assertFalse(service.relationSelf(9L));
        assertEquals(8L, service.relationApprover(9L));
        assertThrows(BusinessException.class, () -> service.bidApprover(8L));
        assertTrue(service.isSuccessor(8L));
        // 原审批人失效后，不能继续受理或接手。
        approver.setDisabledFlag(true);
        assertNull(service.currentApprover("DEV", 9L));
        assertFalse(service.isSuccessor(8L));
        // 评分人所在部门的主管不能覆盖中心明确配置的审批人。
        approver.setDisabledFlag(false);
        actual.setManagerId(9L);
        assertEquals(8L, service.currentApprover("DEV", 9L));
        centers.setDevApproverId(null);
        assertNull(service.currentApprover("DEV", 9L));
        centers.setDevApproverId(9L);
        assertNull(service.currentApprover("DEV", 9L));
        assertThrows(BusinessException.class, () -> service.approver("DEV", 9L));
        // 同部门普通成员无需在预览名单，停用或调离部门后没有评分资格。
        centers.setDevScorerIds(List.of());
        centers.setDevApproverId(8L);
        assertEquals(8L, service.approver("DEV", 9L));
        user.setDisabledFlag(true);
        assertFalse(service.canScore("DEV", 9L));
        user.setDisabledFlag(false);
        // 从授权根移除子部门后评分员失去授权。
        centers.setDevIncludeChildren(false);
        assertFalse(service.canScore("DEV", 9L));
        // 跨部门手选中心按申请人真实角色确认，普通环境仍送指定人。
        var role = new RoleVO();
        role.setRoleCode("ADMIN");
        when(roles.getRoleIdList(9L)).thenReturn(List.of(role));
        assertEquals(8L, service.currentApprover("DEV", 9L));
    }

    /** 演练要求服务开关、开发环境、内部管理员和本人四项条件同时成立。 */
    @Test
    void trialOnlyForCurrentAdminOnExplicitDevHost() {
        var actor = mock(RequestUser.class);
        when(actor.getUserType()).thenReturn(UserTypeEnum.ADMIN_USER);
        when(actor.getId()).thenReturn(7L);
        when(actor.getUserId()).thenReturn(7L);
        var permissions = new UserPermission();
        try {
            RequestUtil.setRequestUser(actor);
            RequestUtil.setPermissionSource(() -> permissions);
            RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
            // 角色名相似或其他环境均不得开启，开放平台也不能继承演练资格。
            for (var stage : SystemEnvironmentEnum.values()) {
                var environment = new SystemEnvironment(stage == SystemEnvironmentEnum.PROD, "di-plus", stage);
                var configured = new SrmRuleServiceImpl(mock(SrmSettingsDao.class), null, null, null, null, null, environment, null, null);
                permissions.setRoleList(List.of("ADMIN"));
                assertFalse(configured.adminTrial());
                ReflectionTestUtils.setField(configured, "trialEnabled", true);
                assertEquals(stage == SystemEnvironmentEnum.DEV, configured.adminTrial());
                if (stage == SystemEnvironmentEnum.DEV) {
                    assertEquals(7L, configured.approver("DEV", 7L));
                    assertEquals(7L, configured.currentApprover("SUPPLY", 7L));
                    assertFalse(configured.canScore("DEV", 8L));
                    assertFalse(configured.canScore("unknown", 7L));
                    assertNull(configured.currentApprover("SUPPLY", 8L));
                    permissions.setRoleList(List.of("ADMIN_ASSISTANT"));
                    assertFalse(configured.adminTrial());
                    when(actor.getAdministratorFlag()).thenReturn(true);
                    assertTrue(configured.adminTrial());
                    RequestUtil.setOpenAccount(11L);
                    assertFalse(configured.adminTrial());
                    RequestUtil.setOpenAccount(null);
                    RequestUtil.setInterfaceEntry(ApiEntryEnum.OPEN_API);
                    assertFalse(configured.adminTrial());
                    when(actor.getAdministratorFlag()).thenReturn(false);
                    RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
                }
            }
        } finally {
            RequestUtil.remove();
        }
    }

    /** 全岗会签不回退到单人，末级不得与申请人或任何会签人重合。 */
    @Test
    void statusCountersignRequiresEveryActiveDirector() {
        var config = mock(SrmSettingsDao.class);
        var users = mock(UserService.class);
        // 独立运行也初始化按岗位和用户列筛选所需的实体元数据。
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "status-directors");
        TableInfoHelper.initTableInfo(assistant, PositionEntity.class);
        TableInfoHelper.initTableInfo(assistant, UserEntity.class);
        var positions = mock(PositionService.class);
        var service = new SrmRuleServiceImpl(config, null, null, null, users, null, null, positions, null);
        var settings = new SrmSettingsEntity();
        var centers = new SrmCenterBO();
        settings.setCenters(centers);
        centers.setFirstDirectorId(2L);
        centers.setSecondDirectorId(4L);
        when(config.selectOne(any())).thenReturn(settings);
        var job = new PositionEntity();
        job.setId(11L);
        var staff = new ArrayList<UserEntity>();
        for (long id = 2; id <= 4; id++) {
            var person = new UserEntity();
            person.setDisabledFlag(false);
            person.setId(id);
            when(users.getById(id)).thenReturn(person);
            staff.add(person);
        }
        when(positions.list(any(Wrapper.class))).thenReturn(List.of());
        assertEquals(List.of(2L, 4L), service.statusDirectors(1L));
        when(positions.list(any(Wrapper.class))).thenReturn(List.of(job));
        when(users.list(any(Wrapper.class))).thenReturn(List.of());
        assertThrows(BusinessException.class, () -> service.statusDirectors(1L));
        when(users.list(any(Wrapper.class))).thenReturn(staff.subList(0, 2));
        assertEquals(List.of(2L, 3L, 4L), service.statusDirectors(1L));
        assertThrows(BusinessException.class, () -> service.statusDirectors(3L));
        centers.setSecondDirectorId(3L);
        assertThrows(BusinessException.class, () -> service.statusDirectors(1L));
    }
}
