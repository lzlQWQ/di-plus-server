package com.diluxue.diplus.boot.module.business.srm.score.service.impl;

import com.diluxue.diplus.boot.module.business.srm.score.domain.dto.SrmScoreAddDTO;
import com.diluxue.diplus.boot.module.business.srm.score.domain.dto.SrmScoreItemAddDTO;
import com.diluxue.diplus.boot.module.business.srm.score.domain.dto.SrmScoreUpdateDTO;
import com.diluxue.diplus.boot.module.business.srm.score.domain.entity.SrmScoreApplicationEntity;
import com.diluxue.diplus.boot.module.business.srm.score.domain.entity.SrmScoreEntity;
import com.diluxue.diplus.boot.module.business.srm.score.domain.vo.SrmScoreApplicationVO;
import com.diluxue.diplus.boot.module.business.srm.score.domain.vo.SrmScoreItemVO;
import com.diluxue.diplus.boot.module.business.srm.score.domain.vo.SrmScoreVO;
import java.math.BigDecimal;
import java.util.List;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope.Kind;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.vo.SrmRuleVO;
import com.diluxue.diplus.boot.module.business.srm.relation.constant.CooperationState;
import org.junit.jupiter.api.Test;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.boot.module.business.srm.score.constant.SrmScoreStatus;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.baomidou.mybatisplus.core.MybatisXMLMapperBuilder;
import com.diluxue.diplus.boot.module.business.srm.score.dao.SrmScoreDao;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 分类评分输入、版本隔离与权限契约回归。
 * @author Codex
 * @since 2026/12/29
 */
class SrmScoreServiceTest {

    /** 使用有效审批节点 -> 暂停、淘汰和主档异常仅允许退回或驳回 -> 正常组合仍可批准。 */
    @Test
    void blockedRelationsAllowOnlyReturnOrReject() {
        // 以同一受派人核对组合状态。正式合作时分别覆盖正常资料与档案异常两种路径。
        for (var state : List.of(CooperationState.PAUSED, CooperationState.ELIMINATED, CooperationState.FORMAL)) {
            // 真实路由仍指向原审批人，已获得审批权和意见字段修改权。
            var link = new SrmScoreEntity();
            link.setCooperationState(state.name());
            var view = new SrmScoreApplicationVO();
            view.setCanApprove(true);
            // 只有正常合作且无主档异常时可批准，其他情况不影响退回或驳回。
            SrmScoreServiceImpl.restrictDecision(view, link, 7L, 7L, true);
            assertEquals(state == CooperationState.FORMAL, view.getCanApprove());
            assertTrue(view.getCanReturnOrReject());
            // 增加资料异常后即使原指派有效也不能批准。
            link.setInvalidReason("档案已停用");
            view.setCanApprove(true);
            SrmScoreServiceImpl.restrictDecision(view, link, 7L, 7L, true);
            assertFalse(view.getCanApprove());
            assertTrue(view.getCanReturnOrReject());
        }
    }

    /** 原节点撤权、失效及更换 -> 均不得退回或驳回 -> 独立验证办理意见权和申请人的撤回权。 */
    @Test
    void returnOrRejectRequiresTheAssignedReviewerAndWritableOpinion() {
        // 与组合有效性无关，非本人的节点或路由失效不得获取任何审批动作。
        var link = new SrmScoreEntity();
        link.setCooperationState(CooperationState.FORMAL.name());
        // 申请人有独立撤回权，但没有审批权限。
        var view = new SrmScoreApplicationVO();
        view.setCanWithdraw(true);
        view.setCanApprove(false);
        SrmScoreServiceImpl.restrictDecision(view, link, 7L, 7L, true);
        assertFalse(view.getCanApprove());
        assertFalse(view.getCanReturnOrReject());
        assertTrue(view.getCanWithdraw());
        // 原审批人不再有效或已转给他人，旧指派不能直接采取动作。
        for (Long current : new Long[]{null, 8L}) {
            view.setCanApprove(true);
            SrmScoreServiceImpl.restrictDecision(view, link, 7L, current, true);
            assertFalse(view.getCanApprove());
            assertFalse(view.getCanReturnOrReject());
        }
        // 办理意见无修改权时不提示可退回或驳回。原批准标志保持原有路由口径，实际操作另核对字段。
        view.setCanApprove(true);
        SrmScoreServiceImpl.restrictDecision(view, link, 7L, 7L, false);
        assertTrue(view.getCanApprove());
        assertFalse(view.getCanReturnOrReject());
    }

    /** 正常指派只允许本人 -> 演练不得接管他人的节点 -> 同人申请仅在演练时可审批。 */
    @Test
    void trialCanApproveOnlyItsOwnSelfAssignment() {
        // 普通中心申请派给配置人员，即使是演练管理员也不得跳过实际指派。
        var row = new SrmScoreApplicationEntity();
        row.setCreateBy(7L);
        row.setApproverId(8L);
        assertTrue(SrmScoreServiceImpl.assigned(row, 8L, false));
        assertFalse(SrmScoreServiceImpl.assigned(row, 7L, true));
        assertFalse(SrmScoreServiceImpl.assigned(row, 9L, true));
        // 同人节点只有实际申请人在服务端核准演练后可处理，撤掉资格立即失效。
        row.setApproverId(7L);
        assertTrue(SrmScoreServiceImpl.assigned(row, 7L, true));
        assertFalse(SrmScoreServiceImpl.assigned(row, 7L, false));
        assertFalse(SrmScoreServiceImpl.assigned(row, 8L, true));
    }

    /** 生成指派条件 -> 核对普通查看、撤回和终止仅命中待审 -> 同一审批重放另核本人和结果。 */
    @Test
    void approvalScopeDoesNotGrantPermanentHistory() {
        // 只初始化申请实体的列映射，不连接数据库。
        if (TableInfoHelper.getTableInfo(SrmScoreApplicationEntity.class) == null) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "score-scope"),
                    SrmScoreApplicationEntity.class);
        }
        // 查询、改派、撤回及淘汰均不可通过曾经受派读取已结历史。
        for (var status : new SrmScoreStatus[]{null, SrmScoreStatus.WITHDRAWN, SrmScoreStatus.CANCELLED}) {
            // 以拒绝全部普通记录为基线，仅叠加受派范围。
            var query = Wrappers.lambdaQuery(SrmScoreApplicationEntity.class).apply("1=0");
            SrmScoreServiceImpl.includeApproval(query, 7L, status);
            assertTrue(query.getSqlSegment().matches(".*OR approver_id = .* AND status = .*"));
            assertEquals(2, query.getParamNameValuePairs().size());
            assertTrue(query.getParamNameValuePairs().values().containsAll(List.of(7L, "PENDING")));
        }
        // 审批请求可以核对历史，但必须与本人处理过的同一结论匹配。
        var replay = Wrappers.lambdaQuery(SrmScoreApplicationEntity.class).apply("1=0");
        SrmScoreServiceImpl.includeApproval(replay, 7L, SrmScoreStatus.APPROVED);
        assertTrue(replay.getSqlSegment().matches(".*OR approver_id = .* AND decision_by = .* AND status = .*"));
        assertEquals(5, replay.getParamNameValuePairs().size());
        assertTrue(replay.getParamNameValuePairs().values().containsAll(List.of(7L, "PENDING", "APPROVED")));
    }

    /** 以本部门提交评分 -> 只允许本人或本部门授权 -> 拒绝空范围、无部门和跨部门。 */
    @Test
    void appliesOnlyWithinCreatorOrDepartmentScope() {
        // 全部、本人和本人并部门均覆盖新申请的创建人。
        assertTrue(SrmScoreServiceImpl.canApply(new ResolvedDataScope(Kind.ALL, 7L, List.of()), 8L));
        assertTrue(SrmScoreServiceImpl.canApply(new ResolvedDataScope(Kind.SELF, 7L, List.of(), 8L), 8L));
        assertTrue(SrmScoreServiceImpl.canApply(new ResolvedDataScope(Kind.SELF_OR_DEPARTMENTS, 7L, List.of(9L)), 8L));
        // 单独授权部门必须命中本人部门，失效身份不能用旧部门提交。
        assertTrue(SrmScoreServiceImpl.canApply(new ResolvedDataScope(Kind.DEPARTMENTS, 7L, List.of(8L)), 8L));
        assertFalse(SrmScoreServiceImpl.canApply(new ResolvedDataScope(Kind.DEPARTMENTS, 7L, List.of(9L)), 8L));
        assertFalse(SrmScoreServiceImpl.canApply(new ResolvedDataScope(Kind.SELF, 7L, List.of(), 9L), 8L));
        assertFalse(SrmScoreServiceImpl.canApply(new ResolvedDataScope(Kind.NONE, 7L, List.of()), 8L));
        assertFalse(SrmScoreServiceImpl.canApply(new ResolvedDataScope(Kind.ALL, 7L, List.of()), null));
    }
    /** 加载真实映射 -> 核实来源关联、组合范围及审批写锁，不连接数据库。 */
    @Test
    void relationMappingHonorsLockAndScope() throws Exception {
        // 使用业务服务实际 Mapper 及 MP 自动结果映射。
        var resource = "mapper/business/srm/score/SrmScoreDao.xml";
        var configuration = new MybatisConfiguration();
        try (var input = getClass().getClassLoader().getResourceAsStream(resource)) {
            assertNotNull(input);
            new MybatisXMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
        var statement = configuration.getMappedStatement(SrmScoreDao.class.getName() + ".relations");
        var scoped = statement.getBoundSql(Map.of("archive", 8L, "ids", List.of(1L, 2L), "lock", true));
        assertEquals(3, scoped.getParameterMappings().size());
        assertTrue(scoped.getSql().contains("a.deleted=0"));
        assertTrue(scoped.getSql().contains("r.enabled=1"));
        assertTrue(scoped.getSql().contains("FOR UPDATE OF r"));
        assertFalse(statement.getBoundSql(Map.of("lock", false)).getSql().contains("FOR UPDATE"));
    }

    /** 装配真实字段注册表 -> 确认新增、审批和展示资源可单独授权。 */
    @Test
    void fieldContractsRegister() {
        // 启动校验不允许未知映射、字段重复定义或只读字段被写入。
        var access = new FieldAccess(SrmScoreVO.class, SrmScoreVO.Creation.class, SrmScoreApplicationVO.class,
                SrmScoreItemVO.class, SrmScoreAddDTO.class, SrmScoreItemAddDTO.class, SrmScoreUpdateDTO.class);
        assertTrue(access.isInputType(SrmScoreAddDTO.class));
        assertTrue(access.catalog().stream().anyMatch(field -> field.resourceCode().equals("srmScoreCreate")
                && field.fieldCode().equals("score") && field.editable()));
        assertFalse(access.catalog().stream().anyMatch(field -> field.fieldCode().equals("effectiveGrade") && field.editable()));
    }

    /** 构造单项 -> 按实际入参模型验证边界和精度。 */
    @Test
    void scoreRangeAndScale() {
        // 供应链未验证项可以为空，不能与零分混同。
        var item = new SrmScoreItemAddDTO();
        item.setCode("zl");
        assertNull(BeanUtil.verify(item));
        for (var value : List.of("0", "10", "7.5")) {
            item.setScore(new BigDecimal(value));
            assertNull(BeanUtil.verify(item));
        }
        for (var value : List.of("-0.1", "10.1", "7.55")) {
            item.setScore(new BigDecimal(value));
            assertNotNull(BeanUtil.verify(item));
        }
    }

    /** 首次初始化 -> 检验十项暂定，随后淘汰必须两方十项归零且重开不恢复六分。 */
    @Test
    void eliminationCancelsProvisionalStatus() {
        // 初始分不代表人工结论。
        var result = initial();
        assertTrue(SrmScoreServiceImpl.provisional(result));
        assertEquals(10, result.getLines().size());
        assertTrue(result.getLines().stream().allMatch(item -> BigDecimal.valueOf(6).equals(item.getScore())));
        result.setDevVersion(3);
        result.setDevManual(true);
        result.setDevRemark("原分依据");
        SrmScoreServiceImpl.reset(result, true);
        assertFalse(result.getDevManual());
        assertFalse(result.getSupplyManual());
        assertNull(result.getDevRemark());
        assertEquals(4, result.getDevVersion());
        assertEquals(1, result.getSupplyVersion());
        assertFalse(SrmScoreServiceImpl.provisional(result));
        assertTrue(result.getLines().stream().allMatch(item -> BigDecimal.ZERO.equals(item.getScore())));
    }

    /** 同一来源起草两份申请 -> 交叉批准 -> 对方值和独立备注不被覆盖，旧申请再次审批失效。 */
    @Test
    void crossingApplicationsPreserveBothCenters() {
        // 两个中心同时读到同一规则。
        var result = initial();
        var rule = new SrmRuleVO();
        rule.setId(7L);
        var dev = application("DEV");
        var supply = application("SUPPLY");
        assertFalse(SrmScoreServiceImpl.stale(supply, result, rule));
        SrmScoreServiceImpl.apply(result, dev, changes(result, "DEV", 9));
        assertTrue(SrmScoreServiceImpl.provisional(result));
        assertTrue(SrmScoreServiceImpl.stale(dev, result, rule));
        assertFalse(SrmScoreServiceImpl.stale(supply, result, rule));
        SrmScoreServiceImpl.apply(result, supply, changes(result, "SUPPLY", 8));
        assertFalse(SrmScoreServiceImpl.provisional(result));
        assertEquals(1, result.getDevVersion());
        assertEquals(1, result.getSupplyVersion());
        assertEquals("DEV", result.getDevRemark());
        assertEquals("SUPPLY", result.getSupplyRemark());
        assertTrue(result.getLines().stream().allMatch(item ->
                item.getScore().intValueExact() == ("DEV".equals(item.getCenter()) ? 9 : 8)));
        supply.setCenterVersion(1);
        rule.setId(8L);
        assertTrue(SrmScoreServiceImpl.stale(supply, result, rule));
    }

    /** 构造本中心全量项目 -> 验证必评、跨中心、重复行和逐项改分说明。 */
    @Test
    void cannotChangeOtherCenterOrOmitEvidence() {
        // 首评不预填，开发全部必评。
        var result = initial();
        var input = new SrmScoreAddDTO();
        input.setCenter("DEV");
        input.setItems(changes(result, "DEV", 6).stream()
                .map(item -> BeanUtil.copy(item, SrmScoreItemAddDTO.class)).toList());
        assertEquals(4, SrmScoreServiceImpl.compare(result, input, true).size());
        var row = input.getItems().getFirst();
        row.setScore(null);
        assertThrows(BusinessException.class, () -> SrmScoreServiceImpl.compare(result, input, false));
        row.setScore(BigDecimal.ZERO);
        assertThrows(BusinessException.class, () -> SrmScoreServiceImpl.compare(result, input, true));
        row.setReason("测试零分");
        assertEquals(BigDecimal.ZERO, SrmScoreServiceImpl.compare(result, input, true).getFirst().getScore());
        row.setCode("zl");
        assertThrows(BusinessException.class, () -> SrmScoreServiceImpl.compare(result, input, true));
        row.setCode(input.getItems().getLast().getCode());
        assertThrows(BusinessException.class, () -> SrmScoreServiceImpl.compare(result, input, true));
    }

    /** 原审批人仍有效时阻断 -> 节点失效后只允许有效他人接办，已结案不改派。 */
    @Test
    void reassignmentRejectsActiveAndSelfApproval() {
        // 申请人、原负责人、接管人和最新负责人为四个不同身份。
        var row = application("DEV");
        row.setStatus("PENDING");
        row.setCreateBy(1L);
        row.setApproverId(2L);
        assertFalse(SrmScoreServiceImpl.reroutable(row, 3L, null));
        assertFalse(SrmScoreServiceImpl.reroutable(row, 3L, 2L));
        assertFalse(SrmScoreServiceImpl.reroutable(row, 3L, 1L));
        assertFalse(SrmScoreServiceImpl.reroutable(row, 1L, 4L));
        assertTrue(SrmScoreServiceImpl.reroutable(row, 3L, 4L));
        // 演练不可通过失效节点改派流入正常审批。
        row.setApproverId(row.getCreateBy());
        assertFalse(SrmScoreServiceImpl.reroutable(row, 3L, 4L));
        row.setApproverId(2L);
        row.setStatus("APPROVED");
        assertFalse(SrmScoreServiceImpl.reroutable(row, 3L, 4L));
    }

    /** 准备规则版本 -> 初始化十项与中心归属。 */
    private SrmScoreEntity initial() {
        // 测试规则标识与送审时一致。
        var result = new SrmScoreEntity();
        SrmScoreServiceImpl.reset(result, false);
        result.setRuleId(7L);
        result.getLines().forEach(line -> line.setRequired("DEV".equals(line.getCenter())));
        return result;
    }

    /** 根据指定中心 -> 创建原版本为零的申请。 */
    private SrmScoreApplicationEntity application(String center) {
        // 两个中心分别作答，备注与中心同名便于检查覆盖。
        var row = new SrmScoreApplicationEntity();
        row.setCenter(center);
        row.setRemark(center);
        row.setCenterVersion(0);
        row.setRuleId(7L);
        return row;
    }

    /** 固定中心过滤 -> 构造一次申请中所有评分项。 */
    private List<SrmScoreItemVO> changes(SrmScoreEntity result, String center, int value) {
        // 测试仅构造指定中心可写集合。
        return result.getLines().stream().filter(line -> center.equals(line.getCenter())).map(line -> {
            var row = BeanUtil.copy(line, SrmScoreItemVO.class);
            row.setScore(BigDecimal.valueOf(value));
            return row;
        }).toList();
    }
}
